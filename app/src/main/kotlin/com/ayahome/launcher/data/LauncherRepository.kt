package com.ayahome.launcher.data

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ayahome_launcher_prefs"
)

/**
 * Shared single source of truth for dock order, widget canvas placements, and wallpaper overrides.
 * Backed by Jetpack DataStore Preferences so both the top display (MainActivity) and bottom display
 * (SecondaryDrawerActivity) stay instantaneously synchronized across sessions and reboots.
 */
class LauncherRepository(private val appContext: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val DOCK_ENTRIES_JSON = stringPreferencesKey("dock_entries_json")
        val WIDGET_PLACEMENTS_JSON = stringPreferencesKey("widget_placements_json")
        val CUSTOM_WALLPAPER_PATH = stringPreferencesKey("custom_wallpaper_path")
        val CUSTOM_WALLPAPER_VERSION = longPreferencesKey("custom_wallpaper_version")
        val DISPLAY_MODE_PREF = stringPreferencesKey("display_mode_pref")
    }

    /**
     * Ordered list of dock apps.
     * Intentionally defaults to an EMPTY list on first launch (never auto-populated).
     */
    val dockEntries: Flow<List<DockEntry>> = appContext.launcherDataStore.data.map { prefs ->
        val raw = prefs[Keys.DOCK_ENTRIES_JSON] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<DockEntry>>(raw) }.getOrDefault(emptyList())
    }

    /**
     * Persisted Android AppWidget placements on the canvas above the dock.
     */
    val widgetPlacements: Flow<List<WidgetPlacement>> = appContext.launcherDataStore.data.map { prefs ->
        val raw = prefs[Keys.WIDGET_PLACEMENTS_JSON] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<WidgetPlacement>>(raw) }.getOrDefault(emptyList())
    }

    /**
     * Active wallpaper source: defaults to [WallpaperSource.BundledDefault] unless overridden.
     */
    val wallpaperSource: Flow<WallpaperSource> = appContext.launcherDataStore.data.map { prefs ->
        val path = prefs[Keys.CUSTOM_WALLPAPER_PATH]
        val version = prefs[Keys.CUSTOM_WALLPAPER_VERSION] ?: 0L
        if (!path.isNullOrBlank() && File(path).exists()) {
            WallpaperSource.CustomFile(path, version)
        } else {
            WallpaperSource.BundledDefault
        }
    }

    val displayModePreference: Flow<DisplayModePreference> = appContext.launcherDataStore.data.map { prefs ->
        val raw = prefs[Keys.DISPLAY_MODE_PREF]
        runCatching { DisplayModePreference.valueOf(raw ?: "") }
            .getOrDefault(DisplayModePreference.AUTO)
    }

    suspend fun setDisplayModePreference(mode: DisplayModePreference) {
        appContext.launcherDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_MODE_PREF] = mode.name
        }
    }

    suspend fun addAppToDock(componentFlatName: String): Boolean {
        var added = false
        appContext.launcherDataStore.edit { prefs ->
            val current = decodeDock(prefs[Keys.DOCK_ENTRIES_JSON])
            val updated = DockOrderLogic.appendApp(current, componentFlatName)
            added = updated.size > current.size
            if (added) {
                prefs[Keys.DOCK_ENTRIES_JSON] = json.encodeToString(updated)
            }
        }
        return added
    }

    suspend fun removeAppFromDock(componentFlatName: String) {
        appContext.launcherDataStore.edit { prefs ->
            val current = decodeDock(prefs[Keys.DOCK_ENTRIES_JSON])
            val updated = DockOrderLogic.removeApp(current, componentFlatName)
            prefs[Keys.DOCK_ENTRIES_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun saveDockOrder(entries: List<DockEntry>) {
        appContext.launcherDataStore.edit { prefs ->
            prefs[Keys.DOCK_ENTRIES_JSON] = json.encodeToString(entries)
        }
    }

    suspend fun moveDockItem(fromIndex: Int, toIndex: Int) {
        appContext.launcherDataStore.edit { prefs ->
            val current = decodeDock(prefs[Keys.DOCK_ENTRIES_JSON])
            val updated = DockOrderLogic.moveApp(current, fromIndex, toIndex)
            prefs[Keys.DOCK_ENTRIES_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun addWidgetPlacement(
        appWidgetId: Int,
        providerFlatName: String,
        desiredColSpan: Int,
        desiredRowSpan: Int,
        gridCols: Int = WidgetGridLogic.DEFAULT_GRID_COLS,
        gridRows: Int = WidgetGridLogic.DEFAULT_GRID_ROWS
    ) {
        appContext.launcherDataStore.edit { prefs ->
            val current = decodeWidgets(prefs[Keys.WIDGET_PLACEMENTS_JSON])
            if (current.any { it.appWidgetId == appWidgetId }) return@edit
            val placement = WidgetGridLogic.placeNewWidget(
                existing = current,
                appWidgetId = appWidgetId,
                providerFlatName = providerFlatName,
                desiredColSpan = desiredColSpan,
                desiredRowSpan = desiredRowSpan,
                gridCols = gridCols,
                gridRows = gridRows
            )
            prefs[Keys.WIDGET_PLACEMENTS_JSON] = json.encodeToString(current + placement)
        }
    }

    suspend fun updateWidgetPlacement(
        updated: WidgetPlacement,
        gridCols: Int = WidgetGridLogic.DEFAULT_GRID_COLS,
        gridRows: Int = WidgetGridLogic.DEFAULT_GRID_ROWS
    ) {
        appContext.launcherDataStore.edit { prefs ->
            val current = decodeWidgets(prefs[Keys.WIDGET_PLACEMENTS_JSON])
            val clamped = WidgetGridLogic.clampPlacement(updated, gridCols, gridRows)
            val next = current.map { if (it.appWidgetId == clamped.appWidgetId) clamped else it }
            prefs[Keys.WIDGET_PLACEMENTS_JSON] = json.encodeToString(next)
        }
    }

    suspend fun moveWidget(
        appWidgetId: Int,
        deltaCol: Int,
        deltaRow: Int,
        gridCols: Int = WidgetGridLogic.DEFAULT_GRID_COLS,
        gridRows: Int = WidgetGridLogic.DEFAULT_GRID_ROWS
    ) {
        appContext.launcherDataStore.edit { prefs ->
            val current = decodeWidgets(prefs[Keys.WIDGET_PLACEMENTS_JSON])
            val next = WidgetGridLogic.moveWidget(current, appWidgetId, deltaCol, deltaRow, gridCols, gridRows)
            prefs[Keys.WIDGET_PLACEMENTS_JSON] = json.encodeToString(next)
        }
    }

    suspend fun resizeWidget(
        appWidgetId: Int,
        deltaColSpan: Int,
        deltaRowSpan: Int,
        gridCols: Int = WidgetGridLogic.DEFAULT_GRID_COLS,
        gridRows: Int = WidgetGridLogic.DEFAULT_GRID_ROWS
    ) {
        appContext.launcherDataStore.edit { prefs ->
            val current = decodeWidgets(prefs[Keys.WIDGET_PLACEMENTS_JSON])
            val next = WidgetGridLogic.resizeWidget(current, appWidgetId, deltaColSpan, deltaRowSpan, gridCols, gridRows)
            prefs[Keys.WIDGET_PLACEMENTS_JSON] = json.encodeToString(next)
        }
    }

    suspend fun removeWidgetPlacement(appWidgetId: Int) {
        appContext.launcherDataStore.edit { prefs ->
            val current = decodeWidgets(prefs[Keys.WIDGET_PLACEMENTS_JSON])
            val next = current.filterNot { it.appWidgetId == appWidgetId }
            prefs[Keys.WIDGET_PLACEMENTS_JSON] = json.encodeToString(next)
        }
    }

    /**
     * Copies a user-selected image URI (from Photo Picker or Storage Access Framework) into
     * internal storage so it remains readable indefinitely without expiring URI grants.
     */
    suspend fun setCustomWallpaper(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val destFile = File(appContext.filesDir, "custom_wallpaper.img")
            val tempFile = File(appContext.filesDir, "custom_wallpaper.tmp")
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext false

            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }

            appContext.launcherDataStore.edit { prefs ->
                prefs[Keys.CUSTOM_WALLPAPER_PATH] = destFile.absolutePath
                prefs[Keys.CUSTOM_WALLPAPER_VERSION] = System.currentTimeMillis()
            }
            true
        }.getOrDefault(false)
    }

    suspend fun resetWallpaperToDefault() = withContext(Dispatchers.IO) {
        runCatching {
            File(appContext.filesDir, "custom_wallpaper.img").delete()
        }
        appContext.launcherDataStore.edit { prefs ->
            prefs.remove(Keys.CUSTOM_WALLPAPER_PATH)
            prefs[Keys.CUSTOM_WALLPAPER_VERSION] = System.currentTimeMillis()
        }
    }

    private fun decodeDock(raw: String?): List<DockEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<DockEntry>>(raw) }.getOrDefault(emptyList())
    }

    private fun decodeWidgets(raw: String?): List<WidgetPlacement> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<WidgetPlacement>>(raw) }.getOrDefault(emptyList())
    }
}
