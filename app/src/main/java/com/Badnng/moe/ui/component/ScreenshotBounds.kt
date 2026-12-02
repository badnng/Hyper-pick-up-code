package com.Badnng.moe.ui.component

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import com.Badnng.moe.helper.ScreenshotStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 截图宽高：先同步命中内存缓存，miss 时在后台解码并回填。
 * 不在组合期读磁盘，也不在 miss 时同步解码。
 */
@Composable
fun rememberScreenshotSize(
    location: String,
    available: Boolean = true,
): IntSize? {
    val context = LocalContext.current.applicationContext
    val locations = remember(location, available) {
        if (available && location.isNotBlank()) listOf(location) else emptyList()
    }
    return rememberFirstScreenshotSize(locations, context)
}

@Composable
fun rememberScreenshotAspectRatio(
    location: String,
    available: Boolean = true,
    fallback: Float = 4f / 3f,
): Float {
    val size = rememberScreenshotSize(location, available)
    return size?.let { (width, height) ->
        if (height > 0) width.toFloat() / height else null
    } ?: fallback
}

/**
 * 按给定顺序取第一张可解码截图的宽高；缓存全未命中时后台解码并回填。
 * 组详情堆叠卡只需首图比例，路径列表未变化时不重复解析。
 */
@Composable
fun rememberFirstScreenshotAspectRatio(
    locations: List<String>,
    fallback: Float,
): Float {
    val context = LocalContext.current.applicationContext
    val size = rememberFirstScreenshotSize(locations, context)
    return size?.let { (width, height) ->
        if (height > 0) width.toFloat() / height else null
    } ?: fallback
}

@Composable
private fun rememberFirstScreenshotSize(
    locations: List<String>,
    context: Context,
): IntSize? {
    var size by remember(locations) {
        mutableStateOf(
            locations.firstOrNull()
                ?.let { ScreenshotStorage.peekDecodedBounds(it) }
                ?.let { (width, height) -> IntSize(width, height) },
        )
    }
    var loaded by remember(locations) { mutableStateOf(size != null || locations.isEmpty()) }
    LaunchedEffect(locations, context) {
        if (loaded) return@LaunchedEffect
        size = withContext(Dispatchers.IO) {
            locations.asSequence()
                .mapNotNull { ScreenshotStorage.decodeBounds(context, it) }
                .firstOrNull()
                ?.let { (width, height) -> IntSize(width, height) }
        }
        loaded = true
    }
    return size
}
