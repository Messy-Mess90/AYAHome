package com.ayahome.launcher.ui.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ayahome.launcher.AyaHomeApplication
import com.ayahome.launcher.data.AppInfo
import com.ayahome.launcher.data.DisplayModePreference
import com.ayahome.launcher.data.DisplayTopology
import com.ayahome.launcher.data.DockEntry
import com.ayahome.launcher.data.DockOrderLogic
import com.ayahome.launcher.data.LauncherRepository
import com.ayahome.launcher.data.WallpaperSource
import com.ayahome.launcher.data.WidgetPlacement
import com.ayahome.launcher.system.DisplayTopologyMonitor
import com.ayahome.launcher.system.InstalledAppCatalog
import com.ayahome.launcher.update.OtaUpdateManager
import com.ayahome.launcher.update.UpdateCandidate
import com.ayahome.launcher.widget.AvailableWidgetInfo
import com.ayahome.launcher.widget.LauncherWidgetManager
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Active modal overlay state on the primary AYAHome screen.
 */
sealed interface HomeOverlay {
    data object None : HomeOverlay
    data object AppPickerForDock : HomeOverlay
    data object SingleScreenAppDrawer : HomeOverlay
    data object WidgetPicker : HomeOverlay
    data object LauncherSettings : HomeOverlay
}

sealed interface OtaUpdateUiState {
    data object Idle : OtaUpdateUiState
    data object Checking : OtaUpdateUiState
    data object UpToDate : OtaUpdateUiState
    data class Available(val candidate: UpdateCandidate) : OtaUpdateUiState
    data class Downloading(val candidate: UpdateCandidate, val progress: Float) : OtaUpdateUiState
    data class ReadyToInstall(val candidate: UpdateCandidate, val apkFile: File) : OtaUpdateUiState
    data class Error(val message: String) : OtaUpdateUiState
}

/**
 * Active reorder session for a single dock item triggered via "Move" in the dock context menu.
 */
data class DockReorderState(
    val componentFlatName: String,
    val originalEntries: List<DockEntry>
)

data class HomeUiState(
    val isLoaded: Boolean = false,
    val dockApps: List<AppInfo> = emptyList(),
    val dockFlatNames: Set<String> = emptySet(),
    val allApps: List<AppInfo> = emptyList(),
    val widgets: List<WidgetPlacement> = emptyList(),
    val wallpaperSource: WallpaperSource = WallpaperSource.BundledDefault,
    val displayTopology: DisplayTopology = DisplayTopology.SingleScreen(0, 1920, 1080),
    val displayModePreference: DisplayModePreference = DisplayModePreference.AUTO,
    val overlay: HomeOverlay = HomeOverlay.None,
    val dockContextTarget: AppInfo? = null,
    val dockReorderState: DockReorderState? = null,
    val editingWidgetId: Int? = null,
    val availableWidgets: List<AvailableWidgetInfo> = emptyList(),
    val isLoadingWidgets: Boolean = false,
    val otaUpdateState: OtaUpdateUiState = OtaUpdateUiState.Idle,
    val statusMessage: String? = null
) {
    val isDualScreen: Boolean get() = displayTopology is DisplayTopology.DualScreen
}

