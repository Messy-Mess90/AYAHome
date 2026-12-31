package com.ayahome.launcher.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ayahome.launcher.BuildConfig
import com.ayahome.launcher.R
import com.ayahome.launcher.data.AppInfo
import com.ayahome.launcher.data.DisplayModePreference
import com.ayahome.launcher.data.DisplayTopology
import com.ayahome.launcher.data.WallpaperSource
import com.ayahome.launcher.input.holdableConfirmKey
import com.ayahome.launcher.system.InstalledAppCatalog
import com.ayahome.launcher.ui.home.OtaUpdateUiState
import com.ayahome.launcher.ui.theme.AyaAccentAmber
import com.ayahome.launcher.ui.theme.AyaAccentCyan
import com.ayahome.launcher.ui.theme.AyaBorderSubtle
import com.ayahome.launcher.ui.theme.AyaDangerRed
import com.ayahome.launcher.ui.theme.AyaObsidian
import com.ayahome.launcher.ui.theme.AyaSuccessGreen
import com.ayahome.launcher.ui.theme.AyaSurfaceDark
import com.ayahome.launcher.ui.theme.AyaSurfaceElevated
import com.ayahome.launcher.ui.theme.AyaSurfaceGlass
import com.ayahome.launcher.ui.theme.AyaSurfaceGlassFocused
import com.ayahome.launcher.ui.theme.AyaTextPrimary
import com.ayahome.launcher.ui.theme.AyaTextSecondary
import com.ayahome.launcher.widget.AvailableWidgetInfo
import com.ayahome.launcher.widget.LauncherWidgetManager

/**
 * Clean floating context menu for dock items with EXACTLY TWO OPTIONS:
 * 1. Move   -> enters reorder mode
 * 2. Remove -> removes app from dock without uninstalling
 */
