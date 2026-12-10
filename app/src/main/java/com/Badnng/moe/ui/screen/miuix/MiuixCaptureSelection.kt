package com.Badnng.moe.ui.screen.miuix

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.data.db.OrderGroup
import com.Badnng.moe.ui.miuix.LocalPageBackdrop
import com.Badnng.moe.ui.miuix.ShadowSafeAnimatedVisibility
import com.Badnng.moe.ui.miuix.MiuixTopBarGlassIconButton
import com.Badnng.moe.viewmodel.OrderViewModel
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassFloatingToolbar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import com.Badnng.moe.ui.miuix.vector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixIndication

/**
 * Miuix 订单页多选状态与批量操作管理器。
 * 统一维护编辑态、订单/订单组勾选集合、返回键退出、切 Tab 清空与失效 ID 清理。
 */
@Stable
class MiuixCaptureSelectionState {
    var isEditMode by mutableStateOf(false)
        private set

    var selectedOrderIds by mutableStateOf<Set<String>>(emptySet())
        private set

    var selectedGroupIds by mutableStateOf<Set<Long>>(emptySet())
        private set

    var showDeleteConfirm by mutableStateOf(false)

    val selectedCount: Int
        get() = selectedOrderIds.size + selectedGroupIds.size

    val hasSelection: Boolean
        get() = selectedOrderIds.isNotEmpty() || selectedGroupIds.isNotEmpty()

    fun enter() {
        isEditMode = true
    }

    fun exit() {
        isEditMode = false
        clearSelection()
    }

    fun toggleEditMode() {
        if (isEditMode) exit() else enter()
    }

    fun clearSelection() {
        selectedOrderIds = emptySet()
        selectedGroupIds = emptySet()
        showDeleteConfirm = false
    }

    fun isOrderSelected(orderId: String): Boolean = orderId in selectedOrderIds

    fun isGroupSelected(groupId: Long): Boolean = groupId in selectedGroupIds

    fun isAllSelected(currentOrderIds: Set<String>, currentGroupIds: Set<Long>): Boolean {
        val total = currentOrderIds.size + currentGroupIds.size
        if (total == 0) return false
        return currentOrderIds.all { it in selectedOrderIds } &&
            currentGroupIds.all { it in selectedGroupIds }
    }

    fun toggleOrder(orderId: String) {
        selectedOrderIds = if (orderId in selectedOrderIds) {
            selectedOrderIds - orderId
        } else {
            selectedOrderIds + orderId
        }
    }

    fun toggleGroup(groupId: Long) {
        selectedGroupIds = if (groupId in selectedGroupIds) {
            selectedGroupIds - groupId
        } else {
            selectedGroupIds + groupId
        }
    }

    fun toggleSelectAll(currentOrderIds: Set<String>, currentGroupIds: Set<Long>) {
        if (currentOrderIds.isEmpty() && currentGroupIds.isEmpty()) return
        if (isAllSelected(currentOrderIds, currentGroupIds)) {
            selectedOrderIds = selectedOrderIds - currentOrderIds
            selectedGroupIds = selectedGroupIds - currentGroupIds
        } else {
            selectedOrderIds = selectedOrderIds + currentOrderIds
            selectedGroupIds = selectedGroupIds + currentGroupIds
        }
    }

    fun pruneInvalid(validOrderIds: Set<String>, validGroupIds: Set<Long>) {
        val nextOrders = selectedOrderIds.intersect(validOrderIds)
        if (nextOrders.size != selectedOrderIds.size) {
            selectedOrderIds = nextOrders
        }
        val nextGroups = selectedGroupIds.intersect(validGroupIds)
        if (nextGroups.size != selectedGroupIds.size) {
            selectedGroupIds = nextGroups
        }
    }

    fun completeSelected(viewModel: OrderViewModel) {
        selectedOrderIds.forEach { viewModel.markAsCompleted(it) }
        selectedGroupIds.forEach { viewModel.markGroupAsCompleted(it) }
        clearSelection()
    }

