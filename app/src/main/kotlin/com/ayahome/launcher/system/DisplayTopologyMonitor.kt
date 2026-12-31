package com.ayahome.launcher.system

import android.content.Context
import android.hardware.display.DeviceProductInfo
import android.hardware.display.DisplayManager
import android.hardware.input.InputManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.InputDevice
import com.ayahome.launcher.data.DisplayModePreference
import com.ayahome.launcher.data.DisplayTopology
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pure heuristic helper determining whether a non-default Android display represents an actual
 * secondary screen (built-in dual-screen handheld panel or connected external monitor) vs a
 * phantom/dummy internal display node exposed by some Qualcomm handheld firmwares (e.g. Odin2's
 * always-on `Built-in Screen` / `QCM` stub with `touch NONE`).
 */
object SecondaryDisplayClassifier {

    fun isGenuineSecondaryDisplay(
        displayId: Int,
        state: Int,
        flags: Int,
        name: String?,
        connectionToSinkType: Int?,
        manufacturerPnpId: String?,
        touchscreenCount: Int,
        allowAnyActiveSecondary: Boolean
    ): Boolean {
        if (displayId == Display.DEFAULT_DISPLAY) return false
        if (state == Display.STATE_OFF) return false
        val isPrivate = (flags and Display.FLAG_PRIVATE) != 0
        if (isPrivate) return false

        // When user explicitly selects FORCE_DUAL, accept any active public secondary display
        if (allowAnyActiveSecondary) return true

        // 1. Real dual-screen handhelds (e.g. AYN Thor, AYANEO Pocket DS, Flip DS) expose at least
        //    two independent touchscreen input devices (top + bottom panels).
        if (touchscreenCount >= 2) return true

        // 2. Real external HDMI / USB-C DP monitors report a direct or transitive sink connection
        //    on Android 12+ (API 31+).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && connectionToSinkType != null) {
            if (connectionToSinkType == DeviceProductInfo.CONNECTION_TO_SINK_DIRECT ||
                connectionToSinkType == DeviceProductInfo.CONNECTION_TO_SINK_TRANSITIVE
            ) {
                return true
            }
        }

        // 3. Reject phantom Qualcomm/OEM internal display stubs named "Built-in Screen" with
        //    no second touchscreen and unknown/built-in sink type (e.g. Odin2 port=132 stub).
        val normalizedName = name?.trim().orEmpty()
        val looksLikeBuiltInStub = normalizedName.equals("Built-in Screen", ignoreCase = true) ||
            (normalizedName.isEmpty() && manufacturerPnpId.equals("QCM", ignoreCase = true))

        return !looksLikeBuiltInStub
    }
}

/**
 * Monitors Android [DisplayManager] and [InputManager] in real time to detect whether the handheld
 * is operating in single-screen mode or dual-screen mode.
 */
class DisplayTopologyMonitor(appContext: Context) {

    private val displayManager = appContext.getSystemService(DisplayManager::class.java)
    private val inputManager = appContext.getSystemService(InputManager::class.java)

    @Volatile
    private var modePreference: DisplayModePreference = DisplayModePreference.AUTO

    private val _topology = MutableStateFlow(computeTopology())
    val topology: StateFlow<DisplayTopology> = _topology.asStateFlow()

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = updateTopology()
        override fun onDisplayRemoved(displayId: Int) = updateTopology()
        override fun onDisplayChanged(displayId: Int) = updateTopology()
    }

    private val inputDeviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = updateTopology()
        override fun onInputDeviceRemoved(deviceId: Int) = updateTopology()
        override fun onInputDeviceChanged(deviceId: Int) = updateTopology()
    }

    init {
        val mainHandler = Handler(Looper.getMainLooper())
        displayManager?.registerDisplayListener(displayListener, mainHandler)
        inputManager?.registerInputDeviceListener(inputDeviceListener, mainHandler)
        updateTopology()
    }

    fun setModePreference(preference: DisplayModePreference) {
        if (modePreference != preference) {
            modePreference = preference
            updateTopology()
        }
    }

    fun updateTopology() {
        _topology.value = computeTopology()
    }

    fun findSecondaryDisplay(): Display? {
        if (modePreference == DisplayModePreference.FORCE_SINGLE) return null
        val dm = displayManager ?: return null
        val touchscreenCount = countActiveTouchscreens()
        val allowAny = modePreference == DisplayModePreference.FORCE_DUAL

        val presentationDisplays = dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .filter { isUsableSecondaryDisplay(it, touchscreenCount, allowAny) }
        if (presentationDisplays.isNotEmpty()) {
            return presentationDisplays.first()
        }

        return dm.displays.firstOrNull { isUsableSecondaryDisplay(it, touchscreenCount, allowAny) }
    }

    private fun isUsableSecondaryDisplay(
        display: Display,
        touchscreenCount: Int,
        allowAnyActiveSecondary: Boolean
    ): Boolean {
        val productInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { display.deviceProductInfo }.getOrNull()
        } else {
            null
        }
        val sinkType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            productInfo?.connectionToSinkType
        } else {
            null
        }
        val pnpId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            productInfo?.manufacturerPnpId
        } else {
            null
        }

        return SecondaryDisplayClassifier.isGenuineSecondaryDisplay(
            displayId = display.displayId,
            state = display.state,
            flags = display.flags,
            name = display.name,
            connectionToSinkType = sinkType,
            manufacturerPnpId = pnpId,
            touchscreenCount = touchscreenCount,
            allowAnyActiveSecondary = allowAnyActiveSecondary
        )
    }

    private fun countActiveTouchscreens(): Int {
        val im = inputManager ?: return 1
        var count = 0
        for (id in im.inputDeviceIds) {
            val device = im.getInputDevice(id) ?: continue
            if (device.isVirtual) continue
            if (device.supportsSource(InputDevice.SOURCE_TOUCHSCREEN)) {
                count++
            }
        }
        return count
    }

    private fun computeTopology(): DisplayTopology {
        val dm = displayManager
        val primary = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val primaryW = primary?.mode?.physicalWidth ?: 1920
        val primaryH = primary?.mode?.physicalHeight ?: 1080

        val secondary = findSecondaryDisplay()
        return if (secondary != null) {
            DisplayTopology.DualScreen(
                primaryDisplayId = Display.DEFAULT_DISPLAY,
                primaryWidthPx = primaryW,
                primaryHeightPx = primaryH,
                secondaryDisplayId = secondary.displayId,
                secondaryWidthPx = secondary.mode.physicalWidth,
                secondaryHeightPx = secondary.mode.physicalHeight
            )
        } else {
            DisplayTopology.SingleScreen(
                primaryDisplayId = Display.DEFAULT_DISPLAY,
                widthPx = primaryW,
                heightPx = primaryH
            )
        }
    }
}
