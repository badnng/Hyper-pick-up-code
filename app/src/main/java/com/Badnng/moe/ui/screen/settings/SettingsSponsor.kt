package com.Badnng.moe.ui.screen.settings

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Badnng.moe.ui.miuix.MiuixSettingsLazyColumn
import com.Badnng.moe.ui.miuix.rememberMiuixStyle
import com.Badnng.moe.ui.miuix.MiuixReadableCard as MiuixCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SponsorSettingsContent(
    topPadding: Dp = 0.dp,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState()
) {
    val isMiuix = rememberMiuixStyle()
    val alipayState by rememberSponsorImage("Alipay.jpg")
    val wechatState by rememberSponsorImage("Wechat.png")
    val alipayImage = alipayState.image
    val wechatImage = wechatState.image
    val sponsorImagesLoading = alipayState.loading || wechatState.loading
    val navigationBarsBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val introSection: @Composable () -> Unit = {
        if (isMiuix) {
            MiuixCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                MiuixText(
                    text = "感谢您使用我的项目，项目制作花费的时间精力很大，在上学期间做的小项目，软件完全免费，如果倒卖请联系退款并举报！！",
                    modifier = Modifier.padding(16.dp),
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        } else {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "感谢您使用我的项目，项目制作花费的时间精力很大，在上学期间做的小项目，软件完全免费，如果倒卖请联系退款并举报！！",
                    modifier = Modifier.padding(16.dp),
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    val alipaySection: @Composable () -> Unit = {
        if (!isMiuix) Spacer(modifier = Modifier.height(16.dp))
        SponsorImageCard(alipayImage, "支付宝赞助码", isMiuix)
    }
    val wechatSection: @Composable () -> Unit = {
        if (!isMiuix && alipayImage != null && wechatImage != null) {
            Spacer(modifier = Modifier.height(12.dp))
        }
        SponsorImageCard(wechatImage, "微信赞助码", isMiuix)
    }

    val emptySection: @Composable () -> Unit = {
        if (!sponsorImagesLoading && alipayImage == null && wechatImage == null) {
            if (!isMiuix) Spacer(modifier = Modifier.height(12.dp))
            if (isMiuix) {
                MiuixText(
                    text = "未找到赞助图片资源",
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            } else {
                Text(
                    text = "未找到赞助图片资源",
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }

    val sections = listOf(introSection, alipaySection, wechatSection, emptySection)
    if (isMiuix) {
        MiuixSettingsLazyColumn(
            sections = sections,
            contentPadding = PaddingValues(
                top = topPadding,
                bottom = 32.dp + navigationBarsBottom,
            ),
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(topPadding))
            sections.forEach { it() }
            // 手势线沉浸：底部留白由内容承担，外层不再 windowInsetsPadding 挡住导航栏区域。
            Spacer(modifier = Modifier.height(32.dp + navigationBarsBottom))
        }
    }
}

@Composable
private fun SponsorImageCard(image: ImageBitmap?, contentDescription: String, isMiuix: Boolean) {
    image ?: return
    if (isMiuix) {
        MiuixCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            Image(
                bitmap = image,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxWidth().padding(12.dp)
            )
        }
    } else {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Image(
                bitmap = image,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxWidth().padding(12.dp)
            )
        }
    }
}

private data class SponsorImageUiState(
    val image: ImageBitmap? = null,
    val loading: Boolean = true,
)

@Composable
private fun rememberSponsorImage(assetName: String): State<SponsorImageUiState> {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val targetWidthPx = remember(configuration.screenWidthDp, density) {
        with(density) { (configuration.screenWidthDp.dp - 48.dp).roundToPx() }.coerceAtLeast(1)
    }
    return produceState(
        initialValue = SponsorImageUiState(),
        context,
        assetName,
        targetWidthPx,
    ) {
        value = withContext(Dispatchers.IO) {
            SponsorImageUiState(
                image = decodeSponsorAsset(context, assetName, targetWidthPx),
                loading = false,
            )
        }
    }
}

/** 仅在 IO 线程调用；按显示宽度做 2 的幂次降采样，避免主线程解码整张大图。 */
private fun decodeSponsorAsset(context: Context, assetName: String, targetWidthPx: Int): ImageBitmap? =
    runCatching {
        val assetPath = "sponsor/$assetName"
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sponsorInSampleSize(bounds.outWidth, targetWidthPx)
        }
        context.assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }?.asImageBitmap()
    }.getOrNull()

internal fun sponsorInSampleSize(sourceWidth: Int, targetWidth: Int): Int {
    if (sourceWidth <= 0 || targetWidth <= 0) return 1
    var sampleSize = 1
    while (sourceWidth / (sampleSize * 2) >= targetWidth) {
        sampleSize *= 2
    }
    return sampleSize
}
