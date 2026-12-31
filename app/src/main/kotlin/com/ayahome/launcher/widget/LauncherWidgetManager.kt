package com.ayahome.launcher.widget

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.ayahome.launcher.data.WidgetGridLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil

/**
 * Metadata item displayed in the controller-navigable in-app Android Widget Picker.
 */
data class AvailableWidgetInfo(
    val providerInfo: AppWidgetProviderInfo,
    val appLabel: String,
    val widgetLabel: String,
    val defaultColSpan: Int,
    val defaultRowSpan: Int
) {
    val providerFlatName: String get() = providerInfo.provider.flattenToString()
}

/**
 * Coordinates [LauncherAppWidgetHost] and [AppWidgetManager] lifecycle, widget discovery,
 * binding, sizing, and view instantiation.
 */
class LauncherWidgetManager(private val appContext: Context) {

    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(appContext)
    val appWidgetHost: LauncherAppWidgetHost = LauncherAppWidgetHost(appContext)

    private var listening = false

    fun startListening() {
        if (listening) return
        runCatching {
            appWidgetHost.startListening()
            listening = true
        }
    }

    fun stopListening() {
        if (!listening) return
        runCatching {
            appWidgetHost.stopListening()
            listening = false
        }
    }

    fun allocateAppWidgetId(): Int = appWidgetHost.allocateAppWidgetId()

    fun deleteAppWidgetId(appWidgetId: Int) {
        runCatching { appWidgetHost.deleteAppWidgetId(appWidgetId) }
    }

    fun bindAppWidgetIdIfAllowed(appWidgetId: Int, info: AppWidgetProviderInfo): Boolean {
        return runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, info.provider)
        }.getOrDefault(false)
    }

    fun createBindIntent(appWidgetId: Int, info: AppWidgetProviderInfo): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
        }
    }

    fun getProviderInfo(appWidgetId: Int): AppWidgetProviderInfo? {
        return runCatching { appWidgetManager.getAppWidgetInfo(appWidgetId) }.getOrNull()
    }

    fun createHostView(
        hostContext: Context,
        appWidgetId: Int,
        info: AppWidgetProviderInfo,
        widthDp: Int,
        heightDp: Int,
        onLongPress: () -> Unit
    ): LauncherAppWidgetHostView {
        val view = appWidgetHost.createView(hostContext, appWidgetId, info) as LauncherAppWidgetHostView
        view.setAppWidget(appWidgetId, info)
        view.onWidgetLongPress = onLongPress
        updateHostViewSize(view, widthDp, heightDp)
        return view
    }

    fun updateHostViewSize(view: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        val safeW = widthDp.coerceAtLeast(64)
        val safeH = heightDp.coerceAtLeast(48)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                view.updateAppWidgetSize(Bundle.EMPTY, listOf(SizeF(safeW.toFloat(), safeH.toFloat())))
            } else {
                @Suppress("DEPRECATION")
                view.updateAppWidgetSize(Bundle.EMPTY, safeW, safeH, safeW, safeH)
            }
        }
    }

    suspend fun loadAvailableWidgets(): List<AvailableWidgetInfo> = withContext(Dispatchers.IO) {
        val pm = appContext.packageManager
        val providers = runCatching { appWidgetManager.installedProviders }.getOrDefault(emptyList())

        providers.mapNotNull { info ->
            runCatching {
                val appInfo = pm.getApplicationInfo(info.provider.packageName, 0)
                val appLabel = pm.getApplicationLabel(appInfo).toString()
                val widgetLabel = info.loadLabel(pm).orEmpty().ifBlank { appLabel }
                val colSpan = ceil((info.minWidth + 30.0) / 70.0).toInt()
                    .coerceIn(1, WidgetGridLogic.DEFAULT_GRID_COLS)
                val rowSpan = ceil((info.minHeight + 30.0) / 70.0).toInt()
                    .coerceIn(1, WidgetGridLogic.DEFAULT_GRID_ROWS)
                AvailableWidgetInfo(
                    providerInfo = info,
                    appLabel = appLabel,
                    widgetLabel = widgetLabel,
                    defaultColSpan = colSpan,
                    defaultRowSpan = rowSpan
                )
            }.getOrNull()
        }.sortedWith(
            compareBy(String.CASE_INSENSITIVE_ORDER) { "${it.appLabel} ${it.widgetLabel}" }
        )
    }

    suspend fun loadWidgetPreview(info: AppWidgetProviderInfo): ImageBitmap? =
        withContext(Dispatchers.IO) {
            val density = appContext.resources.displayMetrics.densityDpi
            val drawable = runCatching {
                info.loadPreviewImage(appContext, density)
                    ?: info.loadIcon(appContext, density)
            }.getOrNull() ?: return@withContext null

            runCatching {
                val targetW = drawable.intrinsicWidth.takeIf { it in 48..480 } ?: 220
                val targetH = drawable.intrinsicHeight.takeIf { it in 48..320 } ?: 140
                drawable.toBitmap(targetW, targetH).asImageBitmap()
            }.getOrNull()
        }
}
