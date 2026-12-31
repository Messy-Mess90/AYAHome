package com.ayahome.launcher

import android.app.Application
import com.ayahome.launcher.data.LauncherRepository
import com.ayahome.launcher.system.AppLauncherService
import com.ayahome.launcher.system.DisplayTopologyMonitor
import com.ayahome.launcher.system.InstalledAppCatalog
import com.ayahome.launcher.widget.LauncherWidgetManager

/**
 * Process-wide container shared between [MainActivity] (primary/top screen) and
 * [SecondaryDrawerActivity] (secondary/bottom screen) so dock changes, wallpaper updates,
 * and app installs synchronize instantaneously across both screens.
 */
class AyaHomeApplication : Application() {

    lateinit var repository: LauncherRepository
        private set

    lateinit var appCatalog: InstalledAppCatalog
        private set

    lateinit var displayTopologyMonitor: DisplayTopologyMonitor
        private set

    lateinit var appLauncherService: AppLauncherService
        private set

    lateinit var widgetManager: LauncherWidgetManager
        private set

    override fun onCreate() {
        super.onCreate()
        repository = LauncherRepository(this)
        appCatalog = InstalledAppCatalog(this)
        displayTopologyMonitor = DisplayTopologyMonitor(this)
        appLauncherService = AppLauncherService(this)
        widgetManager = LauncherWidgetManager(this)
    }
}
