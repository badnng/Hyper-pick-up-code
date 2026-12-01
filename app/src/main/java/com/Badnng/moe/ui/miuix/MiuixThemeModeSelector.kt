package com.Badnng.moe.ui.miuix

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.Badnng.moe.ui.theme.MiuixThemePreviewColors
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun MiuixThemeModeSelector(
    isDarkSelected: Boolean,
    onSelectDark: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ThemeModePreviewCard(
            label = "浅色模式",
            isDarkPreview = false,
            selected = !isDarkSelected,
            onClick = { onSelectDark(false) },
            modifier = Modifier.weight(1f),
        )
        ThemeModePreviewCard(
            label = "深色模式",
            isDarkPreview = true,
            selected = isDarkSelected,
            onClick = { onSelectDark(true) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ThemeModePreviewCard(
    label: String,
    isDarkPreview: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val wallpaperBrush = remember {
        Brush.verticalGradient(
            listOf(
                MiuixThemePreviewColors.WallpaperTop,
                MiuixThemePreviewColors.WallpaperBottom,
            ),
        )
    }
    val bubbleColor = if (isDarkPreview) {
        MiuixThemePreviewColors.DarkBubbleSurface
    } else {
        MiuixThemePreviewColors.LightBubbleSurface
    }
    val barColor = if (isDarkPreview) {
        MiuixThemePreviewColors.DarkBubbleBar
    } else {
        MiuixThemePreviewColors.LightBubbleBar
    }
    val borderWidth = animateDpAsState(
        targetValue = if (selected) 2.dp else 0.dp,
        animationSpec = tween(200),
        label = "theme_preview_border_width",
    )
    val borderColor = animateColorAsState(
        targetValue = if (selected) MiuixTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(200),
        label = "theme_preview_border_color",
    )
    val labelColor = animateColorAsState(
        targetValue = if (selected) {
            MiuixTheme.colorScheme.primary
        } else {
            MiuixTheme.colorScheme.onSurfaceVariantSummary
        },
        animationSpec = tween(200),
        label = "theme_preview_label_color",
    )

    Column(
        modifier = modifier.selectable(
            selected = selected,
            interactionSource = interactionSource,
            indication = null,
            role = Role.RadioButton,
            onClick = onClick,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .squircleBorder(
                    width = { borderWidth.value },
                    color = { borderColor.value },
                    cornerRadius = 24.dp,
                )
                .padding(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(184.dp)
                    .squircleClip(18.dp)
                    .drawBehind { drawRect(wallpaperBrush) }
                    .indication(interactionSource, LocalIndication.current)
                    .padding(horizontal = 13.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    repeat(2) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .squircleBackground(bubbleColor, 12.dp)
                                .padding(horizontal = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                        ) {
                            Spacer(
                                modifier = Modifier
                                    .fillMaxWidth(0.76f)
                                    .height(6.dp)
                                    .squircleBackground(barColor, 3.dp),
                            )
                            Spacer(
                                modifier = Modifier
                                    .fillMaxWidth(0.48f)
                                    .height(6.dp)
                                    .squircleBackground(barColor, 3.dp),
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            fontSize = MiuixTheme.textStyles.body2.fontSize,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = labelColor.value,
        )
    }
}
