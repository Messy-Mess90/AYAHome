package com.ayahome.launcher.ui.components

import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ayahome.launcher.data.WidgetGridLogic
import com.ayahome.launcher.data.WidgetPlacement
import com.ayahome.launcher.input.holdableConfirmKey
import com.ayahome.launcher.ui.theme.AyaAccentAmber
import com.ayahome.launcher.ui.theme.AyaAccentCyan
import com.ayahome.launcher.ui.theme.AyaBorderSubtle
import com.ayahome.launcher.ui.theme.AyaDangerRed
import com.ayahome.launcher.ui.theme.AyaSuccessGreen
import com.ayahome.launcher.ui.theme.AyaSurfaceElevated
import com.ayahome.launcher.ui.theme.AyaTextPrimary
import com.ayahome.launcher.ui.theme.AyaTextSecondary
import com.ayahome.launcher.widget.LauncherWidgetManager
import kotlin.math.roundToInt

/**
 * Bounded Android AppWidgetHost canvas positioned strictly ABOVE the AYAHome app dock.
 *
 * - Long-press empty canvas space to add a standard Android widget.
 * - Long-press any placed widget (touch or controller Hold-A) to move, resize, or remove it.
 * - Clamped strictly to the canvas grid so widgets can never overlap the app dock.
 */
@Composable
fun WidgetCanvas(
    widgets: List<WidgetPlacement>,
    editingWidgetId: Int?,
    widgetManager: LauncherWidgetManager,
    onCanvasGridMeasured: (cols: Int, rows: Int) -> Unit,
    onLongPressEmptyCanvas: () -> Unit,
    onSelectWidgetForEdit: (Int) -> Unit,
    onMoveWidget: (widgetId: Int, deltaCol: Int, deltaRow: Int, gridCols: Int, gridRows: Int) -> Unit,
    onResizeWidget: (widgetId: Int, deltaColSpan: Int, deltaRowSpan: Int, gridCols: Int, gridRows: Int) -> Unit,
    onCommitWidgetPlacement: (WidgetPlacement, gridCols: Int, gridRows: Int) -> Unit,
    onRemoveWidget: (Int) -> Unit,
    onFinishEditing: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .clipToBounds()
            .padding(horizontal = 24.dp, vertical = 4.dp)
            .pointerInput(editingWidgetId) {
                detectTapGestures(
                    onTap = {
                        if (editingWidgetId != null) onFinishEditing()
                    },
                    onLongPress = {
                        if (editingWidgetId == null) {
                            onLongPressEmptyCanvas()
                        }
                    }
                )
            }
    ) {
        val density = LocalDensity.current
        val canvasWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val canvasHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        val gridCols = if (maxWidth >= 600.dp) WidgetGridLogic.DEFAULT_GRID_COLS else 4
        val gridRows = if (maxHeight >= 320.dp) WidgetGridLogic.DEFAULT_GRID_ROWS else 2
        onCanvasGridMeasured(gridCols, gridRows)

        val cellWidthPx = canvasWidthPx / gridCols
        val cellHeightPx = canvasHeightPx / gridRows
        val cellWidthDp = maxWidth / gridCols
        val cellHeightDp = maxHeight / gridRows

        // Subtle grid guide overlay while editing a widget
        AnimatedVisibility(
            visible = editingWidgetId != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val inset = 6.dp.toPx()
                for (r in 0 until gridRows) {
                    for (c in 0 until gridCols) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.14f),
                            topLeft = Offset(c * cellWidthPx + inset, r * cellHeightPx + inset),
                            size = Size(cellWidthPx - inset * 2, cellHeightPx - inset * 2),
                            cornerRadius = CornerRadius(14.dp.toPx()),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }
            }
        }

        // Placed Android AppWidgets
        widgets.forEach { rawPlacement ->
            val placement = WidgetGridLogic.clampPlacement(rawPlacement, gridCols, gridRows)
            val isEditing = editingWidgetId == placement.appWidgetId

            key(placement.appWidgetId) {
                PlacedWidgetCell(
                    placement = placement,
                    isEditing = isEditing,
                    gridCols = gridCols,
                    gridRows = gridRows,
                    cellWidthPx = cellWidthPx,
                    cellHeightPx = cellHeightPx,
                    cellWidthDp = cellWidthDp.value,
                    cellHeightDp = cellHeightDp.value,
                    widgetManager = widgetManager,
                    onEnterEditMode = { onSelectWidgetForEdit(placement.appWidgetId) },
                    onMoveStep = { dCol, dRow ->
                        onMoveWidget(placement.appWidgetId, dCol, dRow, gridCols, gridRows)
                    },
                    onResizeStep = { dW, dH ->
                        onResizeWidget(placement.appWidgetId, dW, dH, gridCols, gridRows)
                    },
                    onCommitPlacement = { updated ->
                        onCommitWidgetPlacement(updated, gridCols, gridRows)
                    },
                    onRemove = { onRemoveWidget(placement.appWidgetId) },
                    onFinishEditing = onFinishEditing
                )
            }
        }

        // Floating edit toolbar anchored safely inside the top of the widget canvas
        val activeWidget = widgets.firstOrNull { it.appWidgetId == editingWidgetId }
        AnimatedVisibility(
            visible = activeWidget != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            if (activeWidget != null) {
                WidgetEditToolbar(
                    placement = activeWidget,
                    onMove = { dx, dy ->
                        onMoveWidget(activeWidget.appWidgetId, dx, dy, gridCols, gridRows)
                    },
                    onResize = { dw, dh ->
                        onResizeWidget(activeWidget.appWidgetId, dw, dh, gridCols, gridRows)
                    },
                    onRemove = { onRemoveWidget(activeWidget.appWidgetId) },
                    onDone = onFinishEditing
                )
            }
        }
    }
}