    fun deleteSelected(
        viewModel: OrderViewModel,
        allOrders: List<OrderEntity>,
        allGroups: List<OrderGroup>,
    ) {
        val orderById = allOrders.associateBy { it.id }
        val groupById = allGroups.associateBy { it.id }
        selectedOrderIds.forEach { id -> orderById[id]?.let { viewModel.deleteOrder(it) } }
        selectedGroupIds.forEach { id -> groupById[id]?.let { viewModel.deleteGroup(it) } }
        clearSelection()
    }
}

@Composable
fun rememberMiuixCaptureSelectionState(
    selectedTab: Int,
    currentOrderIds: Set<String>,
    currentGroupIds: Set<Long>,
    onEditModeChange: (Boolean) -> Unit,
): MiuixCaptureSelectionState {
    val state = remember { MiuixCaptureSelectionState() }

    LaunchedEffect(state.isEditMode) {
        onEditModeChange(state.isEditMode)
    }

    // 切换待取/已取 Tab 时清空跨 Tab 勾选，避免误操作
    LaunchedEffect(selectedTab) {
        state.clearSelection()
    }

    // 数据变更时自动剔除已不存在的 ID
    LaunchedEffect(currentOrderIds, currentGroupIds) {
        state.pruneInvalid(currentOrderIds, currentGroupIds)
    }

    // 多选模式下按系统返回键优先退出多选
    BackHandler(enabled = state.isEditMode) {
        state.exit()
    }

    return state
}

/**
 * 顶栏左侧关闭多选按钮（仅编辑模式下显示）。
 */
@Composable
fun MiuixEditModeCloseButton(
    onExit: () -> Unit,
    alwaysShowGlass: Boolean = false,
) {
    MiuixTopBarGlassIconButton(
        onClick = onExit,
        alwaysShowGlass = alwaysShowGlass,
    ) {
        Icon(
            imageVector = MiuixIcons.Symbol.Close1.vector(),
            contentDescription = "退出多选",
            tint = MiuixTheme.colorScheme.onSurface,
        )
    }
}

/**
 * 顶栏右侧操作按钮：
 * - 普通模式：进入多选（ListView）
 * - 多选模式：一键全选 / 取消全选（SelectAll，全选态主色高亮）
 */
@Composable
fun MiuixEditModeActionButton(
    isEditMode: Boolean,
    isAllSelected: Boolean,
    hasSelectableItems: Boolean,
    onEnterEditMode: () -> Unit,
    onToggleSelectAll: () -> Unit,
    alwaysShowGlass: Boolean = false,
) {
    if (!isEditMode) {
        MiuixTopBarGlassIconButton(
            onClick = onEnterEditMode,
            alwaysShowGlass = alwaysShowGlass,
        ) {
            Icon(
                imageVector = MiuixIcons.Symbol.ListView.vector(),
                contentDescription = "管理",
                tint = MiuixTheme.colorScheme.onSurface,
            )
        }
    } else {
        val tint by animateColorAsState(
            targetValue = when {
                !hasSelectableItems -> MiuixTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                isAllSelected -> MiuixTheme.colorScheme.primary
                else -> MiuixTheme.colorScheme.onSurface
            },
            label = "selectAllIconTint",
        )
        MiuixTopBarGlassIconButton(
            onClick = { if (hasSelectableItems) onToggleSelectAll() },
            alwaysShowGlass = alwaysShowGlass,
        ) {
            Icon(
                imageVector = MiuixIcons.Symbol.SelectAll.vector(),
                contentDescription = if (isAllSelected) "取消全选" else "全选",
                tint = tint,
            )
        }
    }
}

/**
 * 可多选列表项容器：
 * 左侧勾选框平滑展开，卡片在选中时带有轻微缩放与主色高亮描边，一眼区分选中状态。
 */
