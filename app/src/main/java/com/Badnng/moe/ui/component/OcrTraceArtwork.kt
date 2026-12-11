package com.Badnng.moe.ui.component

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Badnng.moe.helper.ScreenshotStorage
import com.Badnng.moe.ocr.EngineRecognitionSummary
import com.Badnng.moe.ocr.OcrCropTrace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 「识别流程排查」的双 UI 共用绘制层。
 *
 * 只负责把原图按像素画出来（整图编号框、单框框选位置、精确二次截图、箭头），
 * 卡片、文字与配色由 MD3E / Miuix 两套页面各自提供，避免任何皮肤耦合。
 */

@Composable
internal fun rememberTraceScreenshot(state: OcrTraceUiState): ImageBitmap? {
    val context = LocalContext.current.applicationContext
    val image by produceState<ImageBitmap?>(null) {
        value = if (state.screenshotAvailable) {
            withContext(Dispatchers.IO) { decodeTraceScreenshot(context, state.screenshotPath) }
        } else {
            null
        }
    }
    return image
}

/** 根节点：整图上画出全部裁剪框，编号与下方分支一一对应。 */
@Composable
internal fun TraceRootArtwork(
    image: ImageBitmap,
    summary: EngineRecognitionSummary,
    selectedColor: Color,
    candidateColor: Color,
    outlineColor: Color,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier = modifier) {
        val dst = drawTraceImageFit(image)
        val scale = dst.width / image.width.coerceAtLeast(1)
        summary.crops.forEachIndexed { index, crop ->
            val rect = crop.traceImageRect(summary, image)
            val left = dst.left + rect.left * scale
            val top = dst.top + rect.top * scale
            val width = rect.width * scale
            val height = rect.height * scale
            val color = if (crop.selected) selectedColor else candidateColor
            drawRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(width.coerceAtLeast(1f), height.coerceAtLeast(1f)),
                style = Stroke(width = 2.dp.toPx()),
            )
            val label = measurer.measure(
                AnnotatedString("${index + 1}"),
                TextStyle(color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold),
            )
            val labelLeft = left.coerceIn(
                0f,
                (size.width - label.size.width - 6.dp.toPx()).coerceAtLeast(0f),
            )
            val labelTop = top.coerceIn(
                0f,
                (size.height - label.size.height - 4.dp.toPx()).coerceAtLeast(0f),
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(labelLeft, labelTop),
                size = Size(label.size.width + 6.dp.toPx(), label.size.height + 2.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx()),
            )
            drawText(
                textLayoutResult = label,
                topLeft = Offset(labelLeft + 3.dp.toPx(), labelTop + 1.dp.toPx()),
            )
        }
        drawRect(
            color = outlineColor,
            topLeft = Offset(dst.left, dst.top),
            size = Size(dst.width, dst.height),
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

/** 分支阶段 ①：原图整体压暗，仅本框区域保持原亮度。 */
@Composable
internal fun TraceFocusArtwork(
    image: ImageBitmap,
    crop: OcrCropTrace,
    summary: EngineRecognitionSummary,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val dst = drawTraceImageFit(image, alpha = 0.28f)
        val scale = dst.width / image.width.coerceAtLeast(1)
        val rect = crop.traceImageRect(summary, image)
        val left = dst.left + rect.left * scale
        val top = dst.top + rect.top * scale
        val right = left + rect.width * scale
        val bottom = top + rect.height * scale
        if (right > left && bottom > top) {
            clipRect(left, top, right, bottom) {
                drawTraceImageFit(image)
            }
            drawRect(
                color = accent,
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

/** 分支阶段 ②：精确的二次截图（Pass2 的真实输入）。 */
@Composable
internal fun TraceCropArtwork(
    image: ImageBitmap,
    crop: OcrCropTrace,
    summary: EngineRecognitionSummary,
    maxHeight: Dp = 260.dp,
) {
    val rect = crop.traceImageRect(summary, image)
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val ratio = if (rect.width > 0) rect.height.toFloat() / rect.width else 0.25f
        val height = (maxWidth * ratio).coerceIn(56.dp, maxHeight)
        Canvas(modifier = Modifier.fillMaxWidth().height(height)) {
            drawImage(
                image = image,
                srcOffset = IntOffset(rect.left, rect.top),
                srcSize = IntSize(rect.width, rect.height),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(
                    size.width.roundToInt().coerceAtLeast(1),
                    size.height.roundToInt().coerceAtLeast(1),
                ),
                filterQuality = FilterQuality.High,
            )
        }
    }
}

/** 阶段之间的向下箭头。 */
@Composable
internal fun TraceArrowArtwork(color: Color) {
    Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
        val centerX = size.width / 2f
        val headHeight = 7.dp.toPx()
        val headWidth = 5.dp.toPx()
        drawLine(
            color = color,
            start = Offset(centerX, 0f),
            end = Offset(centerX, size.height - headHeight),
            strokeWidth = 2.dp.toPx(),
        )
        val head = Path().apply {
            moveTo(centerX, size.height)
            lineTo(centerX - headWidth, size.height - headHeight)
            lineTo(centerX + headWidth, size.height - headHeight)
            close()
        }
        drawPath(head, color)
    }
}

internal fun tracePercent(value: Float): String =
    String.format(Locale.US, "%.2f%%", value.coerceIn(0f, 1f) * 100f)

private fun DrawScope.drawTraceImageFit(image: ImageBitmap, alpha: Float = 1f): Rect {
    val scale = min(size.width / image.width, size.height / image.height)
    val width = image.width * scale
    val height = image.height * scale
    val left = (size.width - width) / 2f
    val top = (size.height - height) / 2f
    drawImage(
        image = image,
        alpha = alpha,
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(
            width.roundToInt().coerceAtLeast(1),
            height.roundToInt().coerceAtLeast(1),
        ),
        filterQuality = FilterQuality.Medium,
    )
    return Rect(left, top, left + width, top + height)
}

/**
 * 裁剪框在「原图位图」上的像素范围：
 * 诊断里存的是 OCR 输入图的坐标，先加回离线裁剪的偏移，再按位图与原图的缩放比例换算。
 */
private fun OcrCropTrace.traceImageRect(
    summary: EngineRecognitionSummary,
    image: ImageBitmap,
): IntRect {
    val scaleX = if (summary.sourceWidth > 0) image.width.toFloat() / summary.sourceWidth else 1f
    val scaleY = if (summary.sourceHeight > 0) image.height.toFloat() / summary.sourceHeight else 1f
    val left = ((this.left + summary.offsetX) * scaleX).roundToInt()
        .coerceIn(0, (image.width - 1).coerceAtLeast(0))
    val top = ((this.top + summary.offsetY) * scaleY).roundToInt()
        .coerceIn(0, (image.height - 1).coerceAtLeast(0))
    val right = ((this.right + summary.offsetX) * scaleX).roundToInt()
        .coerceAtLeast(left + 1)
        .coerceAtMost(image.width)
    val bottom = ((this.bottom + summary.offsetY) * scaleY).roundToInt()
        .coerceAtLeast(top + 1)
        .coerceAtMost(image.height)
    return IntRect(left = left, top = top, right = right, bottom = bottom)
}

private fun decodeTraceScreenshot(context: Context, location: String): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ScreenshotStorage.openInputStream(context, location)?.use {
        BitmapFactory.decodeStream(it, null, bounds)
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = if (bounds.outWidth.toLong() * bounds.outHeight > TRACE_MAX_PIXELS) 2 else 1
    }
    val bitmap = ScreenshotStorage.openInputStream(context, location)?.use {
        BitmapFactory.decodeStream(it, null, options)
    } ?: return null
    bitmap.asImageBitmap()
}.getOrNull()

/** 调试页最多解码到 600 万像素，避免大截图（如长图）把内存顶掉。 */
private const val TRACE_MAX_PIXELS = 6_000_000L
