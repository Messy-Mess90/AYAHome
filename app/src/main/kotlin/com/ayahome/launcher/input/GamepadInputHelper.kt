package com.ayahome.launcher.input

import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Translates handheld gamepad left analog stick and HAT axis deflections into crisp synthetic
 * DPAD [KeyEvent]s with deadzone filtering and smooth repeat throttling.
 * Ensures consistent 60/120Hz controller navigation across AYANEO, AYN, Retroid, and XInput pads.
 */
class AnalogStickNavigator(
    private val dispatchKeyEvent: (KeyEvent) -> Unit,
    private val deadzone: Float = 0.55f,
    private val repeatDelayMs: Long = 175L
) {
    private var lastDirectionKey: Int = KeyEvent.KEYCODE_UNKNOWN
    private var lastEmitTimeMs: Long = 0L

    fun onGenericMotionEvent(event: MotionEvent): Boolean {
        val isJoystick = (event.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (event.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        if (!isJoystick || event.action != MotionEvent.ACTION_MOVE) return false

        // Only synthesize DPAD events from the Left Analog Stick (AXIS_X / AXIS_Y).
        // Physical D-pad / HAT axes are already translated to KEYCODE_DPAD_* by Android, so
        // re-emitting HAT events here would cause double-stepping / focus flicker.
        val x = centeredAxis(event, MotionEvent.AXIS_X)
        val y = centeredAxis(event, MotionEvent.AXIS_Y)

        val directionKey = when {
            abs(x) < deadzone && abs(y) < deadzone -> KeyEvent.KEYCODE_UNKNOWN
            abs(x) >= abs(y) -> if (x < 0f) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
            else -> if (y < 0f) KeyEvent.KEYCODE_DPAD_UP else KeyEvent.KEYCODE_DPAD_DOWN
        }

        if (directionKey == KeyEvent.KEYCODE_UNKNOWN) {
            lastDirectionKey = KeyEvent.KEYCODE_UNKNOWN
            return false
        }

        val now = SystemClock.uptimeMillis()
        val shouldEmit = directionKey != lastDirectionKey || (now - lastEmitTimeMs) >= repeatDelayMs
        if (shouldEmit) {
            lastDirectionKey = directionKey
            lastEmitTimeMs = now
            val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, directionKey, 0)
            val up = KeyEvent(now, now, KeyEvent.ACTION_UP, directionKey, 0)
            dispatchKeyEvent(down)
            dispatchKeyEvent(up)
        }
        return true
    }

    private fun centeredAxis(event: MotionEvent, axis: Int): Float {
        val range = event.device?.getMotionRange(axis, event.source)
        val value = event.getAxisValue(axis)
        val flat = range?.flat ?: 0.1f
        return if (abs(value) > flat) value else 0f
    }
}

/**
 * Checks whether a native Android [KeyEvent] key code represents a handheld confirm button
 * (A button, D-pad Center, or Enter).
 */
fun isConfirmKeyCode(keyCode: Int): Boolean {
    return keyCode == KeyEvent.KEYCODE_BUTTON_A ||
        keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
        keyCode == KeyEvent.KEYCODE_ENTER ||
        keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
}

fun isBackKeyCode(keyCode: Int): Boolean {
    return keyCode == KeyEvent.KEYCODE_BUTTON_B ||
        keyCode == KeyEvent.KEYCODE_BACK ||
        keyCode == KeyEvent.KEYCODE_ESCAPE
}

/**
 * Compose modifier supporting authentic console short-press vs sustained long-press on the
 * handheld confirm button (A / DPAD_CENTER / ENTER).
 *
 * - Release before [holdDurationMs]: invokes [onShortPress].
 * - Hold for >= [holdDurationMs]: invokes [onLongPress] and consumes the subsequent KeyUp
 *   so the app is never accidentally launched when opening the context menu.
 */
fun Modifier.holdableConfirmKey(
    enabled: Boolean = true,
    holdDurationMs: Long = 450L,
    onShortPress: () -> Unit,
    onLongPress: (() -> Unit)? = null
): Modifier = composed {
    val scope = rememberCoroutineScope()
    var holdJob by remember { mutableStateOf<Job?>(null) }
    var longPressFired by remember { mutableStateOf(false) }

    this.onPreviewKeyEvent { keyEvent ->
        if (!enabled) return@onPreviewKeyEvent false
        val native = keyEvent.nativeKeyEvent
        if (!isConfirmKeyCode(native.keyCode)) return@onPreviewKeyEvent false

        when (keyEvent.type) {
            KeyEventType.KeyDown -> {
                if (native.repeatCount == 0) {
                    longPressFired = false
                    holdJob?.cancel()
                    if (onLongPress != null) {
                        holdJob = scope.launch {
                            delay(holdDurationMs)
                            longPressFired = true
                            onLongPress()
                        }
                    }
                }
                true
            }

            KeyEventType.KeyUp -> {
                holdJob?.cancel()
                holdJob = null
                if (!longPressFired) {
                    onShortPress()
                }
                longPressFired = false
                true
            }

            else -> false
        }
    }
}