class HomeViewModel(
    private val appContext: android.content.Context,
    private val repository: LauncherRepository,
    private val appCatalog: InstalledAppCatalog,
    private val displayTopologyMonitor: DisplayTopologyMonitor,
    private val widgetManager: LauncherWidgetManager
) : ViewModel() {

    private val _overlay = MutableStateFlow<HomeOverlay>(HomeOverlay.None)
    private val _dockContextTarget = MutableStateFlow<AppInfo?>(null)
    private val _dockReorderState = MutableStateFlow<DockReorderState?>(null)
    private val _editingWidgetId = MutableStateFlow<Int?>(null)
    private val _availableWidgets = MutableStateFlow<List<AvailableWidgetInfo>>(emptyList())
    private val _isLoadingWidgets = MutableStateFlow(false)
    private val _otaUpdateState = MutableStateFlow<OtaUpdateUiState>(OtaUpdateUiState.Idle)
    private val _statusMessage = MutableStateFlow<String?>(null)

    private val persistentState = combine(
        repository.dockEntries,
        appCatalog.installedApps,
        appCatalog.hasLoadedOnce,
        repository.widgetPlacements,
        repository.wallpaperSource
    ) { dockEntries, installedApps, appsLoaded, widgets, wallpaper ->
        val appsByFlat = installedApps.associateBy { it.flatName }
        val resolvedDock = dockEntries.mapNotNull { appsByFlat[it.componentFlatName] }
        PersistentSnapshot(
            appsLoaded = appsLoaded,
            dockEntries = dockEntries,
            dockApps = resolvedDock,
            allApps = installedApps,
            widgets = widgets,
            wallpaper = wallpaper
        )
    }

    private val transientState = combine(
        _overlay,
        _dockContextTarget,
        _dockReorderState,
        _editingWidgetId,
        _availableWidgets
    ) { overlay, contextTarget, reorderState, editingWidgetId, availableWidgets ->
        TransientSnapshot(
            overlay = overlay,
            dockContextTarget = contextTarget,
            dockReorderState = reorderState,
            editingWidgetId = editingWidgetId,
            availableWidgets = availableWidgets
        )
    }

    private val environmentState = combine(
        displayTopologyMonitor.topology,
        repository.displayModePreference,
        _isLoadingWidgets,
        _otaUpdateState,
        _statusMessage
    ) { topology, displayModePref, loadingWidgets, otaState, statusMsg ->
        EnvironmentSnapshot(
            topology = topology,
            displayModePreference = displayModePref,
            isLoadingWidgets = loadingWidgets,
            otaUpdateState = otaState,
            statusMessage = statusMsg
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        persistentState,
        transientState,
        environmentState
    ) { persistent, transient, env ->
        // In dual-screen mode, close the single-screen drawer overlay if it was open
        val effectiveOverlay = if (
            env.topology is DisplayTopology.DualScreen &&
            transient.overlay is HomeOverlay.SingleScreenAppDrawer
        ) {
            HomeOverlay.None
        } else {
            transient.overlay
        }

        HomeUiState(
            isLoaded = persistent.appsLoaded,
            dockApps = persistent.dockApps,
            dockFlatNames = persistent.dockEntries.map { it.componentFlatName }.toSet(),
            allApps = persistent.allApps,
            widgets = persistent.widgets,
            wallpaperSource = persistent.wallpaper,
            displayTopology = env.topology,
            displayModePreference = env.displayModePreference,
            overlay = effectiveOverlay,
            dockContextTarget = transient.dockContextTarget,
            dockReorderState = transient.dockReorderState,
            editingWidgetId = transient.editingWidgetId,
            availableWidgets = transient.availableWidgets,
            isLoadingWidgets = env.isLoadingWidgets,
            otaUpdateState = env.otaUpdateState,
            statusMessage = env.statusMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    private val _latestDockEntries = MutableStateFlow<List<DockEntry>>(emptyList())
    val latestDockEntries: StateFlow<List<DockEntry>> = _latestDockEntries.asStateFlow()

    init {
        viewModelScope.launch {
            repository.dockEntries.collect { _latestDockEntries.value = it }
        }
        viewModelScope.launch {
            repository.displayModePreference.collect { pref ->
                displayTopologyMonitor.setModePreference(pref)
            }
        }
    }

    fun setDisplayModePreference(mode: DisplayModePreference) {
        displayTopologyMonitor.setModePreference(mode)
        viewModelScope.launch {
            repository.setDisplayModePreference(mode)
            val label = when (mode) {
                DisplayModePreference.AUTO -> "Auto-detect"
                DisplayModePreference.FORCE_SINGLE -> "Single-Screen"
                DisplayModePreference.FORCE_DUAL -> "Dual-Screen"
            }
            showStatus("Display mode: $label")
        }
    }

    // --- Overlays ---

    fun openAppPickerForDock() {
        clearActiveEditModes()
        _overlay.value = HomeOverlay.AppPickerForDock
    }

    fun openSingleScreenDrawer() {
        if (uiState.value.isDualScreen) return
        clearActiveEditModes()
        _overlay.value = HomeOverlay.SingleScreenAppDrawer
    }

    fun toggleSingleScreenDrawer() {
        if (uiState.value.isDualScreen) return
        if (_overlay.value is HomeOverlay.SingleScreenAppDrawer) {
            _overlay.value = HomeOverlay.None
        } else {
            openSingleScreenDrawer()
        }
    }

    fun openWidgetPicker() {
        clearActiveEditModes()
        _overlay.value = HomeOverlay.WidgetPicker
        refreshAvailableWidgets()
    }

    fun openSettings() {
        clearActiveEditModes()
        _overlay.value = HomeOverlay.LauncherSettings
    }

    fun dismissOverlay() {
        _overlay.value = HomeOverlay.None
    }

    // --- Dock Operations ---

    fun addAppToDock(app: AppInfo, closeOverlay: Boolean = false) {
        viewModelScope.launch {
            val added = repository.addAppToDock(app.flatName)
            showStatus(if (added) "Added ${app.label} to dock" else "${app.label} is already in dock")
            if (closeOverlay) {
                _overlay.value = HomeOverlay.None
            }
        }
    }

    fun openDockContextMenu(app: AppInfo) {
        if (_dockReorderState.value != null) return
        _editingWidgetId.value = null
        _dockContextTarget.value = app
    }

    fun dismissDockContextMenu() {
        _dockContextTarget.value = null
    }

    fun removeFromDock(app: AppInfo) {
        _dockContextTarget.value = null
        viewModelScope.launch {
            repository.removeAppFromDock(app.flatName)
            showStatus("Removed ${app.label} from dock")
        }
    }

    fun startDockReorder(app: AppInfo) {
        _dockContextTarget.value = null
        _editingWidgetId.value = null
        _dockReorderState.value = DockReorderState(
            componentFlatName = app.flatName,
            originalEntries = _latestDockEntries.value
        )
    }

    fun shiftReorderingDockItem(delta: Int) {
        val reorder = _dockReorderState.value ?: return
        val current = _latestDockEntries.value
        val resolvedApps = uiState.value.dockApps
        val currentAppIndex = resolvedApps.indexOfFirst { it.flatName == reorder.componentFlatName }
        if (currentAppIndex == -1) return

        val targetAppIndex = (currentAppIndex + delta).coerceIn(0, resolvedApps.lastIndex)
        if (targetAppIndex == currentAppIndex) return

        val targetFlat = resolvedApps[targetAppIndex].flatName
        val fromRawIndex = current.indexOfFirst { it.componentFlatName == reorder.componentFlatName }
        val toRawIndex = current.indexOfFirst { it.componentFlatName == targetFlat }
        if (fromRawIndex == -1 || toRawIndex == -1) return

        val next = DockOrderLogic.moveApp(current, fromRawIndex, toRawIndex)
        viewModelScope.launch {
            repository.saveDockOrder(next)
        }
    }

    fun confirmDockReorder() {
        _dockReorderState.value = null
    }

    fun cancelDockReorder() {
        val reorder = _dockReorderState.value ?: return
        _dockReorderState.value = null
        viewModelScope.launch {
            repository.saveDockOrder(reorder.originalEntries)
        }
    }

    // --- Widget Canvas Operations ---

    fun startWidgetEdit(appWidgetId: Int) {
        _dockContextTarget.value = null
        _dockReorderState.value = null
        _editingWidgetId.value = appWidgetId
    }

    fun finishWidgetEdit() {
        _editingWidgetId.value = null
    }

    fun onWidgetBoundAndConfigured(
        appWidgetId: Int,
        providerFlatName: String,
        colSpan: Int,
        rowSpan: Int,
        gridCols: Int,
        gridRows: Int
    ) {
        viewModelScope.launch {
            repository.addWidgetPlacement(
                appWidgetId = appWidgetId,
                providerFlatName = providerFlatName,
                desiredColSpan = colSpan,
                desiredRowSpan = rowSpan,
                gridCols = gridCols,
                gridRows = gridRows
            )
            _overlay.value = HomeOverlay.None
            showStatus("Widget added")
        }
    }

    fun moveWidget(appWidgetId: Int, deltaCol: Int, deltaRow: Int, gridCols: Int, gridRows: Int) {
        viewModelScope.launch {
            repository.moveWidget(appWidgetId, deltaCol, deltaRow, gridCols, gridRows)
        }
    }

    fun resizeWidget(
        appWidgetId: Int,
        deltaColSpan: Int,
        deltaRowSpan: Int,
        gridCols: Int,
        gridRows: Int
    ) {
        viewModelScope.launch {
            repository.resizeWidget(appWidgetId, deltaColSpan, deltaRowSpan, gridCols, gridRows)
        }
    }

    fun updateWidgetPlacement(placement: WidgetPlacement, gridCols: Int, gridRows: Int) {
        viewModelScope.launch {
            repository.updateWidgetPlacement(placement, gridCols, gridRows)
        }
    }

    fun removeWidget(appWidgetId: Int) {
        if (_editingWidgetId.value == appWidgetId) {
            _editingWidgetId.value = null
        }
        widgetManager.deleteAppWidgetId(appWidgetId)
        viewModelScope.launch {
            repository.removeWidgetPlacement(appWidgetId)
            showStatus("Widget removed")
        }
    }

    // --- Wallpaper ---

    fun setCustomWallpaper(uri: Uri) {
        viewModelScope.launch {
            val ok = repository.setCustomWallpaper(uri)
            showStatus(if (ok) "Wallpaper updated" else "Failed to load selected image")
        }
    }

    fun resetWallpaperToDefault() {
        viewModelScope.launch {
            repository.resetWallpaperToDefault()
            showStatus("Restored default wallpaper")
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    // --- OTA Updates (GitHub Releases) ---

    fun triggerOtaAction(onInstallApk: (File) -> Boolean) {
        when (val current = _otaUpdateState.value) {
            is OtaUpdateUiState.Checking,
            is OtaUpdateUiState.Downloading -> return

            is OtaUpdateUiState.Available -> {
                downloadAndInstallOta(current.candidate, onInstallApk)
            }

            is OtaUpdateUiState.ReadyToInstall -> {
                if (current.apkFile.exists()) {
                    val launched = onInstallApk(current.apkFile)
                    if (!launched) {
                        showStatus("Allow 'Install unknown apps', then tap Install again")
                    }
                } else {
                    downloadAndInstallOta(current.candidate, onInstallApk)
                }
            }

            is OtaUpdateUiState.Idle,
            is OtaUpdateUiState.UpToDate,
            is OtaUpdateUiState.Error -> {
                checkForOtaUpdate()
            }
        }
    }

    private fun checkForOtaUpdate() {
        viewModelScope.launch {
            _otaUpdateState.value = OtaUpdateUiState.Checking
            runCatching {
                OtaUpdateManager.checkGitHubRelease()
            }.onSuccess { candidate ->
                if (candidate != null) {
                    _otaUpdateState.value = OtaUpdateUiState.Available(candidate)
                    showStatus("Update v${candidate.versionName} available")
                } else {
                    _otaUpdateState.value = OtaUpdateUiState.UpToDate
                    showStatus("AYAHome is up to date")
                }
            }.onFailure { err ->
                val msg = err.message?.takeIf { it.isNotBlank() } ?: "Could not reach GitHub"
                _otaUpdateState.value = OtaUpdateUiState.Error(msg)
                showStatus("Update check failed")
            }
        }
    }

    private fun downloadAndInstallOta(
        candidate: UpdateCandidate,
        onInstallApk: (File) -> Boolean
    ) {
        viewModelScope.launch {
            _otaUpdateState.value = OtaUpdateUiState.Downloading(candidate, 0f)
            val destFile = File(File(appContext.cacheDir, "updates"), "AYAHome-${candidate.versionName}.apk")
            runCatching {
                OtaUpdateManager.downloadApk(
                    candidate = candidate,
                    destFile = destFile,
                    onProgress = { progress ->
                        _otaUpdateState.value = OtaUpdateUiState.Downloading(candidate, progress)
                    }
                )
            }.onSuccess { apk ->
                _otaUpdateState.value = OtaUpdateUiState.ReadyToInstall(candidate, apk)
                val launched = onInstallApk(apk)
                if (!launched) {
                    showStatus("Allow 'Install unknown apps', then tap Install again")
                }
            }.onFailure { err ->
                val msg = err.message?.takeIf { it.isNotBlank() } ?: "Download failed"
                _otaUpdateState.value = OtaUpdateUiState.Error(msg)
                showStatus("Download failed")
            }
        }
    }

    /**
     * Handles controller B / Back button press across all layers in clean priority order.
     * Returns true if consumed.
     */
    fun handleBackAction(): Boolean {
        if (_dockContextTarget.value != null) {
            dismissDockContextMenu()
            return true
        }
        if (_dockReorderState.value != null) {
            cancelDockReorder()
            return true
        }
        if (_editingWidgetId.value != null) {
            finishWidgetEdit()
            return true
        }
        if (_overlay.value != HomeOverlay.None) {
            dismissOverlay()
            return true
        }
        return false
    }

    private fun clearActiveEditModes() {
        _dockContextTarget.value = null
        _dockReorderState.value = null
        _editingWidgetId.value = null
    }

    private fun refreshAvailableWidgets() {
        viewModelScope.launch {
            _isLoadingWidgets.value = true
            _availableWidgets.value = widgetManager.loadAvailableWidgets()
            _isLoadingWidgets.value = false
        }
    }

    private fun showStatus(message: String) {
        _statusMessage.update { message }
    }

    private data class PersistentSnapshot(
        val appsLoaded: Boolean,
        val dockEntries: List<DockEntry>,
        val dockApps: List<AppInfo>,
        val allApps: List<AppInfo>,
        val widgets: List<WidgetPlacement>,
        val wallpaper: WallpaperSource
    )

    private data class EnvironmentSnapshot(
        val topology: DisplayTopology,
        val displayModePreference: DisplayModePreference,
        val isLoadingWidgets: Boolean,
        val otaUpdateState: OtaUpdateUiState,
        val statusMessage: String?
    )

    private data class TransientSnapshot(
        val overlay: HomeOverlay,
        val dockContextTarget: AppInfo?,
        val dockReorderState: DockReorderState?,
        val editingWidgetId: Int?,
        val availableWidgets: List<AvailableWidgetInfo>
    )

    class Factory(private val app: AyaHomeApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(
                appContext = app.applicationContext,
                repository = app.repository,
                appCatalog = app.appCatalog,
                displayTopologyMonitor = app.displayTopologyMonitor,
                widgetManager = app.widgetManager
            ) as T
        }
    }
}
