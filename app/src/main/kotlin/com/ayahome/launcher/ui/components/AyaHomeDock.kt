package com.ayahome.launcher.ui.components

import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.ayahome.launcher.data.AppInfo
import com.ayahome.launcher.input.holdableConfirmKey
import com.ayahome.launcher.system.InstalledAppCatalog
import com.ayahome.launcher.ui.home.DockReorderState
import com.ayahome.launcher.ui.theme.AyaAccentAmber
import com.ayahome.launcher.ui.theme.AyaAccentCyan
import com.ayahome.launcher.ui.theme.AyaAccentGlow
import com.ayahome.launcher.ui.theme.AyaBorderSubtle
import com.ayahome.launcher.ui.theme.AyaSuccessGreen
import com.ayahome.launcher.ui.theme.AyaSurfaceElevated
import com.ayahome.launcher.ui.theme.AyaSurfaceGlass
import com.ayahome.launcher.ui.theme.AyaSurfaceGlassFocused
import com.ayahome.launcher.ui.theme.AyaTextPrimary
import com.ayahome.launcher.ui.theme.AyaTextSecondary
import kotlin.math.roundToInt

private val DockCardWidth: Dp = 112.dp
private val DockCardHeight: Dp = 136.dp
private val DockCardFocusedWidth: Dp = 136.dp
private val DockCardFocusedHeight: Dp = 164.dp
private val DockCardSpacing: Dp = 10.dp
private val DockLabelSlotHeight: Dp = 28.dp
private val DockRowTotalHeight: Dp = DockCardFocusedHeight + DockLabelSlotHeight + 34.dp

/**
 * Single-pipeline Compose [BringIntoViewSpec] that smoothly centers whichever dock card receives
 * D-pad or left-stick focus, without competing against manual scroll coroutines.
 */
@OptIn(ExperimentalFoundationApi::class)
private val CenterDockBringIntoViewSpec = object : BringIntoViewSpec {
    @Suppress("OVERRIDE_DEPRECATION")
    override val scrollAnimationSpec: AnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float
    ): Float {
        val targetLeadingEdge = (containerSize - size) / 2f
        return offset - targetLeadingEdge
    }
}

