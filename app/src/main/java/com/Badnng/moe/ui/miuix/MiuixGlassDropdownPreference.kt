package com.Badnng.moe.ui.miuix

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixIndication
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

/**
 * 支持禁用项、副标题以及自定义彩色前置图标（如服务商 Logo）的玻璃下拉选项。
 */
data class MiuixGlassDropdownOption(
    val text: String,
    val summary: String? = null,
    val enabled: Boolean = true,
    val leadingContent: (@Composable () -> Unit)? = null,
)

/**
 * 基于 `GlassDropdownPopup` + `GlassPopupItem` 的偏好下拉行，
 * 补齐 `GlassDropdownPreference` 不支持的单选项禁用与彩色 Logo 渲染场景。
 */
@Composable
fun MiuixGlassRichDropdownPreference(
    title: String,
    options: List<MiuixGlassDropdownOption>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    backdrop: Backdrop? = LocalPageBackdrop.current,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    showValue: Boolean = true,
    renderInRootScaffold: Boolean = true,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
) {
    var expanded by remember { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    val anchor = rememberGlassPopupAnchor()
    val actualEnabled = enabled && options.isNotEmpty()
    val hapticFeedback = LocalHapticFeedback.current

    LaunchedEffect(actualEnabled) {
        if (!actualEnabled) expanded = false
    }
    LaunchedEffect(expanded) {
        if (expanded) {
            mounted.value = true
        } else if (mounted.value) {
            delay(360)
            mounted.value = false
        }
    }

    val actionColor = if (actualEnabled) {
        MiuixTheme.colorScheme.onSurfaceVariantActions
    } else {
        MiuixTheme.colorScheme.disabledOnSecondaryVariant
    }
    // 关闭态（未展开且已结束收起动画）不再挂 onGloballyPositioned：
    // 此时锚点坐标不会被消费，避免列表滚动/重排时每帧执行坐标回调。
    val trackAnchorBounds = expanded || mounted.value

    BasicComponent(
        modifier = modifier,
        title = title,
        summary = summary,
        endActions = {
            Row(
                modifier = Modifier
                    .then(
                        if (trackAnchorBounds) {
                            Modifier.onGloballyPositioned { anchorBounds = it.boundsInWindow() }
                        } else {
                            Modifier
                        }
                    )
                    .glassPopupAnchorValue(anchor),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val value = options.getOrNull(selectedIndex)?.text
                if (showValue && !value.isNullOrEmpty()) {
                    Text(
                        text = value,
                        modifier = Modifier.padding(end = 8.dp).weight(1f, fill = false),
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        color = actionColor,
                        textAlign = TextAlign.End,
                    )
                }
                DropdownArrowEndAction(actionColor = actionColor)
            }
        },
        insideMargin = insideMargin,
        onClick = {
            val next = !expanded
            expanded = next
            if (next) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.ContextClick)
            }
        },
        role = Role.DropdownList,
        holdDownState = mounted.value,
        enabled = actualEnabled,
    )

    if (!mounted.value) return

    PopupLayout(
        visible = mounted,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        renderInRootScaffold = renderInRootScaffold,
    ) {
        val show = expanded && actualEnabled
        if (show && anchorBounds == Rect.Zero) return@PopupLayout
        Box(modifier = Modifier.fillMaxSize()) {
            GlassDropdownPopup(
                show = show,
                onDismissRequest = { expanded = false },
                anchorBounds = anchorBounds,
                backdrop = backdrop,
                anchor = anchor,
            ) {
                options.forEachIndexed { index, option ->
                    val isSelected = index == selectedIndex
                    if (option.leadingContent == null) {
                        GlassPopupItem(
                            text = option.text,
                            summary = option.summary,
                            enabled = option.enabled,
                            selected = isSelected,
                            onClick = {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                                expanded = false
                                onSelectedIndexChange(index)
                            },
                        )
                    } else {
                        GlassPopupCustomLeadingItem(
                            text = option.text,
                            summary = option.summary,
                            enabled = option.enabled,
                            selected = isSelected,
                            leadingContent = option.leadingContent,
                            onClick = {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                                expanded = false
                                onSelectedIndexChange(index)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassPopupCustomLeadingItem(
    text: String,
    summary: String?,
    enabled: Boolean,
    selected: Boolean,
    leadingContent: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressedColor = GlassPopupDefaults.itemPressedColor()
    val itemShape = remember { RoundedCornerShape(14.dp) }
    val itemIndication = remember(pressedColor) {
        MiuixIndication(
            color = pressedColor.copy(alpha = 1f),
            pressAlpha = pressedColor.alpha,
        )
    }
    val contentColor = MiuixTheme.colorScheme.onSurfaceContainer
    val summaryColor = MiuixTheme.colorScheme.onSurfaceContainerVariant
    val selectedContentColor = MiuixTheme.colorScheme.primary
    val color = when {
        !enabled -> contentColor.copy(alpha = 0.4f)
        selected -> selectedContentColor
        else -> contentColor
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 6.dp)
            .clip(itemShape)
            .selectable(
                selected = selected,
                enabled = enabled,
                interactionSource = interactionSource,
                indication = itemIndication,
            ) { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .padding(end = 12.dp)
                .alpha(if (enabled) 1f else 0.4f),
            contentAlignment = Alignment.Center,
        ) {
            leadingContent()
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = text,
                fontSize = MiuixTheme.textStyles.body1.fontSize,
                fontWeight = FontWeight.Medium,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (summary != null) {
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.body2,
                    color = summaryColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = MiuixIcons.Symbol.Ok.vector(),
            contentDescription = null,
            modifier = Modifier
                .padding(start = 12.dp)
                .size(20.dp)
                .alpha(if (selected) 1f else 0f),
            tint = selectedContentColor,
        )
    }
}
