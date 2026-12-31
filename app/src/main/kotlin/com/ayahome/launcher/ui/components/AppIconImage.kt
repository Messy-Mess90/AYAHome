package com.ayahome.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayahome.launcher.data.AppInfo
import com.ayahome.launcher.system.InstalledAppCatalog
import com.ayahome.launcher.ui.theme.AyaAccentCyan
import com.ayahome.launcher.ui.theme.AyaSurfaceElevated

/**
 * Asynchronously loads and displays an app's high-resolution icon with zero main-thread stalls.
 */
@Composable
fun AppIconImage(
    app: AppInfo,
    appCatalog: InstalledAppCatalog,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    iconSizePx: Int = 192
) {
    var icon by remember(app.flatName) {
        mutableStateOf<ImageBitmap?>(appCatalog.getCachedIcon(app.flatName))
    }

    LaunchedEffect(app.flatName) {
        if (icon == null) {
            icon = appCatalog.loadIcon(app, iconSizePx = iconSizePx)
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    val loaded = icon
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = app.label,
            contentScale = ContentScale.Fit,
            modifier = modifier.clip(shape)
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .clip(shape)
                .background(AyaSurfaceElevated)
        ) {
            Text(
                text = app.label.take(1).uppercase(),
                style = MaterialTheme.typography.titleLarge,
                color = AyaAccentCyan
            )
        }
    }
}
