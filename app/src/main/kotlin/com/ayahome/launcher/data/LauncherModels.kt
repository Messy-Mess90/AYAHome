package com.ayahome.launcher.data

import android.content.ComponentName
import android.os.UserHandle
import kotlinx.serialization.Serializable

/**
 * Persisted representation of a single app pinned to the AYAHome dock.
 * Stored as an ordered list with unlimited capacity and empty initial state.
 */
@Serializable
data class DockEntry(
    val componentFlatName: String
)

/**
 * Persisted representation of an Android AppWidget placed on the widget canvas above the dock.
 */
@Serializable
data class WidgetPlacement(
    val appWidgetId: Int,
    val providerFlatName: String,
    val col: Int,
    val row: Int,
    val colSpan: Int,
    val rowSpan: Int
)

/**
 * Lightweight immutable model of an installed launchable Android application.
 * Icons are loaded and cached separately so lists remain lightweight during 120Hz scrolling.
 */
data class AppInfo(
    val componentName: ComponentName,
    val packageName: String,
    val label: String,
    val userHandle: UserHandle
) {
    val flatName: String get() = componentName.flattenToString()
}

/**
 * Current physical/logical display topology detected via Android DisplayManager.
 */
sealed interface DisplayTopology {
    val primaryDisplayId: Int

    data class SingleScreen(
        override val primaryDisplayId: Int,
        val widthPx: Int,
        val heightPx: Int
    ) : DisplayTopology

    data class DualScreen(
        override val primaryDisplayId: Int,
        val primaryWidthPx: Int,
        val primaryHeightPx: Int,
        val secondaryDisplayId: Int,
        val secondaryWidthPx: Int,
        val secondaryHeightPx: Int
    ) : DisplayTopology
}

/**
 * User preference for single-screen vs dual-screen detection.
 */
enum class DisplayModePreference {
    AUTO,
    FORCE_SINGLE,
    FORCE_DUAL
}

/**
 * Active wallpaper source: either the pre-bundled drawable resource or a user-selected image
 * copied into internal app storage so permissions persist across reboots.
 */
sealed interface WallpaperSource {
    data object BundledDefault : WallpaperSource
    data class CustomFile(val filePath: String, val version: Long) : WallpaperSource
}