@Composable
fun DockContextMenuOverlay(
    app: AppInfo,
    appCatalog: InstalledAppCatalog,
    onMove: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    val firstOptionFocus = remember { FocusRequester() }
    LaunchedEffect(app.flatName) {
        runCatching { firstOptionFocus.requestFocus() }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(onClick = onDismiss)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(min = 280.dp, max = 340.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(AyaSurfaceElevated)
                .border(1.5.dp, AyaAccentCyan.copy(alpha = 0.55f), RoundedCornerShape(26.dp))
                .clickable(enabled = false) {}
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AppIconImage(
                    app = app,
                    appCatalog = appCatalog,
                    cornerRadius = 14.dp,
                    modifier = Modifier.size(44.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AyaTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Dock Options",
                        style = MaterialTheme.typography.labelSmall,
                        color = AyaTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Option 1: Move
            MenuActionRow(
                icon = Icons.Rounded.SwapHoriz,
                title = "Move",
                subtitle = "Reorder left or right in dock",
                accentColor = AyaAccentAmber,
                focusRequester = firstOptionFocus,
                onClick = onMove
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Option 2: Remove
            MenuActionRow(
                icon = Icons.Rounded.DeleteOutline,
                title = "Remove",
                subtitle = "Remove from dock only",
                accentColor = AyaDangerRed,
                onClick = onRemove
            )
        }
    }
}

/**
 * Context menu for apps in the App Drawer (used on the Dual-Screen bottom display and
 * single-screen drawer). On the bottom screen in dual-screen mode, presents "Add to Dock".
 */
@Composable
fun DrawerAppContextMenuOverlay(
    app: AppInfo,
    appCatalog: InstalledAppCatalog,
    isAlreadyInDock: Boolean,
    showAppInfoOption: Boolean,
    onAddToDock: () -> Unit,
    onOpenAppInfo: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val firstOptionFocus = remember { FocusRequester() }
    LaunchedEffect(app.flatName) {
        runCatching { firstOptionFocus.requestFocus() }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .clickable(onClick = onDismiss)
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 270.dp, max = 340.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(AyaSurfaceElevated)
                .border(1.5.dp, AyaAccentCyan.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                .clickable(enabled = false) {}
                .padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconImage(
                    app = app,
                    appCatalog = appCatalog,
                    cornerRadius = 12.dp,
                    modifier = Modifier.size(42.dp)
                )
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = AyaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            MenuActionRow(
                icon = if (isAlreadyInDock) Icons.Rounded.Check else Icons.Rounded.Add,
                title = if (isAlreadyInDock) "Already in Dock" else "Add to Dock",
                subtitle = if (isAlreadyInDock) "Pinned on top screen dock" else "Append to top screen dock",
                accentColor = if (isAlreadyInDock) AyaSuccessGreen else AyaAccentCyan,
                focusRequester = firstOptionFocus,
                onClick = {
                    onAddToDock()
                    onDismiss()
                }
            )

            if (showAppInfoOption && onOpenAppInfo != null) {
                Spacer(modifier = Modifier.height(10.dp))
                MenuActionRow(
                    icon = Icons.Rounded.Info,
                    title = "App Info",
                    subtitle = "Open Android system app details",
                    accentColor = AyaTextSecondary,
                    onClick = {
                        onDismiss()
                        onOpenAppInfo()
                    }
                )
            }
        }
    }
}

/**
 * Controller-navigable App Picker modal triggered by the dock's end-cap `+` button.
 */
@Composable
fun AppPickerOverlay(
    allApps: List<AppInfo>,
    dockFlatNames: Set<String>,
    appCatalog: InstalledAppCatalog,
    onPickApp: (AppInfo) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filteredApps = remember(allApps, query) {
        if (query.isBlank()) allApps
        else allApps.filter { it.label.contains(query.trim(), ignoreCase = true) }
    }
    val firstItemFocus = remember { FocusRequester() }

    LaunchedEffect(filteredApps.isNotEmpty()) {
        if (filteredApps.isNotEmpty()) {
            runCatching { firstItemFocus.requestFocus() }
        }
    }

    FullScreenModalShell(
        title = "Add App to Dock",
        subtitle = "Select an installed app to pin to your AYAHome dock",
        onDismiss = onDismiss
    ) {
        SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "Filter installed apps..."
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (filteredApps.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Text(
                    text = "No matching apps found",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AyaTextSecondary
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                itemsIndexed(
                    items = filteredApps,
                    key = { _, app -> app.flatName }
                ) { index, app ->
                    val inDock = app.flatName in dockFlatNames
                    AppGridTile(
                        app = app,
                        appCatalog = appCatalog,
                        badgeText = if (inDock) "In Dock" else null,
                        focusRequester = if (index == 0) firstItemFocus else null,
                        onClick = { onPickApp(app) },
                        onLongClick = null
                    )
                }
            }
        }
    }
}

/**
 * Full-screen controller-navigable App Drawer shared by:
 * 1. Single-screen mode (swipe up / shoulder or Y button overlay)
 * 2. Dual-screen mode (always-ready Bottom Display drawer activity / presentation)
 */
@Composable
fun AppDrawerGridScreen(
    allApps: List<AppInfo>,
    dockFlatNames: Set<String>,
    appCatalog: InstalledAppCatalog,
    wallpaperSource: WallpaperSource,
    title: String,
    subtitle: String,
    showCloseButton: Boolean,
    enableSwipeDownDismiss: Boolean,
    showAppInfoInMenu: Boolean,
    onLaunchApp: (AppInfo) -> Unit,
    onAddToDock: (AppInfo) -> Unit,
    onOpenAppInfo: ((AppInfo) -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var contextApp by remember { mutableStateOf<AppInfo?>(null) }
    var swipeDownAccum by remember { mutableFloatStateOf(0f) }

    val filteredApps = remember(allApps, query) {
        if (query.isBlank()) allApps
        else allApps.filter { it.label.contains(query.trim(), ignoreCase = true) }
    }
    val firstItemFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstItemFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (enableSwipeDownDismiss && onDismiss != null) {
                    Modifier.pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dragAmount ->
                                if (dragAmount > 0f) swipeDownAccum += dragAmount
                            },
                            onDragEnd = {
                                if (swipeDownAccum > 140f) {
                                    onDismiss()
                                }
                                swipeDownAccum = 0f
                            },
                            onDragCancel = { swipeDownAccum = 0f }
                        )
                    }
                } else {
                    Modifier
                }
            )
    ) {
        // Show the active launcher wallpaper behind the App Drawer on both single & dual screens
        WallpaperBackground(
            wallpaperSource = wallpaperSource,
            scrimIntensity = 0.65f
        )

        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.8f),
                                offset = Offset(0f, 2f),
                                blurRadius = 6f
                            )
                        ),
                        color = AyaTextPrimary
                    )
                    Text(
                        text = "$subtitle  •  ${allApps.size} apps",
                        style = MaterialTheme.typography.labelMedium.copy(
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.8f),
                                offset = Offset(0f, 1f),
                                blurRadius = 4f
                            )
                        ),
                        color = AyaTextPrimary.copy(alpha = 0.78f)
                    )
                }

                if (showCloseButton && onDismiss != null) {
                    CloseCircleButton(onClick = onDismiss)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Search apps..."
            )

            Spacer(modifier = Modifier.height(16.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 96.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                itemsIndexed(
                    items = filteredApps,
                    key = { _, app -> app.flatName }
                ) { index, app ->
                    val inDock = app.flatName in dockFlatNames
                    AppGridTile(
                        app = app,
                        appCatalog = appCatalog,
                        badgeText = if (inDock) "Docked" else null,
                        focusRequester = if (index == 0) firstItemFocus else null,
                        onClick = { onLaunchApp(app) },
                        onLongClick = { contextApp = app }
                    )
                }
            }
        }

        val target = contextApp
        if (target != null) {
            DrawerAppContextMenuOverlay(
                app = target,
                appCatalog = appCatalog,
                isAlreadyInDock = target.flatName in dockFlatNames,
                showAppInfoOption = showAppInfoInMenu,
                onAddToDock = { onAddToDock(target) },
                onOpenAppInfo = onOpenAppInfo?.let { cb -> { cb(target) } },
                onDismiss = { contextApp = null }
            )
        }
    }
}