@Composable
private fun PlacedWidgetCell(
    placement: WidgetPlacement,
    isEditing: Boolean,
    gridCols: Int,
    gridRows: Int,
    cellWidthPx: Float,
    cellHeightPx: Float,
    cellWidthDp: Float,
    cellHeightDp: Float,
    widgetManager: LauncherWidgetManager,
    onEnterEditMode: () -> Unit,
    onMoveStep: (Int, Int) -> Unit,
    onResizeStep: (Int, Int) -> Unit,
    onCommitPlacement: (WidgetPlacement) -> Unit,
    onRemove: () -> Unit,
    onFinishEditing: () -> Unit
) {
    val providerInfo = remember(placement.appWidgetId) {
        widgetManager.getProviderInfo(placement.appWidgetId)
    }

    var isFocused by remember { mutableStateOf(false) }
    var dragOffsetX by remember(placement) { mutableFloatStateOf(0f) }
    var dragOffsetY by remember(placement) { mutableFloatStateOf(0f) }
    var resizeDeltaX by remember(placement) { mutableFloatStateOf(0f) }
    var resizeDeltaY by remember(placement) { mutableFloatStateOf(0f) }

    val widthDp = (placement.colSpan * cellWidthDp).coerceAtLeast(64f)
    val heightDp = (placement.rowSpan * cellHeightDp).coerceAtLeast(48f)

    val xPx = (placement.col * cellWidthPx + dragOffsetX).roundToInt()
    val yPx = (placement.row * cellHeightPx + dragOffsetY).roundToInt()

    val shape = RoundedCornerShape(18.dp)
    val borderColor = when {
        isEditing -> AyaAccentAmber
        isFocused -> AyaAccentCyan
        else -> Color.Transparent
    }

    Box(
        modifier = Modifier
            .offset { IntOffset(xPx, yPx) }
            .size(
                width = (widthDp + (resizeDeltaX / (cellWidthPx / cellWidthDp).coerceAtLeast(1f))).dp
                    .coerceAtLeast(72.dp),
                height = (heightDp + (resizeDeltaY / (cellHeightPx / cellHeightDp).coerceAtLeast(1f))).dp
                    .coerceAtLeast(56.dp)
            )
            .padding(6.dp)
            .clip(shape)
            .border(if (isEditing || isFocused) 2.5.dp else 0.dp, borderColor, shape)
            .onFocusChanged { isFocused = it.isFocused }
            .onPreviewKeyEvent { keyEvent ->
                if (!isEditing || keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        onMoveStep(-1, 0); true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        onMoveStep(1, 0); true
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        onMoveStep(0, -1); true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        onMoveStep(0, 1); true
                    }
                    KeyEvent.KEYCODE_BUTTON_L1 -> {
                        onResizeStep(-1, 0); true
                    }
                    KeyEvent.KEYCODE_BUTTON_R1 -> {
                        onResizeStep(1, 0); true
                    }
                    KeyEvent.KEYCODE_BUTTON_X -> {
                        onRemove(); true
                    }
                    else -> false
                }
            }
            .holdableConfirmKey(
                onShortPress = {
                    if (isEditing) onFinishEditing()
                },
                onLongPress = {
                    if (!isEditing) onEnterEditMode()
                }
            )
            .focusable()
    ) {
        if (providerInfo != null) {
            AndroidView(
                factory = { ctx ->
                    widgetManager.createHostView(
                        hostContext = ctx,
                        appWidgetId = placement.appWidgetId,
                        info = providerInfo,
                        widthDp = widthDp.roundToInt(),
                        heightDp = heightDp.roundToInt(),
                        onLongPress = onEnterEditMode
                    )
                },
                update = { hostView ->
                    hostView.onWidgetLongPress = onEnterEditMode
                    widgetManager.updateHostViewSize(hostView, widthDp.roundToInt(), heightDp.roundToInt())
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Graceful fallback if widget provider was uninstalled
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(AyaSurfaceElevated)
                    .clickable(onClick = onEnterEditMode)
                    .padding(12.dp)
            ) {
                Text(
                    text = "Widget unavailable\nHold to remove",
                    style = MaterialTheme.typography.labelMedium,
                    color = AyaTextSecondary
                )
            }
        }

        // Touch drag overlay + bottom-right resize handle while in Widget Edit Mode
        if (isEditing) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AyaAccentAmber.copy(alpha = 0.12f))
                    .pointerInput(placement, cellWidthPx, cellHeightPx) {
                        detectDragGestures(
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetX += dragAmount.x
                                dragOffsetY += dragAmount.y
                            },
                            onDragEnd = {
                                val dCol = (dragOffsetX / cellWidthPx).roundToInt()
                                val dRow = (dragOffsetY / cellHeightPx).roundToInt()
                                dragOffsetX = 0f
                                dragOffsetY = 0f
                                if (dCol != 0 || dRow != 0) {
                                    onCommitPlacement(
                                        WidgetGridLogic.clampPlacement(
                                            placement.copy(
                                                col = placement.col + dCol,
                                                row = placement.row + dRow
                                            ),
                                            gridCols,
                                            gridRows
                                        )
                                    )
                                }
                            },
                            onDragCancel = {
                                dragOffsetX = 0f
                                dragOffsetY = 0f
                            }
                        )
                    }
            ) {
                // Top-left drag indicator badge
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(AyaSurfaceElevated)
                        .border(1.dp, AyaAccentAmber, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenWith,
                        contentDescription = "Drag to move widget",
                        tint = AyaAccentAmber,
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Bottom-right touch resize handle
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(AyaAccentCyan)
                        .pointerInput(placement, cellWidthPx, cellHeightPx) {
                            detectDragGestures(
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    resizeDeltaX += dragAmount.x
                                    resizeDeltaY += dragAmount.y
                                },
                                onDragEnd = {
                                    val dW = (resizeDeltaX / cellWidthPx).roundToInt()
                                    val dH = (resizeDeltaY / cellHeightPx).roundToInt()
                                    resizeDeltaX = 0f
                                    resizeDeltaY = 0f
                                    if (dW != 0 || dH != 0) {
                                        onCommitPlacement(
                                            WidgetGridLogic.clampPlacement(
                                                placement.copy(
                                                    colSpan = placement.colSpan + dW,
                                                    rowSpan = placement.rowSpan + dH
                                                ),
                                                gridCols,
                                                gridRows
                                            )
                                        )
                                    }
                                },
                                onDragCancel = {
                                    resizeDeltaX = 0f
                                    resizeDeltaY = 0f
                                }
                            )
                        }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Drag to resize widget",
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetEditToolbar(
    placement: WidgetPlacement,
    onMove: (Int, Int) -> Unit,
    onResize: (Int, Int) -> Unit,
    onRemove: () -> Unit,
    onDone: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(AyaSurfaceElevated)
            .border(1.5.dp, AyaAccentAmber.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = "${placement.colSpan}×${placement.rowSpan}",
            style = MaterialTheme.typography.labelMedium,
            color = AyaAccentAmber,
            modifier = Modifier.padding(end = 4.dp)
        )

        ToolbarIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Move Left") { onMove(-1, 0) }
        ToolbarIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Move Right") { onMove(1, 0) }
        ToolbarIconButton(Icons.Rounded.KeyboardArrowUp, "Move Up") { onMove(0, -1) }
        ToolbarIconButton(Icons.Rounded.KeyboardArrowDown, "Move Down") { onMove(0, 1) }

        Text(text = "|", color = AyaBorderSubtle)

        ToolbarChip("W-", onClick = { onResize(-1, 0) })
        ToolbarChip("W+", onClick = { onResize(1, 0) })
        ToolbarChip("H-", onClick = { onResize(0, -1) })
        ToolbarChip("H+", onClick = { onResize(0, 1) })

        Text(text = "|", color = AyaBorderSubtle)

        ToolbarIconButton(
            icon = Icons.Rounded.DeleteOutline,
            contentDescription = "Remove Widget",
            tint = AyaDangerRed,
            onClick = onRemove
        )
        ToolbarIconButton(
            icon = Icons.Rounded.Check,
            contentDescription = "Done Editing Widget",
            tint = AyaSuccessGreen,
            onClick = onDone
        )
    }
}

@Composable
private fun ToolbarIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color = AyaTextPrimary,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(if (focused) AyaAccentCyan.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f))
            .border(if (focused) 1.5.dp else 0.dp, if (focused) AyaAccentCyan else Color.Transparent, CircleShape)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .holdableConfirmKey(onShortPress = onClick)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun ToolbarChip(
    label: String,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) AyaAccentCyan.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f))
            .border(if (focused) 1.5.dp else 0.dp, if (focused) AyaAccentCyan else Color.Transparent, RoundedCornerShape(10.dp))
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .holdableConfirmKey(onShortPress = onClick)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AyaTextPrimary
        )
    }
}
