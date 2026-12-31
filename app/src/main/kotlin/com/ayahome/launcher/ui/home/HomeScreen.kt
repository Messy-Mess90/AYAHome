package com.ayahome.launcher.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.ayahome.launcher.data.AppInfo
import com.ayahome.launcher.data.DisplayModePreference
import com.ayahome.launcher.data.WidgetPlacement
import com.ayahome.launcher.system.InstalledAppCatalog
import com.ayahome.launcher.ui.components.AppDrawerGridScreen
import com.ayahome.launcher.ui.components.AppPickerOverlay
import com.ayahome.launcher.ui.components.AyaHomeDock
import com.ayahome.launcher.ui.components.DockContextMenuOverlay
import com.ayahome.launcher.ui.components.LauncherSettingsOverlay
import com.ayahome.launcher.ui.components.TopStatusBar
import com.ayahome.launcher.ui.components.WallpaperBackground
import com.ayahome.launcher.ui.components.WidgetCanvas
import com.ayahome.launcher.ui.components.WidgetPickerOverlay
import com.ayahome.launcher.ui.theme.AyaAccentCyan
import com.ayahome.launcher.ui.theme.AyaSurfaceElevated
import com.ayahome.launcher.ui.theme.AyaTextPrimary
import com.ayahome.launcher.widget.AvailableWidgetInfo
import com.ayahome.launcher.widget.LauncherWidgetManager
import kotlinx.coroutines.delay

