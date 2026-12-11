package com.Badnng.moe.helper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.Badnng.moe.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

object BrandIconResolver {

    private val BUILTIN_MAPPINGS = mapOf(
        "麦当劳" to R.drawable.ic_mcdonalds,
        "肯德基" to R.drawable.ic_kfc, "KFC" to R.drawable.ic_kfc,
        "瑞幸" to R.drawable.ic_luckin, "喜茶" to R.drawable.ic_heytea,
        "星巴克" to R.drawable.ic_starbucks, "霸王茶姬" to R.drawable.ic_chagee,
        "古茗" to R.drawable.ic_goodme, "蜜雪冰城" to R.drawable.ic_mixue,
        "库迪" to R.drawable.ic_cotti, "茶百道" to R.drawable.ic_chabaidao,
        "奈雪" to R.drawable.ic_naixue, "奈雪的茶" to R.drawable.ic_naixue,
        "汉堡王" to R.drawable.ic_burger_king, "塔斯汀" to R.drawable.ic_tastien,
        "顺丰" to R.drawable.ic_sf_express, "菜鸟" to R.drawable.ic_cainiao,
        "丰巢" to R.drawable.ic_hive_box, "中国邮政" to R.drawable.ic_china_post,
        "沪上阿姨" to R.drawable.ic_hushang_ayi, "CoCo" to R.drawable.ic_coco,
        "华莱士" to R.drawable.ic_wallace, "老乡鸡" to R.drawable.ic_lao_xiang_ji,
        "一点点" to R.drawable.ic_yidiandian,
        "申通" to R.drawable.ic_sto, "中通" to R.drawable.ic_zto,
        "圆通" to R.drawable.ic_yto, "韵达" to R.drawable.ic_yunda
    )

    private val bitmapCache = android.util.LruCache<String, Bitmap>(50)
    private val imageBitmapCache = android.util.LruCache<String, CachedIconImage>(64)

    private data class CachedIconImage(
        val image: ImageBitmap,
        val targetSizePx: Int,
    )

    /** 图标缓存与 revision 的原子锁：避免失效后旧解码结果重新写回缓存。 */
    private val cacheLock = Any()
    private val iconRevisionState = MutableStateFlow(0)

    /** 自定义图标版本号：保存/删除图标或映射后单调递增，UI 据此重新加载。 */
    val iconRevision: StateFlow<Int> = iconRevisionState.asStateFlow()

    private const val MIN_ICON_SIZE = 224
    private const val MAX_PREWARM_ICONS = 16
    private const val DEFAULT_ICON_TARGET_DP = 32f
    private val prewarmScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun clearMemoryCache(): Int = synchronized(cacheLock) {
        val clearedCount = bitmapCache.size() + imageBitmapCache.size()
        bitmapCache.evictAll()
        imageBitmapCache.evictAll()
        clearedCount
    }

    data class IconMapping(val iconPath: String, val keywords: String)

    private fun cacheKey(brandName: String) = "custom_${brandName}"

    private fun invalidateIconCache() {
        synchronized(cacheLock) {
            bitmapCache.evictAll()
            imageBitmapCache.evictAll()
            iconRevisionState.value += 1
        }
    }

    /** 同步读取内存缓存，作为 Compose 首帧初始值；未命中返回 null，不在主线程读磁盘。 */
    fun peekCustomIconBitmap(brandName: String?): ImageBitmap? {
        if (brandName.isNullOrBlank()) return null
        imageBitmapCache.get(cacheKey(brandName))?.let { return it.image }
        return bitmapCache.get(cacheKey(brandName))?.asImageBitmap()
    }

    /** 当前 ImageBitmap 缓存是否已按不小于目标尺寸解码，供 UI 判断是否还要后台重载。 */
    fun hasCustomIconBitmapForSize(brandName: String?, targetSizePx: Int): Boolean {
        if (brandName.isNullOrBlank()) return false
        val cached = imageBitmapCache.get(cacheKey(brandName)) ?: return false
        return cached.targetSizePx >= targetSizePx.coerceAtLeast(1)
    }

    /**
     * 按目标尺寸后台解码自定义图标并缓存 ImageBitmap。
     * 缓存里已有不小于目标尺寸的图时直接复用；小于目标尺寸时重新按更大目标解码。
     */
    fun resolveCustomIconImageBitmap(
        context: Context,
        brandName: String?,
        targetSizePx: Int,
    ): ImageBitmap? {
        if (brandName.isNullOrBlank()) return null
        val target = targetSizePx.coerceAtLeast(1)
        val key = cacheKey(brandName)
        imageBitmapCache.get(key)?.let { cached ->
            if (cached.targetSizePx >= target) return cached.image
        }
        val revisionAtStart = iconRevisionState.value
        val mappings = getCustomMappings(context)
        for (mapping in mappings) {
            if (!matchesMapping(brandName, mapping)) continue
            val file = File(mapping.iconPath)
            if (!file.exists()) continue
            val bitmap = decodeSampledIcon(file, target) ?: return null
            val image = bitmap.asImageBitmap()
            synchronized(cacheLock) {
                if (iconRevisionState.value == revisionAtStart) {
                    imageBitmapCache.put(key, CachedIconImage(image, target))
                }
            }
            return image
        }
        return null
    }

