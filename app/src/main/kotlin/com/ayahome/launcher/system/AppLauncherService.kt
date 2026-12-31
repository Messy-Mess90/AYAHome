package com.ayahome.launcher.system

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.provider.Settings
import android.view.Display
import com.ayahome.launcher.data.AppInfo

/**
 * Handles display-targeted application launching across single-screen and dual-screen handhelds
 * using [ActivityOptions.setLaunchDisplayId].
 */
class AppLauncherService(private val appContext: Context) {

    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)

    /**
     * Launches [app] specifically on [targetDisplayId] (e.g., top primary display from the dock,
     * or bottom secondary display from the dual-screen app drawer).
     */
    fun launchAppOnDisplay(
        context: Context,
        app: AppInfo,
        targetDisplayId: Int = Display.DEFAULT_DISPLAY
    ): Boolean {
        val options = ActivityOptions.makeBasic().apply {
            launchDisplayId = targetDisplayId
        }

        // Primary path: official LauncherApps API honors launchDisplayId reliably on Android 10-15
        val launchedViaLauncherApps = runCatching {
            launcherApps?.startMainActivity(
                app.componentName,
                app.userHandle,
                null,
                options.toBundle()
            )
            launcherApps != null
        }.getOrDefault(false)

        if (launchedViaLauncherApps) return true

        // Fallback path: direct MAIN/LAUNCHER intent with explicit launchDisplayId
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = app.componentName
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }

        return runCatching {
            context.startActivity(intent, options.toBundle())
            true
        }.getOrElse {
            // Last resort if the target display rejects ActivityOptions
            runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }

    fun openAppInfo(context: Context, packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openDefaultHomeSettings(context: Context) {
        val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
