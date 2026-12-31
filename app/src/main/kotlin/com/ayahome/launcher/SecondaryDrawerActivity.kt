package com.ayahome.launcher

import android.graphics.Color
import android.os.Bundle
import android.view.Display
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayahome.launcher.data.DisplayTopology
import com.ayahome.launcher.input.AnalogStickNavigator
import com.ayahome.launcher.ui.components.AppDrawerGridScreen
import com.ayahome.launcher.ui.components.WallpaperBackground
import com.ayahome.launcher.ui.theme.AyaAccentCyan
import com.ayahome.launcher.ui.theme.AyaHomeTheme
import com.ayahome.launcher.ui.theme.AyaSurfaceElevated
import com.ayahome.launcher.ui.theme.AyaTextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Secondary Display App Drawer hosted automatically on the bottom screen when running on a
 * dual-screen Android gaming handheld.
 *
 * - Launches apps specifically on the bottom display via [ActivityOptions.setLaunchDisplayId].
 * - Long-pressing (touch or holding controller A) any app opens a menu with **Add to Dock**,
 *   appending it directly to the top screen's AYAHome dock in real time.
 * - Automatically closes itself if the secondary display detaches.
 */
class SecondaryDrawerActivity : ComponentActivity() {

    private lateinit var stickNavigator: AnalogStickNavigator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        stickNavigator = AnalogStickNavigator(
            dispatchKeyEvent = { keyEvent -> super.dispatchKeyEvent(keyEvent) }
        )

        val app = application as AyaHomeApplication
        val fallbackDisplayId = intent.getIntExtra(
            EXTRA_SECONDARY_DISPLAY_ID,
            display?.displayId ?: Display.DEFAULT_DISPLAY
        )

        setContent {
            val allApps by app.appCatalog.installedApps.collectAsStateWithLifecycle()
            val dockEntries by app.repository.dockEntries.collectAsStateWithLifecycle(initialValue = emptyList())
            val wallpaperSource by app.repository.wallpaperSource.collectAsStateWithLifecycle(
                initialValue = com.ayahome.launcher.data.WallpaperSource.BundledDefault
            )
            val topology by app.displayTopologyMonitor.topology.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            var toastMessage by remember { mutableStateOf<String?>(null) }

            // Auto-finish if the handheld disconnects from dual-screen mode
            LaunchedEffect(topology) {
                if (topology is DisplayTopology.SingleScreen) {
                    finish()
                }
            }

            LaunchedEffect(toastMessage) {
                if (toastMessage != null) {
                    delay(2_000L)
                    toastMessage = null
                }
            }

            val bottomDisplayId = (topology as? DisplayTopology.DualScreen)?.secondaryDisplayId
                ?: display?.displayId
                ?: fallbackDisplayId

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
                        subtitle = "Tap / A to open on Bottom Screen  •  Hold to Add to Dock",
                        showCloseButton = false,
                        enableSwipeDownDismiss = false,
                        showAppInfoInMenu = false,
                        onLaunchApp = { selectedApp ->
                            app.appLauncherService.launchAppOnDisplay(
                                context = this@SecondaryDrawerActivity,
                                app = selectedApp,
                                targetDisplayId = bottomDisplayId
                            )
                        },
                        onAddToDock = { selectedApp ->
                            scope.launch {
                                val added = app.repository.addAppToDock(selectedApp.flatName)
                                toastMessage = if (added) {
                                    "Added ${selectedApp.label} to Top Dock"
                                } else {
                                    "${selectedApp.label} is already in Top Dock"
                                }
                            }
                        },
                        modifier = Modifier
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    )

                    AnimatedVisibility(
                        visible = toastMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 18.dp)
                    ) {
                        val msg = toastMessage
                        if (msg != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(AyaSurfaceElevated)
                                    .border(1.dp, AyaAccentCyan.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AyaTextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (stickNavigator.onGenericMotionEvent(ev)) return true
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        // Keep the bottom screen drawer pinned as a home surface instead of closing on Back/B
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_BUTTON_B) {
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        const val EXTRA_SECONDARY_DISPLAY_ID = "extra_secondary_display_id"
    }
}
