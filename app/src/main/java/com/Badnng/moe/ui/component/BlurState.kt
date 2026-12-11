package com.Badnng.moe.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo

/**
 * 全局 BottomSheet 模糊状态
 * 任何 BottomSheet 显示时设置为 true，MiuixMainContent 读取并显示模糊
 * progress: 0f=完全关闭, 1f=完全展开，跟随 Sheet 拖拽实时变化
 */
object BlurState {
    private val activeSheetCount = mutableIntStateOf(0)
    private val sheetProgressMap = LinkedHashMap<Any, Float>()
    val isAnySheetVisible = mutableStateOf(false)
    val progress = mutableFloatStateOf(0f)

    fun show() {
        activeSheetCount.intValue += 1
        isAnySheetVisible.value = true
    }

    fun hide() {
        activeSheetCount.intValue = (activeSheetCount.intValue - 1).coerceAtLeast(0)
        if (activeSheetCount.intValue == 0 && sheetProgressMap.isEmpty()) {
            isAnySheetVisible.value = false
            progress.floatValue = 0f
        }
    }

    fun updateProgress(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        progress.floatValue = clamped
        isAnySheetVisible.value = clamped > 0.001f || activeSheetCount.intValue > 0
    }

    fun updateProgress(token: Any, value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        sheetProgressMap[token] = clamped
        syncFromMap()
    }

    fun clearProgress(token: Any) {
        if (sheetProgressMap.remove(token) != null) {
            syncFromMap()
        }
    }

    private fun syncFromMap() {
        val maxProgress = sheetProgressMap.values.maxOrNull() ?: 0f
        progress.floatValue = maxProgress
        isAnySheetVisible.value = maxProgress > 0.001f || activeSheetCount.intValue > 0
    }
}

/**
 * 挂在 `GlassBottomSheet(modifier = ...)` 上，逐帧跟踪弹窗面板的实际进出与跟手拖拽位移，
 * 实时驱动 [BlurState.progress]（0f=完全收起，1f=完全展开），退出组合时自动清零。
 */
fun Modifier.miuixBottomSheetBlurTracker(): Modifier = this then MiuixBottomSheetBlurTrackerElement

private data object MiuixBottomSheetBlurTrackerElement : ModifierNodeElement<MiuixBottomSheetBlurTrackerNode>() {
    override fun create(): MiuixBottomSheetBlurTrackerNode = MiuixBottomSheetBlurTrackerNode()
    override fun update(node: MiuixBottomSheetBlurTrackerNode) = Unit
    override fun InspectorInfo.inspectableProperties() {
        name = "miuixBottomSheetBlurTracker"
    }
}

private class MiuixBottomSheetBlurTrackerNode : Modifier.Node(), LayoutAwareModifierNode {
    override fun onPlaced(coordinates: LayoutCoordinates) {
        if (!coordinates.isAttached) {
            BlurState.clearProgress(this)
            return
        }
        val sheetHeight = coordinates.size.height.toFloat()
        val rootHeight = coordinates.findRootCoordinates().size.height.toFloat()
        if (sheetHeight <= 0f || rootHeight <= 0f) return
        val sheetTopInRoot = coordinates.positionInRoot().y
        val visibleHeight = (rootHeight - sheetTopInRoot).coerceIn(0f, sheetHeight)
        BlurState.updateProgress(this, visibleHeight / sheetHeight)
    }

    override fun onDetach() {
        BlurState.clearProgress(this)
    }
}

@Composable
fun MiuixBottomSheetBlurEffect(visible: Boolean) {
    DisposableEffect(visible) {
        if (visible) {
            BlurState.show()
            onDispose { BlurState.hide() }
        } else {
            onDispose {}
        }
    }
}
