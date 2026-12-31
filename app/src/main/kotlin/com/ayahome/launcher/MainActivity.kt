package com.ayahome.launcher

import android.app.ActivityOptions
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayahome.launcher.data.DisplayTopology
import com.ayahome.launcher.data.WidgetGridLogic
import com.ayahome.launcher.input.AnalogStickNavigator
import com.ayahome.launcher.input.isBackKeyCode
import com.ayahome.launcher.ui.home.HomeOverlay
import com.ayahome.launcher.ui.home.HomeScreen
import com.ayahome.launcher.ui.home.HomeViewModel
import com.ayahome.launcher.ui.theme.AyaHomeTheme
import com.ayahome.launcher.update.OtaUpdateManager
import com.ayahome.launcher.widget.AvailableWidgetInfo

/**
 * Primary AYAHome Launcher Activity hosted on the primary/top display.
 *
 * - Supports both Single-Screen and Dual-Screen handheld modes automatically via [DisplayTopologyMonitor].
 * - Hosts standard Android widgets via [LauncherWidgetManager] (`AppWidgetHost` + `AppWidgetManager`).
 * - Launches dock apps explicitly onto the primary/top display via [ActivityOptions.setLaunchDisplayId].
 * - Coordinates the Bottom Display App Drawer ([SecondaryDrawerActivity] with [SecondaryDrawerPresentation] fallback)
 *   whenever a secondary handheld display is connected.
 */
class MainActivity : ComponentActivity() {

    private val appInstance: AyaHomeApplication
        get() = application as AyaHomeApplication

    private val viewModel: HomeViewModel by viewModels {
        HomeViewModel.Factory(appInstance)
    }

    private lateinit var stickNavigator: AnalogStickNavigator

    private var activeCanvasGridCols: Int = WidgetGridLogic.DEFAULT_GRID_COLS
    private var activeCanvasGridRows: Int = WidgetGridLogic.DEFAULT_GRID_ROWS

    // Pending Android AppWidget bind/configure state
    private var pendingWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var pendingWidgetInfo: AvailableWidgetInfo? = null