/**
 * Signature AYANEO AYAHome horizontal app dock:
 * - Icon-only rounded-square app cards with tighter console spacing.
 * - Active app name floats cleanly above the focused card.
 * - Unlimited scrollable capacity starting completely empty except for the end-cap `+` card.
 * - End-cap `+` card is the final scrollable item inside [LazyRow] (never a sticky overlay).
 * - Smoothly auto-centers the focused card via Compose's unified [LocalBringIntoViewSpec].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AyaHomeDock(
    dockApps: List<AppInfo>,
    appCatalog: InstalledAppCatalog,
    reorderState: DockReorderState?,
    isDualScreen: Boolean,
    dockContainerFocusRequester: FocusRequester = remember { FocusRequester() },
    requestInitialFocus: Boolean,
    onLaunchApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    onShiftReorder: (Int) -> Unit,
    onConfirmReorder: () -> Unit,
    onCancelReorder: () -> Unit,
    onAddAppClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current

    val initialItemFocusRequester = remember { FocusRequester() }
    val reorderFocusRequester = remember { FocusRequester() }

    LaunchedEffect(requestInitialFocus, dockApps.isEmpty()) {
        if (requestInitialFocus) {
            if (dockApps.isNotEmpty() && listState.firstVisibleItemIndex > 0) {
                listState.scrollToItem(0)
            }
            kotlinx.coroutines.delay(50L)
            runCatching { initialItemFocusRequester.requestFocus() }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
    ) {
        val viewportWidthPx = with(density) { maxWidth.toPx() }
        val cardWidthPx = with(density) { DockCardFocusedWidth.toPx() }
        val centerPaddingDp = ((maxWidth - DockCardFocusedWidth) / 2f).coerceAtLeast(36.dp)

        // Keep the reordering card focused and smoothly centered as it shifts left/right
        val reorderingIndex = remember(reorderState, dockApps) {
            reorderState?.let { state ->
                dockApps.indexOfFirst { it.flatName == state.componentFlatName }
            } ?: -1
        }

        LaunchedEffect(reorderingIndex) {
            if (reorderingIndex >= 0) {
                val centerOffset = -((viewportWidthPx - cardWidthPx) / 2f).roundToInt()
                runCatching {
                    listState.animateScrollToItem(index = reorderingIndex, scrollOffset = centerOffset)
                    reorderFocusRequester.requestFocus()
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Reorder mode banner directly above the dock
            AnimatedVisibility(
                visible = reorderState != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val movingApp = dockApps.getOrNull(reorderingIndex)
                if (movingApp != null) {
                    ReorderBanner(
                        appLabel = movingApp.label,
                        canMoveLeft = reorderingIndex > 0,
                        canMoveRight = reorderingIndex in 0 until dockApps.lastIndex,
                        onMoveLeft = { onShiftReorder(-1) },
                        onMoveRight = { onShiftReorder(1) },
                        onConfirm = onConfirmReorder,
                        onCancel = onCancelReorder
                    )
                }
            }

            CompositionLocalProvider(LocalBringIntoViewSpec provides CenterDockBringIntoViewSpec) {
                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(
                        start = if (dockApps.isEmpty()) centerPaddingDp else 48.dp,
                        end = if (dockApps.isEmpty()) centerPaddingDp else 48.dp,
                        top = 8.dp,
                        bottom = 12.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(DockCardSpacing),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(DockRowTotalHeight)
                        .focusRequester(dockContainerFocusRequester)
                        .focusGroup()
                ) {
                    itemsIndexed(
                        items = dockApps,
                        key = { _, app -> app.flatName }
                    ) { index, app ->
                        val isReorderingThis = reorderState?.componentFlatName == app.flatName
                        val focusReq = when {
                            isReorderingThis -> reorderFocusRequester
                            index == 0 -> initialItemFocusRequester
                            else -> null
                        }

                        DockAppCard(
                            app = app,
                            appCatalog = appCatalog,
                            isFirstItem = index == 0,
                            isReordering = isReorderingThis,
                            isDimmed = reorderState != null && !isReorderingThis,
                            canMoveLeft = index > 0,
                            canMoveRight = index < dockApps.lastIndex,
                            focusRequester = focusReq,
                            onLaunch = { onLaunchApp(app) },
                            onLongPress = { onLongPressApp(app) },
                            onShiftReorder = onShiftReorder,
                            onConfirmReorder = onConfirmReorder,
                            modifier = Modifier.animateItem(
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                        )
                    }

                    // Final scrollable end-cap '+' button inside the LazyRow (NOT a fixed/sticky overlay)
                    item(key = "add_dock_cap") {
                        AddDockCapCard(
                            isEmptyDock = dockApps.isEmpty(),
                            isDimmed = reorderState != null,
                            focusRequester = if (dockApps.isEmpty()) initialItemFocusRequester else null,
                            onClick = onAddAppClick,
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }

            // Subtle console button hint bar along the bottom edge
            ControllerHintStrip(
                isReordering = reorderState != null,
                isDualScreen = isDualScreen,
                hasAppsInDock = dockApps.isNotEmpty()
            )
        }
    }
}

@Composable
private fun FloatingCardLabel(
    text: String,
    visible: Boolean
) {
    val labelAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "FloatingLabelAlpha"
    )
    val labelOffsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 8f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "FloatingLabelOffset"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(DockLabelSlotHeight)
            .wrapContentWidth(unbounded = true)
            .graphicsLayer {
                alpha = labelAlpha
                translationY = labelOffsetY
            }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.85f),
                    offset = Offset(0f, 2f),
                    blurRadius = 8f
                )
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 240.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun DockAppCard(
    app: AppInfo,
    appCatalog: InstalledAppCatalog,
    isFirstItem: Boolean,
    isReordering: Boolean,
    isDimmed: Boolean,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    focusRequester: FocusRequester?,
    onLaunch: () -> Unit,
    onLongPress: () -> Unit,
    onShiftReorder: (Int) -> Unit,
    onConfirmReorder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var isFocused by remember { mutableStateOf(false) }
    var dragAccumPx by remember(app.flatName, isReordering) { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val dragThresholdPx = with(density) { 56.dp.toPx() }

    val highlighted = isFocused || isReordering
    val sizeSpec = remember {
        spring<Dp>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }
    val cardWidth by animateDpAsState(
        targetValue = when {
            highlighted -> DockCardFocusedWidth
            isDimmed -> DockCardWidth - 6.dp
            else -> DockCardWidth
        },
        animationSpec = sizeSpec,
        label = "DockCardWidth"
    )
    val cardHeight by animateDpAsState(
        targetValue = when {
            highlighted -> DockCardFocusedHeight
            isDimmed -> DockCardHeight - 8.dp
            else -> DockCardHeight
        },
        animationSpec = sizeSpec,
        label = "DockCardHeight"
    )
    val iconSize by animateDpAsState(
        targetValue = if (highlighted) 68.dp else 56.dp,
        animationSpec = sizeSpec,
        label = "DockIconSize"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            highlighted -> AyaSurfaceGlassFocused
            else -> AyaSurfaceGlass
        },
        label = "DockCardBg"
    )

    val shape = RoundedCornerShape(24.dp)
    val borderBrush = remember(isReordering, isFocused) {
        when {
            isReordering -> Brush.linearGradient(listOf(AyaAccentAmber, Color(0xFFFDE68A)))
            isFocused -> Brush.linearGradient(listOf(AyaAccentCyan, AyaAccentGlow, Color.White))
            else -> Brush.linearGradient(listOf(AyaBorderSubtle, Color(0x14FFFFFF)))
        }
    }

    val dragModifier = if (isReordering) {
        Modifier.pointerInput(app.flatName) {
            detectHorizontalDragGestures(
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    dragAccumPx += dragAmount
                    if (dragAccumPx >= dragThresholdPx) {
                        dragAccumPx = 0f
                        onShiftReorder(1)
                    } else if (dragAccumPx <= -dragThresholdPx) {
                        dragAccumPx = 0f
                        onShiftReorder(-1)
                    }
                },
                onDragEnd = { dragAccumPx = 0f },
                onDragCancel = { dragAccumPx = 0f }
            )
        }
    } else {
        Modifier
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(cardWidth)
            .zIndex(if (highlighted) 3f else 0f)
    ) {
        // App name floating cleanly ABOVE the focused card (removed from inside the card)
        FloatingCardLabel(
            text = app.label,
            visible = highlighted
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Icon-only vertical rounded-rectangle dock card (single focus target via combinedClickable)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = cardWidth, height = cardHeight)
                .clip(shape)
                .background(containerColor.copy(alpha = if (isDimmed) 0.45f else 0.94f))
                .border(
                    width = if (highlighted) 2.5.dp else 1.dp,
                    brush = borderBrush,
                    shape = shape
                )
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .focusProperties {
                    if (isFirstItem) {
                        left = FocusRequester.Cancel
                    }
                }
                .onFocusChanged { state ->
                    isFocused = state.isFocused || state.hasFocus
                }
                .onPreviewKeyEvent { keyEvent ->
                    if (!isReordering || keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (keyEvent.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            onShiftReorder(-1)
                            true
                        }

                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            onShiftReorder(1)
                            true
                        }

                        else -> false
                    }
                }
                .holdableConfirmKey(
                    enabled = !isDimmed,
                    onShortPress = {
                        if (isReordering) {
                            onConfirmReorder()
                        } else {
                            onLaunch()
                        }
                    },
                    onLongPress = if (!isReordering) {
                        {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                        }
                    } else {
                        null
                    }
                )
                .then(dragModifier)
                .combinedClickable(
                    enabled = !isDimmed,
                    onClick = {
                        if (isReordering) {
                            onConfirmReorder()
                        } else {
                            onLaunch()
                        }
                    },
                    onLongClick = {
                        if (!isReordering) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress()
                        }
                    }
                )
                .padding(14.dp)
        ) {
            AppIconImage(
                app = app,
                appCatalog = appCatalog,
                cornerRadius = 15.dp,
                iconSizePx = 192,
                modifier = Modifier.size(iconSize)
            )

            // Tactile left/right reorder arrows on the card during Move mode
            if (isReordering) {
                if (canMoveLeft) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(AyaAccentAmber)
                            .clickable { onShiftReorder(-1) }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Move Left",
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (canMoveRight) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(AyaAccentAmber)
                            .clickable { onShiftReorder(1) }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Move Right",
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AddDockCapCard(
    isEmptyDock: Boolean,
    isDimmed: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }

    val sizeSpec = remember {
        spring<Dp>(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        )
    }
    val cardWidth by animateDpAsState(
        targetValue = when {
            isFocused -> DockCardFocusedWidth
            isDimmed -> DockCardWidth - 6.dp
            else -> DockCardWidth
        },
        animationSpec = sizeSpec,
        label = "AddCapWidth"
    )
    val cardHeight by animateDpAsState(
        targetValue = when {
            isFocused -> DockCardFocusedHeight
            isDimmed -> DockCardHeight - 8.dp
            else -> DockCardHeight
        },
        animationSpec = sizeSpec,
        label = "AddCapHeight"
    )
    val circleSize by animateDpAsState(
        targetValue = if (isFocused) 56.dp else 46.dp,
        animationSpec = sizeSpec,
        label = "AddCapCircle"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isFocused) AyaSurfaceGlassFocused else AyaSurfaceGlass.copy(alpha = 0.72f),
        label = "AddCapBg"
    )
    val borderBrush = remember(isFocused) {
        if (isFocused) {
            Brush.linearGradient(listOf(AyaAccentCyan, AyaAccentGlow, Color.White))
        } else {
            Brush.linearGradient(listOf(AyaAccentCyan.copy(alpha = 0.45f), AyaBorderSubtle))
        }
    }

    val shape = RoundedCornerShape(24.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(cardWidth)
            .zIndex(if (isFocused) 3f else 0f)
    ) {
        FloatingCardLabel(
            text = if (isEmptyDock) "Add Apps" else "Add to Dock",
            visible = isFocused || isEmptyDock
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Icon-only '+' end-cap card (single focus target via clickable)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = cardWidth, height = cardHeight)
                .clip(shape)
                .background(bgColor.copy(alpha = if (isDimmed) 0.35f else 0.92f))
                .border(
                    width = if (isFocused) 2.5.dp else 1.5.dp,
                    brush = borderBrush,
                    shape = shape
                )
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .focusProperties {
                    if (isEmptyDock) {
                        left = FocusRequester.Cancel
                    }
                    right = FocusRequester.Cancel
                }
                .onFocusChanged { state ->
                    isFocused = state.isFocused || state.hasFocus
                }
                .holdableConfirmKey(
                    enabled = !isDimmed,
                    onShortPress = onClick
                )
                .clickable(enabled = !isDimmed, onClick = onClick)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(circleSize)
                    .clip(CircleShape)
                    .background(
                        if (isFocused) AyaAccentCyan.copy(alpha = 0.24f)
                        else Color.White.copy(alpha = 0.08f)
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add App to Dock",
                    tint = if (isFocused) Color.White else AyaAccentCyan,
                    modifier = Modifier.size(if (isFocused) 32.dp else 26.dp)
                )
            }
        }
    }
}

@Composable
private fun ReorderBanner(
    appLabel: String,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(AyaSurfaceElevated)
            .border(1.5.dp, AyaAccentAmber.copy(alpha = 0.8f), RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.SwapHoriz,
            contentDescription = null,
            tint = AyaAccentAmber,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = "Moving $appLabel",
            style = MaterialTheme.typography.labelLarge,
            color = AyaTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.width(4.dp))

        SmallPillAction(
            icon = Icons.Rounded.ChevronLeft,
            label = null,
            enabled = canMoveLeft,
            tint = AyaAccentAmber,
            onClick = onMoveLeft
        )
        SmallPillAction(
            icon = Icons.Rounded.ChevronRight,
            label = null,
            enabled = canMoveRight,
            tint = AyaAccentAmber,
            onClick = onMoveRight
        )
        SmallPillAction(
            icon = Icons.Rounded.Check,
            label = "Done",
            enabled = true,
            tint = AyaSuccessGreen,
            onClick = onConfirm
        )
        SmallPillAction(
            icon = Icons.Rounded.Close,
            label = "Cancel",
            enabled = true,
            tint = AyaTextSecondary,
            onClick = onCancel
        )
    }
}

@Composable
private fun SmallPillAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String?,
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = if (enabled) 0.10f else 0.03f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (label != null) 10.dp else 6.dp, vertical = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) tint else tint.copy(alpha = 0.3f),
            modifier = Modifier.size(16.dp)
        )
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) AyaTextPrimary else AyaTextSecondary
            )
        }
    }
}

@Composable
private fun ControllerHintStrip(
    isReordering: Boolean,
    isDualScreen: Boolean,
    hasAppsInDock: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
    ) {
        if (isReordering) {
            HintPill("◀ ▶", "Shift Position")
            HintPill("A", "Confirm")
            HintPill("B", "Cancel")
        } else {
            HintPill("A", if (hasAppsInDock) "Launch" else "Add Apps")
            if (hasAppsInDock) {
                HintPill("Hold A", "Move / Remove")
            }
            if (!isDualScreen) {
                HintPill("Y / Swipe ↑", "All Apps")
            } else {
                HintPill("Bottom Screen", "App Drawer")
            }
            HintPill("Start", "Settings")
        }
    }
}

@Composable
private fun HintPill(keyLabel: String, actionLabel: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = keyLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = AyaTextPrimary
            )
        }
        Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelSmall,
            color = AyaTextSecondary
        )
    }
}
