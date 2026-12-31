package com.ayahome.launcher.system

import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.ayahome.launcher.data.AppInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Discovers all launchable Android applications via [LauncherApps], observes live package
 * additions/removals/updates, and provides an in-memory high-resolution icon cache.
 */
class InstalledAppCatalog(private val appContext: Context) {

    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _installedApps = MutableStateFlow<List<AppInfo>>(emptyList())
    val installedApps: StateFlow<List<AppInfo>> = _installedApps.asStateFlow()

    private val _hasLoadedOnce = MutableStateFlow(false)
    val hasLoadedOnce: StateFlow<Boolean> = _hasLoadedOnce.asStateFlow()

    private val activityInfoByFlatName = mutableMapOf<String, LauncherActivityInfo>()
    private val iconCache = object : LruCache<String, ImageBitmap>(256) {}

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String?, user: UserHandle?) {
            evictPackageIcons(packageName)
            refreshApps()
        }

        override fun onPackageAdded(packageName: String?, user: UserHandle?) {
            refreshApps()
        }

        override fun onPackageChanged(packageName: String?, user: UserHandle?) {
            evictPackageIcons(packageName)
            refreshApps()
        }

        override fun onPackagesAvailable(
            packageNames: Array<out String>?,
            user: UserHandle?,
            replacing: Boolean
        ) {
            packageNames?.forEach { evictPackageIcons(it) }
            refreshApps()
        }

        override fun onPackagesUnavailable(
            packageNames: Array<out String>?,
            user: UserHandle?,
            replacing: Boolean
        ) {
            packageNames?.forEach { evictPackageIcons(it) }
            refreshApps()
        }
    }

    init {
        runCatching {
            launcherApps?.registerCallback(callback, Handler(Looper.getMainLooper()))
        }
        refreshApps()
    }

    fun refreshApps() {
        scope.launch {
            val service = launcherApps ?: return@launch
            val selfPackage = appContext.packageName
            val userHandle = Process.myUserHandle()

            val activities = runCatching {
                service.getActivityList(null, userHandle)
            }.getOrDefault(emptyList())

            val mapped = mutableListOf<AppInfo>()
            val newLookup = mutableMapOf<String, LauncherActivityInfo>()

            for (info in activities) {
                val component = info.componentName
                if (component.packageName == selfPackage) continue
                val flat = component.flattenToString()
                newLookup[flat] = info
                mapped += AppInfo(
                    componentName = component,
                    packageName = component.packageName,
                    label = info.label?.toString()?.trim().orEmpty()
                        .ifEmpty { component.packageName },
                    userHandle = info.user
                )
            }

            mapped.sortWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })

            synchronized(activityInfoByFlatName) {
                activityInfoByFlatName.clear()
                activityInfoByFlatName.putAll(newLookup)
            }
            _installedApps.value = mapped
            _hasLoadedOnce.value = true
        }
    }

    fun getCachedIcon(flatName: String): ImageBitmap? = synchronized(iconCache) {
        iconCache.get(flatName)
    }

    suspend fun loadIcon(appInfo: AppInfo, iconSizePx: Int = 192): ImageBitmap? {
        getCachedIcon(appInfo.flatName)?.let { return it }

        return withContext(Dispatchers.IO) {
            val activityInfo = synchronized(activityInfoByFlatName) {
                activityInfoByFlatName[appInfo.flatName]
            }
            val drawable = runCatching {
                activityInfo?.getBadgedIcon(appContext.resources.displayMetrics.densityDpi)
                    ?: appContext.packageManager.getActivityIcon(appInfo.componentName)
            }.getOrNull() ?: return@withContext null

            val bitmap = runCatching {
                val size = iconSizePx.coerceAtLeast(96)
                renderFullBleedSquareIcon(drawable, size).asImageBitmap()
            }.getOrNull() ?: return@withContext null

            synchronized(iconCache) {
                iconCache.put(appInfo.flatName, bitmap)
            }
            bitmap
        }
    }

    private fun renderFullBleedSquareIcon(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is AdaptiveIconDrawable) {
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            // Render background + foreground directly at the exact 108dp->72dp adaptive icon scale
            // without the OEM's circular mask so Compose clips every icon into a crisp rounded square.
            val inset = (sizePx * AdaptiveIconDrawable.getExtraInsetFraction()).toInt()
            val left = -inset
            val top = -inset
            val right = sizePx + inset
            val bottom = sizePx + inset

            drawable.background?.let { bg ->
                bg.setBounds(left, top, right, bottom)
                bg.draw(canvas)
            }
            drawable.foreground?.let { fg ->
                fg.setBounds(left, top, right, bottom)
                fg.draw(canvas)
            }
            return bitmap
        }
        return drawable.toBitmap(width = sizePx, height = sizePx)
    }

    private fun evictPackageIcons(packageName: String?) {
        if (packageName.isNullOrBlank()) return
        synchronized(iconCache) {
            val snapshot = iconCache.snapshot()
            for (key in snapshot.keys) {
                if (key.startsWith("$packageName/")) {
                    iconCache.remove(key)
                }
            }
        }
    }
}