    // Dual-screen secondary display tracking
    private var activeSecondaryDisplayId: Int? = null
    private var fallbackPresentation: SecondaryDrawerPresentation? = null

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setCustomWallpaper(uri)
        }
    }

    private val safImagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.setCustomWallpaper(uri)
        }
    }

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val info = pendingWidgetInfo
        val widgetId = pendingWidgetId
        if (result.resultCode == RESULT_OK && info != null && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            configureOrCommitWidget(widgetId, info)
        } else {
            cancelPendingWidget()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        requestHighRefreshRate()

        stickNavigator = AnalogStickNavigator(
            dispatchKeyEvent = { keyEvent -> super.dispatchKeyEvent(keyEvent) }
        )

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            // Synchronize secondary display app drawer whenever display topology changes
            LaunchedEffect(uiState.displayTopology) {
                syncSecondaryDisplayDrawer(uiState.displayTopology)
            }

            AyaHomeTheme {
                HomeScreen(
                    uiState = uiState,
                    appCatalog = appInstance.appCatalog,
                    widgetManager = appInstance.widgetManager,
                    onCanvasGridMeasured = { cols, rows ->
                        activeCanvasGridCols = cols
                        activeCanvasGridRows = rows
                    },
                    onLaunchAppOnPrimary = { selectedApp ->
                        appInstance.appLauncherService.launchAppOnDisplay(
                            context = this@MainActivity,
                            app = selectedApp,
                            targetDisplayId = uiState.displayTopology.primaryDisplayId
                        )
                    },
                    onOpenAppInfo = { selectedApp ->
                        appInstance.appLauncherService.openAppInfo(
                            context = this@MainActivity,
                            packageName = selectedApp.packageName
                        )
                    },
                    onOpenHomeSettings = {
                        appInstance.appLauncherService.openDefaultHomeSettings(this@MainActivity)
                    },
                    onPickCustomWallpaper = { launchWallpaperPicker() },
                    onResetWallpaper = { viewModel.resetWallpaperToDefault() },
                    onSetDisplayMode = { mode -> viewModel.setDisplayModePreference(mode) },
                    onTriggerOtaUpdate = {
                        viewModel.triggerOtaAction { apkFile ->
                            OtaUpdateManager.launchApkInstaller(this@MainActivity, apkFile)
                        }
                    },
                    onSelectWidgetToBind = { widgetInfo -> beginAddWidget(widgetInfo) },
                    onAddAppToDock = { app, close -> viewModel.addAppToDock(app, close) },
                    onOpenAppPicker = { viewModel.openAppPickerForDock() },
                    onOpenSingleScreenDrawer = { viewModel.openSingleScreenDrawer() },
                    onOpenWidgetPicker = { viewModel.openWidgetPicker() },
                    onOpenSettings = { viewModel.openSettings() },
                    onDismissOverlay = { viewModel.dismissOverlay() },
                    onOpenDockContextMenu = { app -> viewModel.openDockContextMenu(app) },
                    onDismissDockContextMenu = { viewModel.dismissDockContextMenu() },
                    onStartDockReorder = { app -> viewModel.startDockReorder(app) },
                    onShiftDockReorder = { delta -> viewModel.shiftReorderingDockItem(delta) },
                    onConfirmDockReorder = { viewModel.confirmDockReorder() },
                    onCancelDockReorder = { viewModel.cancelDockReorder() },
                    onRemoveFromDock = { app -> viewModel.removeFromDock(app) },
                    onSelectWidgetForEdit = { id -> viewModel.startWidgetEdit(id) },
                    onMoveWidget = { id, dx, dy, c, r -> viewModel.moveWidget(id, dx, dy, c, r) },
                    onResizeWidget = { id, dw, dh, c, r -> viewModel.resizeWidget(id, dw, dh, c, r) },
                    onCommitWidgetPlacement = { placement, c, r ->
                        viewModel.updateWidgetPlacement(placement, c, r)
                    },
                    onRemoveWidget = { id -> viewModel.removeWidget(id) },
                    onFinishWidgetEdit = { viewModel.finishWidgetEdit() },
                    onClearStatusMessage = { viewModel.clearStatusMessage() }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        appInstance.widgetManager.startListening()
        appInstance.displayTopologyMonitor.updateTopology()
        syncSecondaryDisplayDrawer(appInstance.displayTopologyMonitor.topology.value)
    }

    override fun onStop() {
        super.onStop()
        appInstance.widgetManager.stopListening()
    }

    override fun onDestroy() {
        dismissFallbackPresentation()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Pressing Home returns cleanly to the base AYAHome screen
        viewModel.handleBackAction()
        syncSecondaryDisplayDrawer(appInstance.displayTopologyMonitor.topology.value)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (stickNavigator.onGenericMotionEvent(ev)) return true
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val state = viewModel.uiState.value
            when {
                isBackKeyCode(event.keyCode) -> {
                    viewModel.handleBackAction()
                    return true
                }

                event.keyCode == KeyEvent.KEYCODE_BUTTON_START -> {
                    if (state.overlay is HomeOverlay.LauncherSettings) {
                        viewModel.dismissOverlay()
                    } else {
                        viewModel.openSettings()
                    }
                    return true
                }

                // Shoulder / Y / Menu opens App Drawer in single-screen mode
                !state.isDualScreen &&
                    state.editingWidgetId == null &&
                    state.dockReorderState == null &&
                    state.dockContextTarget == null &&
                    (
                        event.keyCode == KeyEvent.KEYCODE_BUTTON_Y ||
                            event.keyCode == KeyEvent.KEYCODE_BUTTON_L1 ||
                            event.keyCode == KeyEvent.KEYCODE_BUTTON_R1 ||
                            event.keyCode == KeyEvent.KEYCODE_MENU
                        ) -> {
                    viewModel.toggleSingleScreenDrawer()
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun launchWallpaperPicker() {
        val launchedPhotoPicker = runCatching {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
            true
        }.getOrDefault(false)

        if (!launchedPhotoPicker) {
            runCatching {
                safImagePickerLauncher.launch(arrayOf("image/*"))
            }
        }
    }

    // --- Android AppWidget Allocation, Binding & Configuration ---

    private fun beginAddWidget(widgetInfo: AvailableWidgetInfo) {
        cancelPendingWidget()
        val widgetId = appInstance.widgetManager.allocateAppWidgetId()
        pendingWidgetId = widgetId
        pendingWidgetInfo = widgetInfo

        val allowed = appInstance.widgetManager.bindAppWidgetIdIfAllowed(
            widgetId,
            widgetInfo.providerInfo
        )
        if (allowed) {
            configureOrCommitWidget(widgetId, widgetInfo)
        } else {
            val bindIntent = appInstance.widgetManager.createBindIntent(
                widgetId,
                widgetInfo.providerInfo
            )
            bindWidgetLauncher.launch(bindIntent)
        }
    }

    private fun configureOrCommitWidget(widgetId: Int, widgetInfo: AvailableWidgetInfo) {
        val configureComponent = widgetInfo.providerInfo.configure
        if (configureComponent != null) {
            val started = runCatching {
                appInstance.widgetManager.appWidgetHost.startAppWidgetConfigureActivityForResult(
                    this,
                    widgetId,
                    0,
                    REQUEST_CONFIGURE_WIDGET,
                    null
                )
                true
            }.getOrDefault(false)

            if (!started) {
                commitWidget(widgetId, widgetInfo)
            }
        } else {
            commitWidget(widgetId, widgetInfo)
        }
    }

    @Deprecated("Required for AppWidgetHost.startAppWidgetConfigureActivityForResult")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIGURE_WIDGET) {
            val info = pendingWidgetInfo
            val widgetId = pendingWidgetId
            if (resultCode == RESULT_OK && info != null && widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                commitWidget(widgetId, info)
            } else {
                cancelPendingWidget()
            }
        }
    }

    private fun commitWidget(widgetId: Int, widgetInfo: AvailableWidgetInfo) {
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingWidgetInfo = null
        viewModel.onWidgetBoundAndConfigured(
            appWidgetId = widgetId,
            providerFlatName = widgetInfo.providerFlatName,
            colSpan = widgetInfo.defaultColSpan,
            rowSpan = widgetInfo.defaultRowSpan,
            gridCols = activeCanvasGridCols,
            gridRows = activeCanvasGridRows
        )
    }

    private fun cancelPendingWidget() {
        if (pendingWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            appInstance.widgetManager.deleteAppWidgetId(pendingWidgetId)
        }
        pendingWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        pendingWidgetInfo = null
    }

    // --- Dual-Screen Secondary Display Coordination ---

    private fun syncSecondaryDisplayDrawer(topology: DisplayTopology) {
        when (topology) {
            is DisplayTopology.SingleScreen -> {
                activeSecondaryDisplayId = null
                dismissFallbackPresentation()
            }

            is DisplayTopology.DualScreen -> {
                val targetId = topology.secondaryDisplayId
                if (activeSecondaryDisplayId == targetId) return
                activeSecondaryDisplayId = targetId
                dismissFallbackPresentation()

                val launchedActivity = launchSecondaryDrawerActivity(targetId)
                if (!launchedActivity) {
                    val secondaryDisplay = appInstance.displayTopologyMonitor.findSecondaryDisplay()
                    if (secondaryDisplay != null) {
                        showFallbackPresentation(secondaryDisplay)
                    }
                }
            }
        }
    }

    private fun launchSecondaryDrawerActivity(secondaryDisplayId: Int): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_SECONDARY_HOME)
            setClass(this@MainActivity, SecondaryDrawerActivity::class.java)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            putExtra(SecondaryDrawerActivity.EXTRA_SECONDARY_DISPLAY_ID, secondaryDisplayId)
        }
        val options = ActivityOptions.makeBasic().apply {
            launchDisplayId = secondaryDisplayId
        }
        return runCatching {
            startActivity(intent, options.toBundle())
            true
        }.getOrDefault(false)
    }

    private fun showFallbackPresentation(display: android.view.Display) {
        runCatching {
            val presentation = SecondaryDrawerPresentation(
                outerContext = this,
                targetDisplay = display,
                app = appInstance
            )
            presentation.show()
            fallbackPresentation = presentation
        }
    }

    private fun dismissFallbackPresentation() {
        runCatching { fallbackPresentation?.dismiss() }
        fallbackPresentation = null
    }

    private fun requestHighRefreshRate() {
        runCatching {
            val currentDisplay = display ?: return
            val bestMode = currentDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentDisplay.mode.physicalWidth &&
                        it.physicalHeight == currentDisplay.mode.physicalHeight
                }
                .maxByOrNull { it.refreshRate } ?: return

            if (bestMode.refreshRate > currentDisplay.mode.refreshRate) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = bestMode.modeId
                }
            }
        }
    }

    companion object {
        private const val REQUEST_CONFIGURE_WIDGET = 4102
    }
}
