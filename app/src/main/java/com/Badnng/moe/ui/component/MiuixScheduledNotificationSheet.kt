package com.Badnng.moe.ui.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Badnng.moe.ui.miuix.LocalPageBackdrop
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun MiuixScheduledNotificationSheet(
    show: Boolean,
    onDismiss: () -> Unit,
    onSchedule: (Long) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    val performHaptic = {
        if (prefs.getBoolean("haptic_enabled", true)) {
            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
        }
    }

    var showSheet by remember { mutableStateOf(show) }
    LaunchedEffect(show) {
        showSheet = show
    }

    var showCustomTimePicker by remember { mutableStateOf(false) }
    var selectedHour by remember { mutableIntStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) }
    var selectedMinute by remember { mutableIntStateOf(java.util.Calendar.getInstance().get(java.util.Calendar.MINUTE)) }
    val scrollState = rememberScrollState()

    GlassBottomSheet(
        show = showSheet,
        backdrop = LocalPageBackdrop.current,
        modifier = Modifier.miuixBottomSheetBlurTracker(),
        dimColor = androidx.compose.ui.graphics.Color.Transparent,
        progressiveBlur = true,
        title = "选择推送时间",
        allowDismiss = true,
        enableNestedScroll = true,
        onDismissRequest = { showSheet = false },
        onDismissFinished = {
            onDismiss()
        },
        scrollOffset = { scrollState.value.toFloat() },
    ) { contentPadding ->
        val dismiss = LocalDismissState.current

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(contentPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AnimatedContent(
                targetState = showCustomTimePicker,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(300)) + slideInVertically(
                        initialOffsetY = { it / 4 },
                        animationSpec = tween(300)
                    )) togetherWith (fadeOut(animationSpec = tween(200)) + slideOutVertically(
                        targetOffsetY = { -it / 4 },
                        animationSpec = tween(200)
                    )) using SizeTransform(clip = false)
                },
                label = "timePickerSwitch"
            ) { customMode ->
                if (!customMode) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val presets = listOf(
                            "5 分钟" to 5L,
                            "10 分钟" to 10L,
                            "30 分钟" to 30L,
                            "1 小时" to 60L,
                            "2 小时" to 120L
                        )
                        presets.chunked(2).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                row.forEach { (label, minutes) ->
                                    GlassDialogButton(
                                        onClick = {
                                            performHaptic()
                                            val triggerAt = System.currentTimeMillis() + minutes * 60 * 1000
                                            onSchedule(triggerAt)
                                            dismiss?.invoke()
                                        },
                                        role = GlassDialogButtonRole.Normal,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(label, style = MiuixTheme.textStyles.button)
                                    }
                                }
                                if (row.size < 2) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                        HorizontalDivider(color = MiuixTheme.colorScheme.outline)
                        GlassDialogButton(
                            onClick = { performHaptic(); showCustomTimePicker = true },
                            role = GlassDialogButtonRole.Primary,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("自定义时间", style = MiuixTheme.textStyles.button)
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .miuixTimePickerTopProgressiveBlur(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiuixProgressiveNumberPicker(
                                value = selectedHour,
                                onValueChange = { selectedHour = it },
                                range = 0..23,
                                wrapAround = true,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = ":",
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = MiuixTheme.colorScheme.onSurface
                            )
                            MiuixProgressiveNumberPicker(
                                value = selectedMinute,
                                onValueChange = { selectedMinute = it },
                                range = 0..59,
                                wrapAround = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassDialogButton(
                                onClick = { performHaptic(); showCustomTimePicker = false },
                                role = GlassDialogButtonRole.Normal,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("返回", style = MiuixTheme.textStyles.button)
                            }
                            GlassDialogButton(
                                onClick = {
                                    performHaptic()
                                    val now = java.util.Calendar.getInstance()
                                    val target = java.util.Calendar.getInstance().apply {
                                        set(java.util.Calendar.HOUR_OF_DAY, selectedHour)
                                        set(java.util.Calendar.MINUTE, selectedMinute)
                                        set(java.util.Calendar.SECOND, 0)
                                        set(java.util.Calendar.MILLISECOND, 0)
                                    }
                                    if (target.before(now)) {
                                        target.add(java.util.Calendar.DAY_OF_MONTH, 1)
                                    }
                                    onSchedule(target.timeInMillis)
                                    dismiss?.invoke()
                                },
                                role = GlassDialogButtonRole.Primary,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("确认", style = MiuixTheme.textStyles.button)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
