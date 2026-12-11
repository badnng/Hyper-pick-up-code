package com.Badnng.moe.ui.screen.miuix

import androidx.compose.animation.core.Animatable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [CardMorphController.coverProgressAbove] 是 `drawWithContent` / `graphicsLayer` 里的逐帧查询，
 * 用零分配的索引循环替代了原来的 `dropWhile().drop(1)`。这里锁住它的语义：
 * 只取**排在该会话之后**（叠加层里压住它的）会话的最大进度，不能把自身或下层算进来。
 */
class CardMorphCoverProgressTest {

    @Test
    fun coverProgressUsesOnlySessionsAboveTarget() {
        val controller = newController()
        val bottom = newSession("bottom")
        val middle = newSession("middle")
        val top = newSession("top")
        controller.sessions.addAll(listOf(bottom, middle, top))

        bottom.progressState.value = 0.9f
        middle.progressState.value = 0.6f
        top.progressState.value = 0.3f

        assertEquals(0.6f, controller.coverProgressAbove(bottom), 0f)
        assertEquals(0.3f, controller.coverProgressAbove(middle), 0f)
        assertEquals(0f, controller.coverProgressAbove(top), 0f)
    }

    @Test
    fun coverProgressIgnoresSessionsBelowAndMissingTarget() {
        val controller = newController()
        val bottom = newSession("bottom")
        val top = newSession("top")
        controller.sessions.addAll(listOf(bottom, top))

        bottom.progressState.value = 1f
        top.progressState.value = 0.2f

        // 下层进度再高也不影响上层：cover 只看向上压住自己的那部分。
        assertEquals(0.2f, controller.coverProgressAbove(bottom), 0f)
        // 目标不在列表里（会话刚退场）时按 0 处理，而不是误取全场最大值。
        assertEquals(0f, controller.coverProgressAbove(newSession("gone")), 0f)
        assertEquals(0f, controller.coverProgressAbove(top), 0f)
    }

    private fun newController(): CardMorphController =
        CardMorphController(CoroutineScope(Dispatchers.Unconfined))

    private fun newSession(key: String): CardMorphSession = CardMorphSession(
        key = key,
        bounds = CardMorphBounds(
            rect = Rect(0f, 0f, 100f, 100f),
            cornerRadius = 16.dp,
        ),
        payload = null,
        card = {},
        animation = Animatable(0f),
    )
}
