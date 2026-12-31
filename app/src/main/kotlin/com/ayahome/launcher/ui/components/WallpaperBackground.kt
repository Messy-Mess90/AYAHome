package com.ayahome.launcher.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.ayahome.launcher.R
import com.ayahome.launcher.data.WallpaperSource
import com.ayahome.launcher.ui.theme.AyaObsidian
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Full-bleed wallpaper surface rendering either the pre-bundled
 * `res/drawable-nodpi/default_launcher_wallpaper` asset or the user's custom image override,
 * layered with a subtle console vignette so dock labels and widgets always remain crisp.
 */
@Composable
fun WallpaperBackground(
    wallpaperSource: WallpaperSource,
    modifier: Modifier = Modifier,
    scrimIntensity: Float = 1f
) {
    var customBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(wallpaperSource) {
        customBitmap = when (wallpaperSource) {
            WallpaperSource.BundledDefault -> null
            is WallpaperSource.CustomFile -> loadSampledBitmap(wallpaperSource.filePath, maxDim = 2560)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AyaObsidian)
    ) {
        val bitmap = customBitmap
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.default_launcher_wallpaper),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Subtle vertical vignette: preserves wallpaper richness in the center while ensuring
        // crisp contrast behind the top bar and bottom AYAHome app dock.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = (0.48f * scrimIntensity).coerceIn(0f, 0.9f)),
                        0.22f to Color.Black.copy(alpha = (0.16f * scrimIntensity).coerceIn(0f, 0.9f)),
                        0.62f to Color.Black.copy(alpha = (0.24f * scrimIntensity).coerceIn(0f, 0.9f)),
                        1.0f to Color.Black.copy(alpha = (0.76f * scrimIntensity).coerceIn(0f, 0.95f))
                    )
                )
        )
    }
}

internal suspend fun loadSampledBitmap(filePath: String, maxDim: Int): ImageBitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(filePath, bounds)
            val srcMax = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (srcMax / (sampleSize * 2) >= maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(filePath, decodeOpts)?.asImageBitmap()
        }.getOrNull()
    }
