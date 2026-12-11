package com.Badnng.moe.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.helper.BrandIconResolver
import java.io.File

/** 小组件图标最大只有 16dp，64px 已覆盖 4x 密度。 */
private const val WIDGET_BRAND_ICON_MAX_EDGE = 64
private const val WIDGET_BRAND_ICON_CACHE_ENTRIES = 24

/**
 * 小组件专用缩略图 LRU：只保存这里自己解码的 64px 位图，与 BrandIconResolver 的界面
 * 共享缓存完全隔离。逐出只丢引用、绝不 recycle，因为 RemoteViews 可能仍在跨进程序列化
 * 或绘制同一张位图。
 */
internal class WidgetThumbnailCache<V>(private val maxEntries: Int) {
    init {
        require(maxEntries > 0) { "缓存容量必须大于 0" }
    }

    private val entries = LinkedHashMap<String, V>(maxEntries, 0.75f, true)

    @Synchronized
    operator fun get(key: String): V? = entries[key]

    /** 返回并保留并发写入的胜者；调用方只能回收自己刚创建、尚未外传的副本。 */
    @Synchronized
    fun putIfAbsent(key: String, value: V): V? {
        entries[key]?.let { return it }
        entries[key] = value
        while (entries.size > maxEntries) entries.remove(entries.keys.first())
        return null
    }
}

private val widgetThumbnailCache = WidgetThumbnailCache<Bitmap>(WIDGET_BRAND_ICON_CACHE_ENTRIES)

/** 文件身份参与 key：映射改指向新文件、图标被替换或采样率变化时都不会复用旧缩略图。 */
internal fun widgetBrandIconCacheKey(
    path: String,
    lastModified: Long,
    length: Long,
    inSampleSize: Int,
): String = "$path|$lastModified|$length|$inSampleSize"

/** inSampleSize 只能取 2 的幂；先按最长边采样到不低于目标值，再由 createScaledBitmap 精确收边。 */
internal fun widgetBrandIconSampleSize(
    width: Int,
    height: Int,
    maxEdge: Int = WIDGET_BRAND_ICON_MAX_EDGE,
): Int {
    if (width <= 0 || height <= 0 || maxEdge <= 0) return 1
    var edge = maxOf(width, height)
    var sampleSize = 1
    while (edge / 2 >= maxEdge) {
        edge /= 2
        sampleSize *= 2
    }
    return sampleSize
}

/** 在 IO 线程读取，每个品牌只保留一份缩略图，避免原尺寸图片撑大 RemoteViews。 */
internal fun loadWidgetBrandIcons(context: Context, orders: List<OrderEntity>): Map<String, Bitmap> {
    val brands = orders.mapNotNull { it.brandName?.takeIf(String::isNotBlank) }.distinct()
    if (brands.isEmpty()) return emptyMap()
    val mappings = BrandIconResolver.getCustomMappings(context)
    if (mappings.isEmpty()) return emptyMap()
    return buildMap {
        brands.forEach { brand ->
            loadWidgetBrandIcon(brand, mappings)?.let { put(brand, it) }
        }
    }
}

private fun loadWidgetBrandIcon(
    brand: String,
    mappings: List<BrandIconResolver.IconMapping>,
): Bitmap? {
    return try {
        val file = resolveWidgetBrandIconFile(brand, mappings) ?: return null
        val path = file.absolutePath
        val lastModified = file.lastModified()
        val length = file.length()
        // 只读文件头拿到原始尺寸，避免每次刷新都完整解码原图。
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sampleSize = widgetBrandIconSampleSize(bounds.outWidth, bounds.outHeight)
        val key = widgetBrandIconCacheKey(path, lastModified, length, sampleSize)
        widgetThumbnailCache[key]?.let { return it }
        val decoded = decodeWidgetBrandIcon(path, sampleSize) ?: return null
        val existing = widgetThumbnailCache.putIfAbsent(key, decoded)
        if (existing != null) {
            // 并发刷新已放入同版本缩略图；这份副本尚未交给 RemoteViews，可以安全回收。
            decoded.recycle()
            existing
        } else {
            decoded
        }
    } catch (_: Exception) {
        // 图标文件丢失或损坏时仍显示订单，由渲染层使用内置图标。
        null
    }
}

/** 与 BrandIconResolver 的映射顺序一致：取第一个关键词命中且文件存在的映射。 */
private fun resolveWidgetBrandIconFile(
    brand: String,
    mappings: List<BrandIconResolver.IconMapping>,
): File? {
    for (mapping in mappings) {
        if (mapping.iconPath.isEmpty()) continue
        val matched = mapping.keywords.split(",")
            .map(String::trim)
            .any { it.isNotEmpty() && brand.contains(it, ignoreCase = true) }
        if (!matched) continue
        val file = File(mapping.iconPath)
        if (file.exists()) return file
    }
    return null
}

/** 采样后的临时位图可以回收；最终缩略图会进入缓存并交给 RemoteViews，绝不能回收。 */
private fun decodeWidgetBrandIcon(path: String, sampleSize: Int): Bitmap? {
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val decoded = BitmapFactory.decodeFile(path, options) ?: return null
    val longestEdge = maxOf(decoded.width, decoded.height)
    if (longestEdge <= WIDGET_BRAND_ICON_MAX_EDGE) return decoded
    val targetWidth = (decoded.width * WIDGET_BRAND_ICON_MAX_EDGE.toLong() / longestEdge)
        .toInt().coerceAtLeast(1)
    val targetHeight = (decoded.height * WIDGET_BRAND_ICON_MAX_EDGE.toLong() / longestEdge)
        .toInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(decoded, targetWidth, targetHeight, true)
    if (scaled !== decoded) decoded.recycle()
    return scaled
}
