package com.ayahome.launcher

import android.app.Presentation
import android.content.Context
import android.os.Bundle
import android.view.Display
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.ayahome.launcher.data.WallpaperSource
import com.ayahome.launcher.ui.components.AppDrawerGridScreen
import com.ayahome.launcher.ui.components.WallpaperBackground
import com.ayahome.launcher.ui.theme.AyaHomeTheme
import kotlinx.coroutines.launch

/**
 * Fallback Android [Presentation] hosting the bottom-screen App Drawer for external displays
 * that reject launching a dedicated [SecondaryDrawerActivity] via [ActivityOptions.setLaunchDisplayId].
 */
class SecondaryDrawerPresentation(
    outerContext: Context,
    private val targetDisplay: Display,
    private val app: AyaHomeApplication
) : Presentation(outerContext, targetDisplay), LifecycleOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(savedInstanceState)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(this@SecondaryDrawerPresentation)
            setViewTreeSavedStateRegistryOwner(this@SecondaryDrawerPresentation)
            setContent {
                val allApps by app.appCatalog.installedApps.collectAsStateWithLifecycle()
                val dockEntries by app.repository.dockEntries.collectAsStateWithLifecycle(initialValue = emptyList())
                val wallpaperSource by app.repository.wallpaperSource.collectAsStateWithLifecycle(
                    initialValue = WallpaperSource.BundledDefault
                )
                val scope = rememberCoroutineScope()
                val dockFlatNames = remember(dockEntries) {
                    dockEntries.map { it.componentFlatName }.toSet()
                }

                AyaHomeTheme {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AppDrawerGridScreen(
                            allApps = allApps,
                            dockFlatNames = dockFlatNames,
                            appCatalog = app.appCatalog,
                            wallpaperSource = wallpaperSource,
                            title = "App Drawer",
                            subtitle = "Tap / A to launch on Bottom Screen  •  Hold to Add to Dock",
                            showCloseButton = false,
                            enableSwipeDownDismiss = false,
                            showAppInfoInMenu = false,
                            onLaunchApp = { selectedApp ->
                                app.appLauncherService.launchAppOnDisplay(
                                    context = context,
                                    app = selectedApp,
                                    targetDisplayId = targetDisplay.displayId
                                )
                            },
                            onAddToDock = { selectedApp ->
                                scope.launch {
                                    app.repository.addAppToDock(selectedApp.flatName)
                                }
                            }
                        )
                    }
                }
            }
        }

        window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }
        setContentView(composeView)
    }

    override fun onStart() {
        super.onStart()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onStop() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onStop()
    }

    override fun dismiss() {
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.CREATED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        super.dismiss()
    }
}