/**
 * Primary AYAHome screen hosted on the primary/top display:
 * - Full-bleed pre-bundled (or user-overridden) wallpaper
 * - Subtle console top status & utility bar
 * - Strictly bounded Android AppWidgetHost canvas above the dock
 * - Large, prominent, unlimited scrollable AYAHome app dock with end-cap '+' button
 * - Swipe-up gesture (in single-screen mode) to open the full-screen controller App Drawer
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    appCatalog: InstalledAppCatalog,
    widgetManager: LauncherWidgetManager,
    onCanvasGridMeasured: (cols: Int, rows: Int) -> Unit,
    onLaunchAppOnPrimary: (AppInfo) -> Unit,
    onOpenAppInfo: (AppInfo) -> Unit,
    onOpenHomeSettings: () -> Unit,
    onPickCustomWallpaper: () -> Unit,
    onResetWallpaper: () -> Unit,
    onSetDisplayMode: (DisplayModePreference) -> Unit,
    onTriggerOtaUpdate: () -> Unit,
    onSelectWidgetToBind: (AvailableWidgetInfo) -> Unit,
    onAddAppToDock: (AppInfo, Boolean) -> Unit,
    onOpenAppPicker: () -> Unit,
    onOpenSingleScreenDrawer: () -> Unit,
    onOpenWidgetPicker: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismissOverlay: () -> Unit,
    onOpenDockContextMenu: (AppInfo) -> Unit,
    onDismissDockContextMenu: () -> Unit,
    onStartDockReorder: (AppInfo) -> Unit,
    onShiftDockReorder: (Int) -> Unit,
    onConfirmDockReorder: () -> Unit,
    onCancelDockReorder: () -> Unit,
    onRemoveFromDock: (AppInfo) -> Unit,
    onSelectWidgetForEdit: (Int) -> Unit,
    onMoveWidget: (Int, Int, Int, Int, Int) -> Unit,
    onResizeWidget: (Int, Int, Int, Int, Int) -> Unit,
    onCommitWidgetPlacement: (WidgetPlacement, Int, Int) -> Unit,
    onRemoveWidget: (Int) -> Unit,
    onFinishWidgetEdit: () -> Unit,
    onClearStatusMessage: () -> Unit
) {
    var swipeUpAccum by remember { mutableFloatStateOf(0f) }
    val dockEntryFocusRequester = remember { FocusRequester() }

    // Auto-clear transient status pills
    LaunchedEffect(uiState.statusMessage) {
        if (uiState.statusMessage != null) {
            delay(2_200L)
            onClearStatusMessage()
        }
    }

    val swipeGestureModifier = if (
        !uiState.isDualScreen &&
        uiState.overlay == HomeOverlay.None &&
        uiState.editingWidgetId == null &&
        uiState.dockReorderState == null &&
        uiState.dockContextTarget == null
    ) {
        Modifier.pointerInput(Unit) {
            detectVerticalDragGestures(
                onVerticalDrag = { _, dragAmount ->
                    if (dragAmount < 0f) {
                        swipeUpAccum += -dragAmount
                    }
                },
                onDragEnd = {
                    if (swipeUpAccum > 130f) {
                        onOpenSingleScreenDrawer()
                    }
                    swipeUpAccum = 0f
                },
                onDragCancel = { swipeUpAccum = 0f }
            )
        }
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(swipeGestureModifier)
    ) {
        // Layer 1: Pre-bundled default or custom user wallpaper
        WallpaperBackground(wallpaperSource = uiState.wallpaperSource)

        // Layer 2: Main AYAHome vertical layout (Top bar -> Widget Canvas -> Bottom App Dock)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .focusProperties {
                    enter = { dockEntryFocusRequester }
                }
                .focusGroup()
        ) {
            TopStatusBar(
                isDualScreen = uiState.isDualScreen,
                onAddWidget = onOpenWidgetPicker,
                onOpenDrawer = onOpenSingleScreenDrawer,
                onOpenSettings = onOpenSettings
            )

            // Open Android AppWidgetHost canvas strictly above the dock
            WidgetCanvas(
                widgets = uiState.widgets,
                editingWidgetId = uiState.editingWidgetId,
                widgetManager = widgetManager,
                onCanvasGridMeasured = onCanvasGridMeasured,
                onLongPressEmptyCanvas = onOpenWidgetPicker,
                onSelectWidgetForEdit = onSelectWidgetForEdit,
                onMoveWidget = onMoveWidget,
                onResizeWidget = onResizeWidget,
                onCommitWidgetPlacement = onCommitWidgetPlacement,
                onRemoveWidget = onRemoveWidget,
                onFinishEditing = onFinishWidgetEdit,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )

            // Signature AYAHome large scrollable app dock along the bottom
            AyaHomeDock(
                dockApps = uiState.dockApps,
                appCatalog = appCatalog,
                reorderState = uiState.dockReorderState,
                isDualScreen = uiState.isDualScreen,
                dockContainerFocusRequester = dockEntryFocusRequester,
                requestInitialFocus = uiState.isLoaded &&
                    uiState.overlay == HomeOverlay.None &&
                    uiState.dockContextTarget == null &&
                    uiState.editingWidgetId == null,
                onLaunchApp = onLaunchAppOnPrimary,
                onLongPressApp = onOpenDockContextMenu,
                onShiftReorder = onShiftDockReorder,
                onConfirmReorder = onConfirmDockReorder,
                onCancelReorder = onCancelDockReorder,
                onAddAppClick = onOpenAppPicker
            )
        }

        // Layer 3: Dock Long-Press Context Menu (EXACTLY Move and Remove)
        val contextTarget = uiState.dockContextTarget
        AnimatedVisibility(
            visible = contextTarget != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            if (contextTarget != null) {
                DockContextMenuOverlay(
                    app = contextTarget,
                    appCatalog = appCatalog,
                    onMove = { onStartDockReorder(contextTarget) },
                    onRemove = { onRemoveFromDock(contextTarget) },
                    onDismiss = onDismissDockContextMenu
                )
            }
        }

        // Layer 4: Full-screen Single-Screen App Drawer
        AnimatedVisibility(
            visible = uiState.overlay is HomeOverlay.SingleScreenAppDrawer,
            enter = slideInVertically(initialOffsetY = { it / 4 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 4 }) + fadeOut()
        ) {
            AppDrawerGridScreen(
                allApps = uiState.allApps,
                dockFlatNames = uiState.dockFlatNames,
                appCatalog = appCatalog,
                wallpaperSource = uiState.wallpaperSource,
                title = "All Apps",
                subtitle = "A Launch  •  Hold A Options  •  B / Swipe ↓ Close",
                showCloseButton = true,
                enableSwipeDownDismiss = true,
                showAppInfoInMenu = true,
                onLaunchApp = { app ->
                    onDismissOverlay()
                    onLaunchAppOnPrimary(app)
                },
                onAddToDock = { app -> onAddAppToDock(app, false) },
                onOpenAppInfo = onOpenAppInfo,
                onDismiss = onDismissOverlay,
                modifier = Modifier
                    .statusBarsPadding()
                    .navigationBarsPadding()
            )
        }

        // Layer 5: App Picker for End-Cap '+' button
        AnimatedVisibility(
            visible = uiState.overlay is HomeOverlay.AppPickerForDock,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            AppPickerOverlay(
                allApps = uiState.allApps,
                dockFlatNames = uiState.dockFlatNames,
                appCatalog = appCatalog,
                onPickApp = { app -> onAddAppToDock(app, true) },
                onDismiss = onDismissOverlay
            )
        }

        // Layer 6: Android Widget Picker
        AnimatedVisibility(
            visible = uiState.overlay is HomeOverlay.WidgetPicker,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            WidgetPickerOverlay(
                availableWidgets = uiState.availableWidgets,
                isLoading = uiState.isLoadingWidgets,
                widgetManager = widgetManager,
                onSelectWidget = onSelectWidgetToBind,
                onDismiss = onDismissOverlay
            )
        }

        // Layer 7: Launcher Settings Overlay (Wallpaper override / reset + OTA updates + display info)
        AnimatedVisibility(
            visible = uiState.overlay is HomeOverlay.LauncherSettings,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            LauncherSettingsOverlay(
                wallpaperSource = uiState.wallpaperSource,
                displayTopology = uiState.displayTopology,
                displayModePreference = uiState.displayModePreference,
                otaUpdateState = uiState.otaUpdateState,
                onPickWallpaper = onPickCustomWallpaper,
                onResetWallpaper = onResetWallpaper,
                onSetDisplayMode = onSetDisplayMode,
                onTriggerOtaUpdate = onTriggerOtaUpdate,
                onOpenHomeSettings = onOpenHomeSettings,
                onDismiss = onDismissOverlay
            )
        }

        // Layer 8: Crisp transient feedback toast pill
        AnimatedVisibility(
            visible = uiState.statusMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
        ) {
            val msg = uiState.statusMessage
            if (msg != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(AyaSurfaceElevated)
                        .border(1.dp, AyaAccentCyan.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 18.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelLarge,
                        color = AyaTextPrimary
                    )
                }
            }
        }
    }
}
