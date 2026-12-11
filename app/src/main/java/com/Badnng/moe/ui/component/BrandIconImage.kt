package com.Badnng.moe.ui.component

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.Badnng.moe.helper.BrandIconResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 品牌自定义图标版本号；保存/删除自定义图标或映射后递增，读取该值的 UI 会重新加载图标。 */
val LocalBrandIconRevision = compositionLocalOf { 0 }

/**
 * 按 (brandName, iconRevision) 在后台解析自定义品牌图标。
 *
 * - 初始值同步 peek 内存缓存，命中时第 0 帧直接显示自定义图标，不闪内置图标。
 * - [groupIconResName] 命中内置 drawable 时返回 null，让组卡继续优先显示该内置图标。
 * - [targetSize] 用于后台按显示尺寸降采样并缓存 ImageBitmap。
 * - 后台加载结果无条件覆盖（包括 null），删除自定义图标后可准确回退内置图标。
 */
@Composable
fun rememberCustomBrandIcon(
    brandName: String?,
    groupIconResName: String? = null,
    targetSize: Dp = 32.dp,
): ImageBitmap? {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val iconRevision = LocalBrandIconRevision.current
    val targetSizePx = with(LocalDensity.current) { targetSize.roundToPx() }.coerceAtLeast(1)
    val hasGroupDrawable = remember(groupIconResName, context) {
        hasGroupDrawableIcon(context, groupIconResName)
    }
    var bitmap by remember(brandName, groupIconResName, targetSizePx) {
        mutableStateOf(if (hasGroupDrawable) null else BrandIconResolver.peekCustomIconBitmap(brandName))
    }
    var loadedRevision by remember(brandName, groupIconResName, targetSizePx) {
        mutableIntStateOf(
            if (hasGroupDrawable ||
                BrandIconResolver.hasCustomIconBitmapForSize(brandName, targetSizePx)
            ) {
                iconRevision
            } else {
                Int.MIN_VALUE
            },
        )
    }
    LaunchedEffect(brandName, groupIconResName, iconRevision, targetSizePx, context) {
        if (hasGroupDrawable) {
            bitmap = null
            loadedRevision = iconRevision
            return@LaunchedEffect
        }
        // 缓存已按足够尺寸命中且版本未变时无需重复解码，避免滚动进屏时多一次 IO 与状态写。
        if (loadedRevision == iconRevision) return@LaunchedEffect
        bitmap = withContext(Dispatchers.IO) {
            loadCustomBrandIcon(appContext, brandName, groupIconResName, targetSizePx)
        }
        loadedRevision = iconRevision
    }
    return bitmap
}

private fun loadCustomBrandIcon(
    context: Context,
    brandName: String?,
    groupIconResName: String?,
    targetSizePx: Int,
): ImageBitmap? {
    if (hasGroupDrawableIcon(context, groupIconResName)) return null
    return BrandIconResolver.resolveCustomIconImageBitmap(context, brandName, targetSizePx)
}

private fun hasGroupDrawableIcon(context: Context, iconResName: String?): Boolean {
    if (iconResName.isNullOrBlank()) return false
    return context.resources.getIdentifier(iconResName, "drawable", context.packageName) != 0
}