    /**
     * 后台静默预热当前页面会用到的品牌图标。
     * 只处理去重后的前 [MAX_PREWARM_ICONS] 个品牌，且只解码命中自定义映射的品牌，避免无节制解码。
     * [targetSizePx] <= 0 时按默认 32dp 计算，兼容列表页既有调用。
     */
    fun prewarmCustomIconBitmaps(
        context: Context,
        brandNames: Collection<String?>,
        targetSizePx: Int = 0,
    ) {
        val targets = brandNames.asSequence()
            .filterNotNull()
            .filter { it.isNotBlank() }
            .distinct()
            .take(MAX_PREWARM_ICONS)
            .toList()
        if (targets.isEmpty()) return
        val appContext = context.applicationContext
        val target = targetSizePx.takeIf { it > 0 }
            ?: (DEFAULT_ICON_TARGET_DP * appContext.resources.displayMetrics.density)
                .roundToInt()
                .coerceAtLeast(1)
        val revisionAtStart = iconRevisionState.value
        prewarmScope.launch {
            val mappings = getCustomMappings(appContext)
            if (mappings.isEmpty()) return@launch
            for (brand in targets) {
                if (iconRevisionState.value != revisionAtStart) return@launch
                if (hasCustomIconBitmapForSize(brand, target)) continue
                if (mappings.none { matchesMapping(brand, it) }) continue
                resolveCustomIconImageBitmap(appContext, brand, target)
            }
        }
    }

    private fun decodeSampledIcon(file: File, targetSizePx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val smallerEdge = minOf(bounds.outWidth, bounds.outHeight)
        var sampleSize = 1
        while (smallerEdge / (sampleSize * 2) >= targetSizePx) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeFile(file.absolutePath, options)
    }

    private fun matchesMapping(brandName: String, mapping: IconMapping): Boolean {
        if (mapping.iconPath.isEmpty()) return false
        val keywordList = mapping.keywords.split(",").map { it.trim() }.filter { it.isNotBlank() }
        return keywordList.any { brandName.contains(it, ignoreCase = true) }
    }

    // 小组件每次刷新可跳过内存缓存，确保自定义映射修改或恢复后读取最新文件。
    fun resolveCustomIconBitmap(context: Context, brandName: String?, useCache: Boolean = true): Bitmap? {
        if (brandName.isNullOrBlank()) return null
        val key = cacheKey(brandName)
        if (useCache) bitmapCache.get(key)?.let { return it }
        val revisionAtStart = iconRevisionState.value
        val mappings = getCustomMappings(context)
        for (mapping in mappings) {
            if (!matchesMapping(brandName, mapping)) continue
            val file = File(mapping.iconPath)
            if (file.exists()) {
                val bmp = BitmapFactory.decodeFile(file.absolutePath)
                if (useCache && bmp != null) {
                    synchronized(cacheLock) {
                        if (iconRevisionState.value == revisionAtStart) bitmapCache.put(key, bmp)
                    }
                }
                return bmp
            }
        }
        return null
    }

    fun resolveBuiltinFallbackResId(context: Context, brandName: String?, orderType: String?): Int {
        if (!brandName.isNullOrBlank()) {
            // 精确匹配
            BUILTIN_MAPPINGS[brandName]?.let { return it }
            // 模糊匹配（品牌名包含关键词）
            for ((key, resId) in BUILTIN_MAPPINGS) {
                if (brandName.contains(key, ignoreCase = true)) return resId
            }
        }
        return when (orderType) {
            "饮品" -> R.drawable.ic_drink
            "快递" -> R.drawable.ic_package
            else -> R.drawable.ic_restaurant
        }
    }

    fun saveCustomIcon(context: Context, uri: Uri): String? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val original = BitmapFactory.decodeStream(inputStream)
            inputStream.close()

            val width = original.width
            val height = original.height
            val scale = maxOf(
                MIN_ICON_SIZE.toFloat() / width,
                MIN_ICON_SIZE.toFloat() / height,
                1f
            )
            val scaled = if (scale > 1f) {
                Bitmap.createScaledBitmap(
                    original,
                    (width * scale).toInt(),
                    (height * scale).toInt(),
                    true
                )
            } else {
                original
            }

            val iconDir = File(context.filesDir, "custom_icons").apply { mkdirs() }
            val filename = "icon_${System.currentTimeMillis()}.png"
            val file = File(iconDir, filename)

            FileOutputStream(file).use { fos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }

            if (scaled !== original) scaled.recycle()
            original.recycle()

            invalidateIconCache()
            file.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    fun deleteCustomIcon(iconPath: String) {
        val file = File(iconPath)
        if (file.exists()) file.delete()
        invalidateIconCache()
    }

    fun getCustomMappings(context: Context): List<IconMapping> {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val jsonStr = prefs.getString("custom_brand_icons", "[]") ?: "[]"
        return try {
            val jsonArray = JSONArray(jsonStr)
            (0 until jsonArray.length()).map { i ->
                val obj = jsonArray.getJSONObject(i)
                IconMapping(
                    iconPath = obj.optString("iconPath", ""),
                    keywords = obj.optString("keywords", "")
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveCustomMappings(context: Context, mappings: List<IconMapping>) {
        val jsonArray = JSONArray()
        for (mapping in mappings) {
            val obj = JSONObject().apply {
                put("iconPath", mapping.iconPath)
                put("keywords", mapping.keywords)
            }
            jsonArray.put(obj)
        }
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .edit().putString("custom_brand_icons", jsonArray.toString()).apply()
        invalidateIconCache()
    }
}
