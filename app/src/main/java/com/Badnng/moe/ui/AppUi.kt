package com.Badnng.moe.ui

import android.content.Context
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.Badnng.moe.ui.component.BlockedWordsEditorState
import com.Badnng.moe.ui.component.GroupPosition
import com.Badnng.moe.ui.component.PromptEditorVisuals
import com.Badnng.moe.ui.component.OrderDetailActions
import com.Badnng.moe.ui.component.OrderDetailUiState
import com.Badnng.moe.ui.component.OcrTraceUiState

/**
 * UI 兼容层接口。所有新功能必须通过 LocalAppUi.current 调用组件，
 * 确保 MD3E / Miuix 双 UI 同步显示。
 */
data class AppUi(
    // 设置分组
    val settingsGroup: @Composable (modifier: Modifier, content: @Composable ColumnScope.() -> Unit) -> Unit,
    val settingsGroupItem: @Composable (title: String, description: String?, position: GroupPosition, onClick: () -> Unit, trailing: @Composable (() -> Unit)?) -> Unit,
    val settingsGroupValueItem: @Composable (title: String, value: String, position: GroupPosition, onClick: () -> Unit) -> Unit,
    val settingsGroupSwitchItem: @Composable (title: String, description: String?, position: GroupPosition, checked: Boolean, onCheckedChange: (Boolean) -> Unit) -> Unit,
    // 设置列表
    val settingsListItem: @Composable (title: String, description: String?, onClick: () -> Unit) -> Unit,
    // 分区标题
    val preferenceSection: @Composable (title: String, content: @Composable () -> Unit) -> Unit,
    // 权限项
    val permissionItem: @Composable (title: String, description: String, isGranted: Boolean, actionButton: @Composable (() -> Unit)?) -> Unit,
    // 截图模式选择
    val captureModeItem: @Composable (title: String, description: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) -> Unit,
    // 选择芯片
    val choiceChip: @Composable (label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) -> Unit,
    // 独立开关项
    val preferenceSwitchItem: @Composable (title: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) -> Unit,
    // 通知识别应用页顶栏菜单
    val notificationAppsTopBarAction: @Composable (showSystemApps: Boolean, onShowSystemAppsChange: (Boolean) -> Unit, onSearchClick: () -> Unit, performHaptic: () -> Unit) -> Unit,
    // 顶栏返回按钮；分栏模式沿用关闭图标。
    val topBarBackButton: @Composable (onClick: () -> Unit, supportingPane: Boolean) -> Unit,
    // 自定义 Prompt 编辑器
    val promptEditor: @Composable (lineCount: Int, onRestoreDefault: () -> Unit, modifier: Modifier, editor: @Composable (PromptEditorVisuals) -> Unit) -> Unit,
    // 自定义屏蔽词编辑器
    val blockedWordsEditor: @Composable (state: BlockedWordsEditorState, performHaptic: () -> Unit) -> Unit,
    // 识别详情主体
    val orderDetailContent: @Composable (state: OrderDetailUiState, actions: OrderDetailActions, modifier: Modifier) -> Unit,
    // 全屏图片关闭按钮
    val fullScreenImageCloseButton: @Composable (onClick: () -> Unit) -> Unit,
    // 识别流程排查子页：原图 → 二次截图 → 识别结果（双 UI 各自实现）
    val ocrTracePage: @Composable (state: OcrTraceUiState, onDismiss: () -> Unit) -> Unit,
    // 设置子页面通用操作与安全输入
    val primaryActionButton: @Composable (text: String, enabled: Boolean, onClick: () -> Unit) -> Unit,
    // 更新弹窗的下载入口允许文字换行并自然增高。
    val updateDownloadButton: @Composable (text: String, enabled: Boolean, onClick: () -> Unit) -> Unit,
    val messageBlock: @Composable (text: String, isError: Boolean) -> Unit,
    // 品牌特征词表单：输入控件由当前 UI 实现提供。
    val ruleTextInput: @Composable (
        label: String, value: String, singleLine: Boolean, modifier: Modifier, onValueChange: (String) -> Unit,
    ) -> Unit,
    val brandFeatureWordsEditor: @Composable (
        words: List<com.Badnng.moe.rules.BrandFeatureWord>, input: String,
        enabled: Boolean, onInputChange: (String) -> Unit,
        onAdd: () -> Unit, onRemove: (String) -> Unit,
    ) -> Unit,
    val securePasswordDialog: @Composable (
        requireConfirmation: Boolean,
        performHaptic: () -> Unit,
        onDismiss: () -> Unit,
        onConfirm: (String) -> Unit,
    ) -> Unit,
)

val LocalAppUi = staticCompositionLocalOf<AppUi> { error("No AppUi provided") }

/** Keeps a transitioning UI subtree pinned to the style it was composed with. */
val LocalIsMiuixUi = staticCompositionLocalOf<Boolean?> { null }

@Composable
internal fun rememberTopBarBackClick(onClick: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val preferences = remember(context) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    }
    val haptic = LocalHapticFeedback.current
    val currentOnClick by rememberUpdatedState(onClick)
    return remember(preferences, haptic) {
        {
            if (preferences.getBoolean("haptic_enabled", true)) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            currentOnClick()
        }
    }
}
