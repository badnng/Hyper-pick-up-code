package com.Badnng.moe.ui.component

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.Badnng.moe.helper.ImageSourceMetadataResolver
import com.Badnng.moe.helper.ScreenshotStorage
import com.Badnng.moe.ocr.RecognitionResult
import com.Badnng.moe.recognition.RecognitionExecutionMetadata
import com.Badnng.moe.recognition.RecognitionRouter
import com.Badnng.moe.recognition.RecognitionTrigger
import com.Badnng.moe.recognition.RoutedRecognitionResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 导入图片的来源信息（[appName] 已按 `appName ?: packageName` 回落）。
 *
 * 解析本身在 IO 完成，赋值回到 Main，从而保持改前“先更新来源、再清空上一次状态、
 * 最后才进入解码/识别”的可见时序。
 */
internal data class ImportedImageSource(
    val appName: String?,
    val packageName: String?,
)

/**
 * 手动导入图片一次性带回 UI 线程的识别结果快照。
 *
 * 只有 [primary] 非空时，调用方才允许改写类别/品牌/地点；[primary] 为 null 表示本次
 * 没有识别结果，必须保留用户当前选择（与原 `AddOrderBottomSheet` 的
 * `result?.let { ... }` 逐行赋值语义一致，注意原逻辑允许把 brand 置回 null）。
 */
internal data class ImportedImageOutcome(
    val primary: RecognitionResult?,
    val additionalResults: List<RecognitionResult>,
    val successfulCodeCount: Int,
    val metadata: RecognitionExecutionMetadata,
    val screenshotPath: String?,
)

/**
 * 结果选择与去重顺序（首码 + 其余去重码）必须与改前的两条 UI 路径逐字段一致：
 * 先过滤出有码订单并按 code 去重，首码作为主结果，没有码时才退回原始订单第一条。
 */
internal fun buildImportedImageOutcome(
    routedResult: RoutedRecognitionResult,
    screenshotPath: String?,
): ImportedImageOutcome {
    val successfulResults = routedResult.orders
        .filter { it.code != null }
        .distinctBy { it.code }
    return ImportedImageOutcome(
        primary = successfulResults.firstOrNull() ?: routedResult.orders.firstOrNull(),
        additionalResults = successfulResults.drop(1),
        successfulCodeCount = successfulResults.size,
        metadata = routedResult.metadata,
        screenshotPath = screenshotPath,
    )
}

/** 来源元数据解析（ContentResolver 查询 + PackageManager 查询）走 IO，结果回 Main 赋值。 */
internal suspend fun resolveImportedImageSource(
    context: Context,
    uri: Uri,
): ImportedImageSource = withContext(Dispatchers.IO) {
    val imageSource = ImageSourceMetadataResolver.resolve(context, uri)
    ImportedImageSource(
        appName = imageSource.appName ?: imageSource.packageName,
        packageName = imageSource.packageName,
    )
}

/**
 * 手动导入的重后台段：全尺寸解码、识别与截图落盘全部在 [Dispatchers.IO]，
 * 临时全尺寸 Bitmap 在 finally 中必定回收（与识屏 / 分享服务的资源纪律一致）。
 *
 * 调用方必须先回到 Main 更新来源并清空上一次识别状态，再调用本函数。
 */
internal suspend fun recognizeImportedImage(
    context: Context,
    uri: Uri,
    source: ImportedImageSource,
): ImportedImageOutcome = withContext(Dispatchers.IO) {
    val originalBitmap = decodeImportedBitmap(context, uri)
    try {
        val routedResult = RecognitionRouter(context).recognizeImage(
            originalBitmap,
            source.appName,
            source.packageName,
            RecognitionTrigger.IMPORTED_IMAGE,
        )
        val recognized = buildImportedImageOutcome(
            routedResult = routedResult,
            screenshotPath = null,
        )
        // 与改前一致：只有拿到主取餐码才把原图落盘作为订单截图。
        val savedScreenshotPath = if (recognized.primary?.code != null) {
            ScreenshotStorage.saveBitmap(
                context,
                originalBitmap,
                namePrefix = "导入图片",
            )
        } else {
            null
        }
        recognized.copy(screenshotPath = savedScreenshotPath)
    } finally {
        originalBitmap.recycle()
    }
}

private fun decodeImportedBitmap(context: Context, uri: Uri): Bitmap =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        android.graphics.ImageDecoder.decodeBitmap(
            android.graphics.ImageDecoder.createSource(context.contentResolver, uri),
        )
    } else {
        @Suppress("DEPRECATION")
        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
    }
