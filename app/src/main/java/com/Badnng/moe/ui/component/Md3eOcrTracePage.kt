package com.Badnng.moe.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.Badnng.moe.ocr.EngineRecognitionSummary
import com.Badnng.moe.ocr.OcrCropTrace
import com.Badnng.moe.ui.LocalAppUi

/**
 * 「识别流程排查」的 MD3E 实现：原图 → 二次截图 → 识别结果的箭头式链路。
 * Miuix 皮肤下由 [MiuixOcrTracePage] 提供同样内容，两个实现共用 [OcrTraceArtwork] 的绘制层。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Md3eOcrTracePage(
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
        val image = rememberTraceScreenshot(state)
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        title = { Text("识别流程排查") },
                        navigationIcon = {
                            LocalAppUi.current.topBarBackButton(onDismiss, false)
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                    )
                },
            ) { padding ->
                val summary = state.summary
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = padding.calculateTopPadding() + 8.dp,
                        bottom = padding.calculateBottomPadding() + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item { Md3eTraceOverview(state, summary) }
                    if (image == null) {
                        item {
                            TraceHint(
                                if (state.screenshotAvailable) {
                                    "原图解码失败，仅能查看裁剪与识别数据"
                                } else {
                                    "原图已不存在，仅能查看裁剪与识别数据"
                                },
                            )
                        }
                    } else {
                        item { Md3eTraceRootNode(image, summary) }
                    }
                    if (summary.crops.isEmpty()) {
                        item {
                            TraceHint(
                                "这次识别没有记录裁剪明细。请在「设置 → 调试 → 显示 OCR 调试信息」打开后重新识别一次；" +
                                    "开关只对打开之后的识别生效。",
                            )
                        }
                    }
                    itemsIndexed(summary.crops) { index, crop ->
                        Md3eTraceBranchCard(index = index, crop = crop, image = image, summary = summary)
                    }
                }
            }
        }
    }
}

@Composable
private fun Md3eTraceOverview(state: OcrTraceUiState, summary: EngineRecognitionSummary) {
    val extracted = summary.crops.count { it.code != null }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("原图 → 二次截图 → 识别结果", fontWeight = FontWeight.SemiBold)
            TraceCaption(
                "页面类型 ${summary.pageType.ifBlank { "未判定" }} · 品牌 ${summary.brand ?: "未识别"} · " +
                    "定位词命中 ${summary.keywordHitCount} 处",
            )
            TraceCaption(
                "裁剪区 ${summary.cropCount} 个 · 出码 ${summary.codeCount} 个 · 建单 ${summary.codes.size} 个 · " +
                    "引擎耗时 ${summary.totalMs} ms",
            )
            if (summary.crops.isNotEmpty() && extracted != summary.cropCount) {
                Text(
                    "注意：${summary.cropCount - extracted} 个裁剪区没有提取到码，展开对应分支查看原因",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (summary.blockedRegionCount > 0) {
                TraceCaption(
                    "已按自定义屏蔽词跳过 ${summary.blockedRegionCount} 个区域（未框选、未二次识别）",
                )
            }
            if (!state.screenshotAvailable) {
                Text(
                    "原图文件缺失，无法还原框选位置",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun Md3eTraceRootNode(image: ImageBitmap, summary: EngineRecognitionSummary) {
    val selectedColor = MaterialTheme.colorScheme.primary
    val candidateColor = MaterialTheme.colorScheme.tertiary
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("原图 · 全部裁剪区", fontWeight = FontWeight.SemiBold)
            TraceRootArtwork(
                image = image,
                summary = summary,
                selectedColor = selectedColor,
                candidateColor = candidateColor,
                outlineColor = MaterialTheme.colorScheme.outline,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Md3eLegendDot(selectedColor, "已建单")
                Md3eLegendDot(candidateColor, "未选中/未出码")
            }
            TraceCaption("粗框是二次识别的裁剪范围，编号与下方分支一一对应")
        }
    }
}

@Composable
private fun Md3eTraceBranchCard(
    index: Int,
    crop: OcrCropTrace,
    image: ImageBitmap?,
    summary: EngineRecognitionSummary,
) {
    val accent = if (crop.selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.tertiary
    }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = accent.copy(alpha = 0.16f),
                    contentColor = accent,
                ) {
                    Text(
                        text = "${index + 1}",
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = crop.anchor ?: "无定位词锚点",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        crop.code == null -> "未出码"
                        crop.selected -> "已建单"
                        else -> "未选中"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        crop.code == null -> MaterialTheme.colorScheme.error
                        else -> accent
                    },
                )
            }
            TraceCaption(
                "裁剪框 [${crop.left}, ${crop.top}, ${crop.right}, ${crop.bottom}] · " +
                    "Pass2 耗时 ${crop.pass2Ms} ms · 得分 ${crop.score}",
            )

            Md3eStageLabel("① 原图 · 本次框选位置")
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
                Md3eImagePlaceholder()
            }

            TraceArrowArtwork(MaterialTheme.colorScheme.outline)

            Md3eStageLabel("② 二次截图 · Pass2 实际输入")
            if (image != null) {
                TraceCropArtwork(image = image, crop = crop, summary = summary)
            } else {
                Md3eImagePlaceholder()
            }

            TraceArrowArtwork(MaterialTheme.colorScheme.outline)

            Md3eStageLabel("③ 识别信息 · 裁剪区里读到的内容")
            Md3eTraceResult(crop)
        }
    }
}

@Composable
private fun Md3eTraceResult(crop: OcrCropTrace) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val code = crop.code
        if (code == null) {
            Text(
                "裁剪区里没有提取到码：可能是没有三段式码值，或所有候选都低于 0.90 置信度闸门",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = code,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "置信度 ${tracePercent(crop.codeConfidence ?: 0f)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = md3eTraceConfidenceColor(crop.codeConfidence ?: 0f),
                )
            }
        }
        if (crop.lines.isEmpty()) {
            TraceCaption("该裁剪区没有通过闸门的识别行（低于 0.90 的行在上游就被丢弃了）")
        } else {
            TraceCaption("识别行（${crop.lines.size} 行，仅含 ≥0.90）")
            crop.lines.forEach { line ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "· ${line.text}",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = tracePercent(line.confidence),
                        style = MaterialTheme.typography.labelSmall,
                        color = md3eTraceConfidenceColor(line.confidence),
                    )
                }
            }
        }
    }
}

@Composable
private fun Md3eStageLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Md3eLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(5.dp))
        TraceCaption(label)
    }
}

@Composable
private fun Md3eImagePlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(90.dp),
        contentAlignment = Alignment.Center,
    ) {
        TraceCaption("原图不可用")
    }
}

@Composable
private fun TraceHint(text: String) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(14.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TraceCaption(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun md3eTraceConfidenceColor(confidence: Float): Color = when {
    confidence >= 0.93f -> MaterialTheme.colorScheme.primary
    confidence >= 0.90f -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.error
}
