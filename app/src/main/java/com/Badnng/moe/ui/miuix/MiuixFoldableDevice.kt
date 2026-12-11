package com.Badnng.moe.ui.miuix

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

private const val KNOWN_FOLDABLE_DEVICE_KEY = "known_foldable_device"

/**
 * 判断当前设备是否为折叠屏。合上用外屏时系统不会上报 FoldingFeature，
 * 因此优先使用铰链角度传感器特性，并把运行时检测到的折叠特征持久化作为兜底。
 */
@Composable
fun rememberIsFoldableDevice(foldingDetected: Boolean = false): Boolean {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    }
    val hasHingeSensor = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)
    }
    LaunchedEffect(foldingDetected) {
        if (foldingDetected && !prefs.getBoolean(KNOWN_FOLDABLE_DEVICE_KEY, false)) {
            prefs.edit().putBoolean(KNOWN_FOLDABLE_DEVICE_KEY, true).apply()
        }
    }
    return foldingDetected || hasHingeSensor || prefs.getBoolean(KNOWN_FOLDABLE_DEVICE_KEY, false)
}