@Composable
fun MiuixSelectableRow(
    isEditMode: Boolean,
    isSelectedProvider: () -> Boolean,
    onToggleSelect: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // 勾选态在叶节点读取，避免调用方在屏幕顶层读取选择集合。
    val selected = isSelectedProvider()
    val cardScale by animateFloatAsState(
        targetValue = if (isEditMode && selected) 0.988f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
        label = "selectableCardScale",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        AnimatedVisibility(
            visible = isEditMode,
            enter = expandHorizontally(expandFrom = Alignment.Start) + fadeIn(),
            exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut(),
        ) {
            Checkbox(
                state = if (selected) ToggleableState.On else ToggleableState.Off,
                onClick = onToggleSelect,
                modifier = Modifier.padding(start = 4.dp, end = 12.dp),
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                },
        ) {
            content()
        }
    }
}

/**
 * HyperOS 风格单层底部悬浮多选操作栏与删除确认弹窗。
 * 进入多选模式后稳定停驻在底部，未选中时按钮柔和置灰不乱跳，选中后高亮可操作。
 */
@Composable
fun BoxScope.MiuixSelectionOverlay(
    state: MiuixCaptureSelectionState,
    selectedTab: Int,
    backdrop: LayerBackdrop?,
    bottomPadding: Dp,
    onOverlayHeightPxChange: (Int) -> Unit,
    onPerformHaptic: () -> Unit,
    onCompleteSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
) {
    val enabled = state.hasSelection

    ShadowSafeAnimatedVisibility(
        visible = state.isEditMode,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
        clearance = 28.dp,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = bottomPadding),
    ) {
        GlassFloatingToolbar(
            modifier = Modifier.onSizeChanged { onOverlayHeightPxChange(it.height) },
            backdrop = backdrop,
            cornerRadius = 28.dp,
            outSidePadding = PaddingValues(0.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selectedTab != 1) {
                    MiuixSelectionBarAction(
                        icon = MiuixIcons.Symbol.Ok.vector(),
                        label = "已取",
                        activeColor = MiuixTheme.colorScheme.primary,
                        enabled = enabled,
                        onClick = {
                            onPerformHaptic()
                            onCompleteSelected()
                        },
                    )
                }
                MiuixSelectionBarAction(
                    icon = MiuixIcons.Symbol.Delete.vector(),
                    label = "删除",
                    activeColor = MiuixTheme.colorScheme.error,
                    enabled = enabled,
                    onClick = {
                        onPerformHaptic()
                        state.showDeleteConfirm = true
                    },
                )
            }
        }
    }

    GlassDialog(
        title = "确认删除",
        summary = "确定要删除选中的 ${state.selectedCount} 条记录吗？此操作不可撤销。",
        show = state.showDeleteConfirm,
        backdrop = LocalPageBackdrop.current,
        onDismissRequest = { state.showDeleteConfirm = false },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassDialogButton(
                onClick = {
                    onPerformHaptic()
                    state.showDeleteConfirm = false
                },
                role = GlassDialogButtonRole.Normal,
                modifier = Modifier.weight(1f),
            ) {
                Text("取消", style = MiuixTheme.textStyles.button)
            }
            GlassDialogButton(
                onClick = {
                    onPerformHaptic()
                    onDeleteSelected()
                },
                role = GlassDialogButtonRole.Destructive,
                modifier = Modifier.weight(1f),
            ) {
                Text("删除", style = MiuixTheme.textStyles.button)
            }
        }
    }
}

@Composable
private fun MiuixSelectionBarAction(
    icon: ImageVector,
    label: String,
    activeColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val contentColor by animateColorAsState(
        targetValue = if (enabled) {
            activeColor
        } else {
            MiuixTheme.colorScheme.onSurface.copy(alpha = 0.32f)
        },
        label = "selectionBarActionColor",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .widthIn(min = 76.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = MiuixIndication(),
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}
