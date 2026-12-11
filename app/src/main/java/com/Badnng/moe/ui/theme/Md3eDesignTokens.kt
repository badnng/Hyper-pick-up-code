package com.Badnng.moe.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.Badnng.moe.ui.component.GroupPosition

/**
 * MD3 Expressive 统一间距、圆角与内容宽度约束 Token。
 * 基于 MD3 4dp/8dp 网格，并参考 Miuix 清晰的分组卡片排版节奏。
 */
object Md3eSpacing {
    val ScreenHorizontal = 16.dp
    val SectionGap = 20.dp
    val CardGap = 12.dp
    val GroupItemGap = 2.dp
    val CardPadding = 16.dp
    val CardPaddingLarge = 18.dp
    val MaxContentWidth = 840.dp
}

object Md3eShapes {
    val CardCorner = 20.dp
    val GroupOuterCorner = 20.dp
    val GroupInnerCorner = 4.dp
    val ControlCorner = 16.dp

    val Card: Shape = RoundedCornerShape(CardCorner)
    val FloatingBar: Shape = RoundedCornerShape(24.dp)

    fun segmentedGroupItem(position: GroupPosition): Shape = when (position) {
        GroupPosition.Single -> RoundedCornerShape(GroupOuterCorner)
        GroupPosition.First -> RoundedCornerShape(
            topStart = GroupOuterCorner,
            topEnd = GroupOuterCorner,
            bottomStart = GroupInnerCorner,
            bottomEnd = GroupInnerCorner,
        )
        GroupPosition.Middle -> RoundedCornerShape(GroupInnerCorner)
        GroupPosition.Last -> RoundedCornerShape(
            topStart = GroupInnerCorner,
            topEnd = GroupInnerCorner,
            bottomStart = GroupOuterCorner,
            bottomEnd = GroupOuterCorner,
        )
    }

    fun segmentedIndexShape(index: Int, count: Int): Shape {
        val position = when {
            count <= 1 -> GroupPosition.Single
            index == 0 -> GroupPosition.First
            index == count - 1 -> GroupPosition.Last
            else -> GroupPosition.Middle
        }
        return segmentedGroupItem(position)
    }
}