/**
 * Controller-navigable Android Widget Picker displaying installed widget providers and previews.
 */
@Composable
fun WidgetPickerOverlay(
    availableWidgets: List<AvailableWidgetInfo>,
    isLoading: Boolean,
    widgetManager: LauncherWidgetManager,
    onSelectWidget: (AvailableWidgetInfo) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(availableWidgets, query) {
        if (query.isBlank()) availableWidgets
        else availableWidgets.filter {
            it.appLabel.contains(query.trim(), ignoreCase = true) ||
                it.widgetLabel.contains(query.trim(), ignoreCase = true)
        }
    }

    FullScreenModalShell(
        title = "Add Android Widget",
        subtitle = "Widgets are placed on the canvas above the dock",
        onDismiss = onDismiss
    ) {
        SearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "Search widgets..."
        )

        Spacer(modifier = Modifier.height(14.dp))

        when {
            isLoading -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    CircularProgressIndicator(color = AyaAccentCyan)
                }
            }

            filtered.isEmpty() -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Text(
                        text = "No installed Android widgets found",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AyaTextSecondary
                    )
                }
            }

            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    itemsIndexed(
                        items = filtered,
                        key = { _, item -> item.providerFlatName }
                    ) { _, item ->
                        WidgetPreviewCard(
                            widget = item,
                            widgetManager = widgetManager,
                            onClick = { onSelectWidget(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetPreviewCard(
    widget: AvailableWidgetInfo,
    widgetManager: LauncherWidgetManager,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    var preview by remember(widget.providerFlatName) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(widget.providerFlatName) {
        preview = widgetManager.loadWidgetPreview(widget.providerInfo)
    }

    val scale by animateFloatAsState(if (isFocused) 1.04f else 1.0f, label = "WidgetCardScale")
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = Modifier
            .scale(scale)
            .clip(shape)
            .background(if (isFocused) AyaSurfaceGlassFocused else AyaSurfaceGlass)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) AyaAccentCyan else AyaBorderSubtle,
                shape = shape
            )
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .holdableConfirmKey(onShortPress = onClick)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.35f))
        ) {
            val bmp = preview
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = widget.widgetLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Widgets,
                    contentDescription = null,
                    tint = AyaAccentCyan.copy(alpha = 0.7f),
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = widget.widgetLabel,
            style = MaterialTheme.typography.labelLarge,
            color = AyaTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${widget.appLabel}  •  ${widget.defaultColSpan}×${widget.defaultRowSpan}",
            style = MaterialTheme.typography.labelSmall,
            color = AyaTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Lightweight Launcher Settings overlay supporting:
 * - Custom wallpaper selection via Android Photo Picker / SAF
 * - One-tap reset back to the pre-bundled `default_launcher_wallpaper`
 * - Live Single-Screen / Dual-Screen display topology telemetry
 * - Shortcut to Android Default Home Launcher settings
 */
@Composable
fun LauncherSettingsOverlay(
    wallpaperSource: WallpaperSource,
    displayTopology: DisplayTopology,
    displayModePreference: DisplayModePreference,
    otaUpdateState: OtaUpdateUiState,
    onPickWallpaper: () -> Unit,
    onResetWallpaper: () -> Unit,
    onSetDisplayMode: (DisplayModePreference) -> Unit,
    onTriggerOtaUpdate: () -> Unit,
    onOpenHomeSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    var customPreview by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(Unit) {
        runCatching { firstFocus.requestFocus() }
    }

    LaunchedEffect(wallpaperSource) {
        customPreview = when (wallpaperSource) {
            WallpaperSource.BundledDefault -> null
            is WallpaperSource.CustomFile -> loadSampledBitmap(wallpaperSource.filePath, maxDim = 640)
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.68f))
            .clickable(onClick = onDismiss)
            .padding(vertical = 18.dp, horizontal = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 340.dp, max = 560.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(AyaSurfaceElevated)
                .border(1.5.dp, AyaAccentCyan.copy(alpha = 0.5f), RoundedCornerShape(28.dp))
                .clickable(enabled = false) {}
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Text(
                        text = "AYAHome Settings",
                        style = MaterialTheme.typography.titleLarge,
                        color = AyaTextPrimary
                    )
                    Text(
                        text = "Wallpaper & handheld display configuration",
                        style = MaterialTheme.typography.labelMedium,
                        color = AyaTextSecondary
                    )
                }
                CloseCircleButton(onClick = onDismiss)
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Active Wallpaper Preview Card
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(AyaSurfaceDark)
                    .border(1.dp, AyaBorderSubtle, RoundedCornerShape(18.dp))
                    .padding(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 128.dp, height = 74.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, AyaBorderSubtle, RoundedCornerShape(12.dp))
                ) {
                    val bmp = customPreview
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "Active Wallpaper",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.default_launcher_wallpaper),
                            contentDescription = "Bundled Default Wallpaper",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Active Wallpaper",
                        style = MaterialTheme.typography.labelMedium,
                        color = AyaTextSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when (wallpaperSource) {
                            WallpaperSource.BundledDefault -> "Bundled Default"
                            is WallpaperSource.CustomFile -> "Custom Device Image"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = AyaTextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Asset slot: res/drawable-nodpi/default_launcher_wallpaper",
                        style = MaterialTheme.typography.labelSmall,
                        color = AyaTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            MenuActionRow(
                icon = Icons.Rounded.Image,
                title = "Choose Custom Wallpaper",
                subtitle = "Pick any image from device storage",
                accentColor = AyaAccentCyan,
                focusRequester = firstFocus,
                onClick = onPickWallpaper
            )

            Spacer(modifier = Modifier.height(10.dp))

            MenuActionRow(
                icon = Icons.Rounded.Restore,
                title = "Reset to Bundled Default Wallpaper",
                subtitle = if (wallpaperSource is WallpaperSource.BundledDefault) {
                    "Already using bundled default wallpaper"
                } else {
                    "Restore pre-bundled launcher background"
                },
                accentColor = AyaAccentAmber,
                enabled = wallpaperSource is WallpaperSource.CustomFile,
                onClick = onResetWallpaper
            )

            Spacer(modifier = Modifier.height(10.dp))

            MenuActionRow(
                icon = Icons.Rounded.Home,
                title = "Set as Default Home Launcher",
                subtitle = "Open Android Default Home App settings",
                accentColor = AyaSuccessGreen,
                onClick = onOpenHomeSettings
            )

            Spacer(modifier = Modifier.height(10.dp))

            // OTA Update button (GitHub Releases, matching EmuSync pattern)
            val otaTitle = when (otaUpdateState) {
                OtaUpdateUiState.Idle -> "Check for OTA Update"
                OtaUpdateUiState.Checking -> "Checking GitHub Releases..."
                OtaUpdateUiState.UpToDate -> "Up to Date (v${BuildConfig.VERSION_NAME})"
                is OtaUpdateUiState.Available -> "Download & Install v${otaUpdateState.candidate.versionName}"
                is OtaUpdateUiState.Downloading -> {
                    val pct = (otaUpdateState.progress * 100f).toInt().coerceIn(0, 100)
                    "Downloading v${otaUpdateState.candidate.versionName}... $pct%"
                }
                is OtaUpdateUiState.ReadyToInstall -> "Install v${otaUpdateState.candidate.versionName}"
                is OtaUpdateUiState.Error -> "Retry OTA Update Check"
            }
            val otaSubtitle = when (otaUpdateState) {
                OtaUpdateUiState.Idle -> "Current v${BuildConfig.VERSION_NAME}  •  ${BuildConfig.GITHUB_REPO}"
                OtaUpdateUiState.Checking -> "Connecting to ${BuildConfig.GITHUB_REPO}"
                OtaUpdateUiState.UpToDate -> "Latest release already installed  •  Tap to re-check"
                is OtaUpdateUiState.Available -> {
                    val mb = if (otaUpdateState.candidate.sizeBytes > 0L) {
                        String.format("%.1f MB  •  ", otaUpdateState.candidate.sizeBytes / (1024f * 1024f))
                    } else ""
                    "${mb}Tap or press A to download APK"
                }
                is OtaUpdateUiState.Downloading -> "Fetching APK from GitHub Releases..."
                is OtaUpdateUiState.ReadyToInstall -> "APK downloaded  •  Tap or press A to install"
                is OtaUpdateUiState.Error -> otaUpdateState.message
            }
            val otaIcon = when (otaUpdateState) {
                is OtaUpdateUiState.Available,
                is OtaUpdateUiState.Downloading -> Icons.Rounded.Download
                else -> Icons.Rounded.SystemUpdate
            }
            val otaAccent = when (otaUpdateState) {
                is OtaUpdateUiState.Available,
                is OtaUpdateUiState.ReadyToInstall -> AyaSuccessGreen
                is OtaUpdateUiState.Error -> AyaDangerRed
                else -> AyaAccentCyan
            }
            val otaClickable = otaUpdateState !is OtaUpdateUiState.Checking &&
                otaUpdateState !is OtaUpdateUiState.Downloading

            MenuActionRow(
                icon = otaIcon,
                title = otaTitle,
                subtitle = otaSubtitle,
                accentColor = otaAccent,
                enabled = otaClickable,
                onClick = onTriggerOtaUpdate
            )

            if (otaUpdateState is OtaUpdateUiState.Downloading) {
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { otaUpdateState.progress },
                    color = AyaAccentCyan,
                    trackColor = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Display Mode selector (Auto / Single-Screen / Dual-Screen)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .border(1.dp, AyaBorderSubtle, RoundedCornerShape(16.dp))
                    .padding(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Splitscreen,
                        contentDescription = null,
                        tint = AyaAccentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Display Mode",
                        style = MaterialTheme.typography.labelLarge,
                        color = AyaTextPrimary
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DisplayModeChip(
                        label = "Auto",
                        selected = displayModePreference == DisplayModePreference.AUTO,
                        onClick = { onSetDisplayMode(DisplayModePreference.AUTO) },
                        modifier = Modifier.weight(1f)
                    )
                    DisplayModeChip(
                        label = "Single",
                        selected = displayModePreference == DisplayModePreference.FORCE_SINGLE,
                        onClick = { onSetDisplayMode(DisplayModePreference.FORCE_SINGLE) },
                        modifier = Modifier.weight(1f)
                    )
                    DisplayModeChip(
                        label = "Dual",
                        selected = displayModePreference == DisplayModePreference.FORCE_DUAL,
                        onClick = { onSetDisplayMode(DisplayModePreference.FORCE_DUAL) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                val topologySummary = when (displayTopology) {
                    is DisplayTopology.SingleScreen ->
                        "Active: Single-Screen  •  Display #${displayTopology.primaryDisplayId} (${displayTopology.widthPx}×${displayTopology.heightPx})"

                    is DisplayTopology.DualScreen ->
                        "Active: Dual-Screen  •  Top #${displayTopology.primaryDisplayId} + Bottom #${displayTopology.secondaryDisplayId}"
                }
                Text(
                    text = topologySummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = AyaTextSecondary
                )
            }
        }
    }
}

@Composable
private fun DisplayModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(
                when {
                    selected -> AyaAccentCyan.copy(alpha = 0.24f)
                    focused -> Color.White.copy(alpha = 0.14f)
                    else -> Color.White.copy(alpha = 0.06f)
                }
            )
            .border(
                width = if (focused || selected) 1.5.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    selected -> AyaAccentCyan
                    else -> AyaBorderSubtle
                },
                shape = shape
            )
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .holdableConfirmKey(onShortPress = onClick)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected || focused) Color.White else AyaTextSecondary
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppGridTile(
    app: AppInfo,
    appCatalog: InstalledAppCatalog,
    badgeText: String?,
    focusRequester: FocusRequester?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?
) {
    val haptics = LocalHapticFeedback.current
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.12f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "GridTileScale"
    )
    val iconShape = RoundedCornerShape(16.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .holdableConfirmKey(
                onShortPress = onClick,
                onLongPress = onLongClick?.let { cb ->
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        cb()
                    }
                }
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick?.let { cb ->
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        cb()
                    }
                }
            )
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        ) {
            AppIconImage(
                app = app,
                appCatalog = appCatalog,
                cornerRadius = 16.dp,
                iconSizePx = 168,
                modifier = Modifier
                    .size(62.dp)
                    .then(
                        if (isFocused) {
                            Modifier.border(2.5.dp, AyaAccentCyan, iconShape)
                        } else {
                            Modifier
                        }
                    )
            )

            if (badgeText != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(6.dp))
                        .background(AyaSurfaceElevated.copy(alpha = 0.92f))
                        .border(1.dp, AyaAccentCyan.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = AyaAccentCyan
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            text = app.label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Medium,
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.9f),
                    offset = Offset(0f, 1.5f),
                    blurRadius = 6f
                )
            ),
            color = if (isFocused) Color.White else AyaTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun FullScreenModalShell(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .widthIn(max = 920.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(AyaSurfaceElevated)
                .border(1.5.dp, AyaBorderSubtle, RoundedCornerShape(28.dp))
                .clickable(enabled = false) {}
                .padding(22.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = AyaTextPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = AyaTextSecondary
                    )
                }
                CloseCircleButton(onClick = onDismiss)
            }

            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        placeholder = { Text(placeholder, color = AyaTextSecondary) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = AyaTextSecondary
            )
        },
        trailingIcon = if (value.isNotEmpty()) {
            {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = AyaTextSecondary,
                    modifier = Modifier.clickable { onValueChange("") }
                )
            }
        } else null,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AyaAccentCyan,
            unfocusedBorderColor = AyaBorderSubtle,
            focusedContainerColor = AyaSurfaceGlass.copy(alpha = 0.85f),
            unfocusedContainerColor = AyaSurfaceGlass.copy(alpha = 0.72f),
            focusedTextColor = AyaTextPrimary,
            unfocusedTextColor = AyaTextPrimary
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun MenuActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val bgColor by animateColorAsState(
        targetValue = when {
            !enabled -> Color.White.copy(alpha = 0.03f)
            isFocused -> accentColor.copy(alpha = 0.22f)
            else -> Color.White.copy(alpha = 0.07f)
        },
        label = "MenuActionBg"
    )
    val shape = RoundedCornerShape(16.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgColor)
            .border(
                width = if (isFocused && enabled) 2.dp else 1.dp,
                color = if (isFocused && enabled) accentColor else AyaBorderSubtle,
                shape = shape
            )
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .holdableConfirmKey(enabled = enabled, onShortPress = onClick)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) accentColor else AyaTextSecondary.copy(alpha = 0.4f),
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) AyaTextPrimary else AyaTextSecondary.copy(alpha = 0.5f)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) AyaTextSecondary else AyaTextSecondary.copy(alpha = 0.35f)
            )
        }
    }
}

@Composable
private fun CloseCircleButton(onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (isFocused) AyaAccentCyan.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.1f))
            .border(if (isFocused) 2.dp else 1.dp, if (isFocused) AyaAccentCyan else AyaBorderSubtle, CircleShape)
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .holdableConfirmKey(onShortPress = onClick)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close",
            tint = AyaTextPrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}
