package com.Badnng.moe.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.Badnng.moe.ocr.EngineRecognitionSummary
import com.Badnng.moe.ocr.OcrCropTrace
import com.Badnng.moe.ui.LocalAppUi
import com.Badnng.moe.ui.miuix.MiuixBlurredBar
import com.Badnng.moe.ui.miuix.MiuixTopBar
import com.Badnng.moe.ui.miuix.miuixReadableCardShadow
import com.Badnng.moe.ui.miuix.miuixScrollModifiers
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 「识别流程排查」的 Miuix 实现。
 *
 * 骨架与二级页一致：Scaffold + 顶栏 + LazyColumn（[miuixScrollModifiers]，contentPadding 只设 top），
 * 卡片按「水平 12dp + 底部 12dp」排布、不用 Arrangement.spacedBy；颜色只取 [MiuixTheme.colorScheme]，
 * 文字样式取 [MiuixTheme.textStyles]。绘制层与 MD3E 版共用 [OcrTraceArtwork]。
 */
@Composable
fun MiuixOcrTracePage(
    state: OcrTraceUiState,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BackHandler(onBack = onDismiss)
        val scrollBehavior = MiuixScrollBehavior()
        val image = rememberTraceScreenshot(state)
        val summary = state.summary
        Scaffold(
            topBar = {
                // 弹层里没有页面级 backdrop，按规范走无模糊的实色顶栏，不自行叠加 blur。
                MiuixBlurredBar(
                    backdrop = null,
                    blurEnabled = false,
                    collapseProgress = { scrollBehavior.state.collapsedFraction },
                ) {
                    MiuixTopBar(
                        title = "识别流程排查",
                        scrollBehavior = scrollBehavior,
                        navigationIcon = {
                            LocalAppUi.current.topBarBackButton(onDismiss, false)
                        },
                    )
                }
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .miuixScrollModifiers(scrollBehavior),
                // 规范：contentPadding 只给 top；底部由末尾 Spacer + navigationBarsPadding 撑开。
                contentPadding = PaddingValues(top = innerPadding.calculateTopPadding() + 12.dp),
            ) {
                item { SmallTitle(text = "原图 → 二次截图 → 识别结果") }
                item { MiuixTraceOverview(state, summary) }
                if (image == null) {
                    item {
                        MiuixTraceHint(
                            if (state.screenshotAvailable) {
                                "原图解码失败，仅能查看裁剪与识别数据"
                            } else {
                                "原图已不存在，仅能查看裁剪与识别数据"
                            },
                        )
                    }
                } else {
                    item { MiuixTraceRootNode(image, summary) }
                }
                if (summary.crops.isEmpty()) {
                    item {
                        MiuixTraceHint(
                            "这次识别没有记录裁剪明细。请在「设置 → 调试 → 显示 OCR 调试信息」打开后重新识别一次；" +
                                "开关只对打开之后的识别生效。",
                        )
                    }
                }
                itemsIndexed(summary.crops) { index, crop ->
                    MiuixTraceBranchCard(index = index, crop = crop, image = image, summary = summary)
                }
                item {
                    Spacer(
                        Modifier
                            .height(24.dp)
                            .navigationBarsPadding(),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiuixTraceCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp)
            .fillMaxWidth()
            .miuixReadableCardShadow(),
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun MiuixTraceOverview(state: OcrTraceUiState, summary: EngineRecognitionSummary) {
    val extracted = summary.crops.count { it.code != null }
    MiuixTraceCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MiuixText(
                text = "页面类型 ${summary.pageType.ifBlank { "未判定" }} · 品牌 ${summary.brand ?: "未识别"}",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurface,
            )
            MiuixTraceCaption(
                "定位词命中 ${summary.keywordHitCount} 处 · 裁剪区 ${summary.cropCount} 个 · " +
                    "出码 ${summary.codeCount} 个 · 建单 ${summary.codes.size} 个",
            )
            MiuixTraceCaption("引擎耗时 ${summary.totalMs} ms")
            if (summary.crops.isNotEmpty() && extracted != summary.cropCount) {
                MiuixText(
                    text = "注意：${summary.cropCount - extracted} 个裁剪区没有提取到码，展开对应分支查看原因",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            if (summary.blockedRegionCount > 0) {
                MiuixTraceCaption(
                    "已按自定义屏蔽词跳过 ${summary.blockedRegionCount} 个区域（未框选、未二次识别）",
                )
            }
            if (!state.screenshotAvailable) {
                MiuixText(
                    text = "原图文件缺失，无法还原框选位置",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun MiuixTraceRootNode(image: ImageBitmap, summary: EngineRecognitionSummary) {
    val selectedColor = MiuixTheme.colorScheme.primary
    val candidateColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    MiuixTraceCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MiuixText(
                text = "原图 · 全部裁剪区",
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
            )
            TraceRootArtwork(
                image = image,
                summary = summary,
                selectedColor = selectedColor,
                candidateColor = candidateColor,
                outlineColor = MiuixTheme.colorScheme.outline,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuixLegendDot(selectedColor, "已建单")
                MiuixLegendDot(candidateColor, "未选中/未出码")
            }
            MiuixTraceCaption("粗框是二次识别的裁剪范围，编号与下方分支一一对应")
        }
    }
}

@Composable
private fun MiuixTraceBranchCard(
    index: Int,
    crop: OcrCropTrace,
    image: ImageBitmap?,
    summary: EngineRecognitionSummary,
) {
    val accent = if (crop.selected) {
        MiuixTheme.colorScheme.primary
    } else {
        MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    MiuixTraceCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiuixText(
                    text = "${index + 1}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
                Spacer(Modifier.width(8.dp))
                MiuixText(
                    text = crop.anchor ?: "无定位词锚点",
                    modifier = Modifier.weight(1f),
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                MiuixText(
                    text = when {
                        crop.code == null -> "未出码"
                        crop.selected -> "已建单"
                        else -> "未选中"
                    },
                    style = MiuixTheme.textStyles.body2,
                    color = if (crop.code == null) MiuixTheme.colorScheme.error else accent,
                )
            }
            MiuixTraceCaption(
                "裁剪框 [${crop.left}, ${crop.top}, ${crop.right}, ${crop.bottom}] · " +
                    "Pass2 耗时 ${crop.pass2Ms} ms · 得分 ${crop.score}",
            )

            MiuixStageLabel("① 原图 · 本次框选位置")
            if (image != null) {
                TraceFocusArtwork(
                    image = image,
                    crop = crop,
                    summary = summary,
                    accent = accent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                )
            } else {
                MiuixImagePlaceholder()
            }

            TraceArrowArtwork(MiuixTheme.colorScheme.outline)

            MiuixStageLabel("② 二次截图 · Pass2 实际输入")
            if (image != null) {
                TraceCropArtwork(image = image, crop = crop, summary = summary)
            } else {
                MiuixImagePlaceholder()
            }

            TraceArrowArtwork(MiuixTheme.colorScheme.outline)

            MiuixStageLabel("③ 识别信息 · 裁剪区里读到的内容")
            MiuixTraceResult(crop)
        }
    }
}

@Composable
private fun MiuixTraceResult(crop: OcrCropTrace) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val code = crop.code
        if (code == null) {
            MiuixText(
                text = "裁剪区里没有提取到码：可能是没有三段式码值，或所有候选都低于 0.90 置信度闸门",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.error,
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiuixText(
                    text = code,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.width(10.dp))
                MiuixText(
                    text = "置信度 ${tracePercent(crop.codeConfidence ?: 0f)}",
                    style = MiuixTheme.textStyles.body2,
                    color = miuixTraceConfidenceColor(crop.codeConfidence ?: 0f),
                )
            }
        }
        if (crop.lines.isEmpty()) {
            MiuixTraceCaption("该裁剪区没有通过闸门的识别行（低于 0.90 的行在上游就被丢弃了）")
        } else {
            MiuixTraceCaption("识别行（${crop.lines.size} 行，仅含 ≥0.90）")
            crop.lines.forEach { line ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MiuixText(
                        text = "· ${line.text}",
                        modifier = Modifier.weight(1f),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    MiuixText(
                        text = tracePercent(line.confidence),
                        style = MiuixTheme.textStyles.body2,
                        color = miuixTraceConfidenceColor(line.confidence),
                    )
                }
            }
        }
    }
}

@Composable
private fun MiuixStageLabel(text: String) {
    MiuixText(
        text = text,
        fontSize = 13.sp,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

@Composable
private fun MiuixLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .squircleBackground(color, 5.dp),
        )
        Spacer(Modifier.width(5.dp))
        MiuixTraceCaption(label)
    }
}

@Composable
private fun MiuixImagePlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(90.dp),
        contentAlignment = Alignment.Center,
    ) {
        MiuixTraceCaption("原图不可用")
    }
}

@Composable
private fun MiuixTraceHint(text: String) {
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp)
            .fillMaxWidth(),
    ) {
        MiuixText(
            text = text,
            modifier = Modifier.padding(16.dp),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun MiuixTraceCaption(text: String) {
    MiuixText(
        text = text,
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

@Composable
private fun miuixTraceConfidenceColor(confidence: Float): Color = when {
    confidence >= 0.93f -> MiuixTheme.colorScheme.primary
    confidence >= 0.90f -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    else -> MiuixTheme.colorScheme.error
}
