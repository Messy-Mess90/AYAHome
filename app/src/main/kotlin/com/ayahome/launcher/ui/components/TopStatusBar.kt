package com.ayahome.launcher.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ayahome.launcher.input.holdableConfirmKey
import com.ayahome.launcher.ui.theme.AyaAccentCyan
import com.ayahome.launcher.ui.theme.AyaBorderSubtle
import com.ayahome.launcher.ui.theme.AyaSuccessGreen
import com.ayahome.launcher.ui.theme.AyaSurfaceGlass
import com.ayahome.launcher.ui.theme.AyaSurfaceGlassFocused
import com.ayahome.launcher.ui.theme.AyaTextPrimary

/**
 * Minimal, console-styled top utility bar displaying optional dual-screen indicator, battery,
 * and subtle corner action buttons for Widgets, App Drawer (single-screen mode), and Settings.
 */
@Composable
fun TopStatusBar(
    isDualScreen: Boolean,
    onAddWidget: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var batteryPct by remember { mutableIntStateOf(-1) }
    var isCharging by remember { mutableStateOf(false) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent == null) return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                if (level >= 0 && scale > 0) {
                    batteryPct = (level * 100) / scale
                }
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
            }
        }
        val sticky = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        receiver.onReceive(context, sticky)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (isDualScreen) Arrangement.SpaceBetween else Arrangement.End
    ) {
        if (isDualScreen) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(AyaAccentCyan.copy(alpha = 0.16f))
                    .border(1.dp, AyaAccentCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Splitscreen,
                    contentDescription = null,
                    tint = AyaAccentCyan,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "DUAL SCREEN",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = AyaAccentCyan
                )
            }
        }

        // Right: Battery + subtle corner actions (Widgets, Drawer, Settings)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (batteryPct >= 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(AyaSurfaceGlass.copy(alpha = 0.72f))
                        .border(1.dp, AyaBorderSubtle, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = if (isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        contentDescription = "Battery",
                        tint = if (isCharging) AyaSuccessGreen else AyaTextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$batteryPct%",
                        style = MaterialTheme.typography.labelMedium,
                        color = AyaTextPrimary
                    )
                }
            }

            TopBarPillButton(
                icon = Icons.Rounded.Widgets,
                label = "Widget",
                contentDescription = "Add Android Widget",
                onClick = onAddWidget
            )

            if (!isDualScreen) {
                TopBarPillButton(
                    icon = Icons.Rounded.Apps,
                    label = "Apps",
                    contentDescription = "Open App Drawer",
                    onClick = onOpenDrawer
                )
            }

            TopBarPillButton(
                icon = Icons.Rounded.Settings,
                label = null,
                contentDescription = "Launcher Settings",
                onClick = onOpenSettings
            )
        }
    }
}

@Composable
private fun TopBarPillButton(
    icon: ImageVector,
    label: String?,
    contentDescription: String,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.07f else 1.0f,
        label = "TopPillScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isFocused) AyaSurfaceGlassFocused else AyaSurfaceGlass.copy(alpha = 0.76f),
        label = "TopPillBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) AyaAccentCyan else AyaBorderSubtle,
        label = "TopPillBorder"
    )

    val shape = RoundedCornerShape(16.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .scale(scale)
            .clip(shape)
            .background(bgColor)
            .border(if (isFocused) 2.dp else 1.dp, borderColor, shape)
            .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
            .holdableConfirmKey(onShortPress = onClick)
            .clickable(onClick = onClick)
            .padding(horizontal = if (label != null) 12.dp else 10.dp, vertical = 7.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (isFocused) AyaAccentCyan else AyaTextPrimary,
                modifier = Modifier.size(17.dp)
            )
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isFocused) Color.White else AyaTextPrimary
                )
            }
        }
    }
}
