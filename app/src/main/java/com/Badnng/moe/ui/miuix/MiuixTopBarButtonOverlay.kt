package com.Badnng.moe.ui.miuix

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned

private val TopBarOverlayShadowClearance = 16.dp

private class TopBarButtonOverlayEntry(val layer: GraphicsLayer) {
    var buttonCoordinates: LayoutCoordinates? = null
    var offset by mutableStateOf<Offset?>(null)

    fun updateOffset(hostCoordinates: LayoutCoordinates?) {
        val host = hostCoordinates?.takeIf { it.isAttached }
        val button = buttonCoordinates?.takeIf { it.isAttached }
        offset = if (host != null && button != null) {
            host.localPositionOf(button, Offset.Zero)
        } else {
            null
        }
    }
}

private class TopBarButtonOverlayState {
    var hostCoordinates: LayoutCoordinates? = null
    val entries = mutableStateListOf<TopBarButtonOverlayEntry>()

    fun updateAllOffsets() {
        entries.forEach { it.updateOffset(hostCoordinates) }
    }
}

private val LocalTopBarButtonOverlay = staticCompositionLocalOf<TopBarButtonOverlayState?> { null }

/** 将按钮绘制在 TopAppBar 的 clipToBounds 外，布局、触摸和无障碍节点仍留在导航槽位。 */
@Composable
internal fun MiuixTopBarButtonOverlay(content: @Composable () -> Unit) {
    val overlay = remember { TopBarButtonOverlayState() }
    Box(
        modifier = Modifier
            .onGloballyPositioned {
                overlay.hostCoordinates = it
                overlay.updateAllOffsets()
            }
            .drawWithContent {
                drawContent()
                val padPx = TopBarOverlayShadowClearance.toPx()
                overlay.entries.forEach { entry ->
                    val offset = entry.offset
                    if (offset != null) {
                        translate(offset.x - padPx, offset.y - padPx) { drawLayer(entry.layer) }
                    }
                }
            },
    ) {
        CompositionLocalProvider(LocalTopBarButtonOverlay provides overlay) {
            content()
        }
    }
}

@Composable
internal fun rememberMiuixTopBarButtonOverlayModifier(): Modifier {
    val overlay = LocalTopBarButtonOverlay.current ?: return Modifier
    val layer = rememberGraphicsLayer()
    val entry = remember(layer) { TopBarButtonOverlayEntry(layer) }
    DisposableEffect(overlay, entry) {
        overlay.entries.add(entry)
        entry.updateOffset(overlay.hostCoordinates)
        onDispose {
            overlay.entries.remove(entry)
            entry.buttonCoordinates = null
            entry.offset = null
        }
    }
    return Modifier
        .onGloballyPositioned {
            entry.buttonCoordinates = it
            entry.updateOffset(overlay.hostCoordinates)
        }
        .drawWithContent {
            // 在缩放、阴影和圆形裁剪之前录制，并在四周预留 TopBarOverlayShadowClearance 缓冲空间，
            // 避免越界圆形阴影在离屏层边界处被裁成圆方/正方形。
            // 只录制不在原槽位绘制，由顶栏外层统一回放，防止阴影叠加。
            val padPx = TopBarOverlayShadowClearance.toPx()
            val padIntPx = TopBarOverlayShadowClearance.roundToPx()
            val expandedSize = IntSize(
                width = (size.width + padIntPx * 2f).toInt().coerceAtLeast(1),
                height = (size.height + padIntPx * 2f).toInt().coerceAtLeast(1),
            )
            layer.record(size = expandedSize) {
                translate(padPx, padPx) {
                    this@drawWithContent.drawContent()
                }
            }
        }
}
