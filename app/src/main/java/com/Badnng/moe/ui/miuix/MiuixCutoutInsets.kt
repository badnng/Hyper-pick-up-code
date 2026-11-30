package com.Badnng.moe.ui.miuix

import android.graphics.Insets
import android.graphics.Rect
import android.view.DisplayCutout
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsAnimation
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import top.yukonga.miuix.kmp.theme.LocalDisplayCutoutFixEnabled
import java.util.WeakHashMap
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 替代 Miuix 内置的 `ProvideDisplayCutoutFix`。
 *
 * 阔折叠展开为平板比例后，系统会把左上 / 右上角的挖孔摄像头记入水平安全边距，
 * 导致顶栏按钮被横向推到摄像头左下侧，侧边栏收起时的居中与边距也被单侧压缩。
 * 这里把「位于顶部状态栏带内」的挖孔改记为顶部避让（按钮落在摄像头正下方），
 * 并从左右水平避让中剔除；位于屏幕侧边中部的挖孔仍按原样水平避让。
 */
@Composable
fun ProvideNormalizedDisplayCutoutInsets(content: @Composable () -> Unit) {
    val view = LocalView.current
    DisposableEffect(view) {
        val target = (view.parent as? View) ?: view.rootView
        NormalizedCutoutRegistry.acquire(target)
        onDispose { NormalizedCutoutRegistry.release(target) }
    }
    CompositionLocalProvider(LocalDisplayCutoutFixEnabled provides false) {
        content()
    }
}

private class NormalizedCutoutRegistration(val view: View) {
    var refCount = 0

    private val insetsListener = View.OnApplyWindowInsetsListener { v, insets ->
        v.onApplyWindowInsets(normalize(v, insets))
    }

    private val animationCallback =
        object : WindowInsetsAnimation.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
            override fun onProgress(
                insets: WindowInsets,
                runningAnimations: MutableList<WindowInsetsAnimation>,
            ): WindowInsets = normalize(view, insets)
        }

    fun install() {
        view.setOnApplyWindowInsetsListener(insetsListener)
        view.setWindowInsetsAnimationCallback(animationCallback)
        view.requestApplyInsets()
    }

    fun uninstall() {
        view.setOnApplyWindowInsetsListener(null)
        view.setWindowInsetsAnimationCallback(null)
        view.requestApplyInsets()
    }

    private fun normalize(v: View, insets: WindowInsets): WindowInsets {
        val dispatched = insets.getInsets(WindowInsets.Type.displayCutout())
        val metrics = runCatching {
            v.context.getSystemService(WindowManager::class.java)?.currentWindowMetrics
        }.getOrNull()
        val cutout: DisplayCutout = metrics?.windowInsets?.displayCutout
            ?: insets.displayCutout
            ?: return insets

        val bounds = metrics?.bounds
        val winW = v.width.takeIf { it > 0 } ?: bounds?.width() ?: 0
        val winH = v.height.takeIf { it > 0 } ?: bounds?.height() ?: 0

        var left = max(dispatched.left, cutout.safeInsetLeft)
        var top = max(dispatched.top, cutout.safeInsetTop)
        var right = max(dispatched.right, cutout.safeInsetRight)
        val bottom = max(dispatched.bottom, cutout.safeInsetBottom)

        val statusBars = insets.getInsets(WindowInsets.Type.statusBars())
        val captionBar = insets.getInsets(WindowInsets.Type.captionBar())
        val density = v.resources.displayMetrics.density
        val topBandPx = max(
            max(statusBars.top, captionBar.top),
            (84f * density).roundToInt(),
        )

        val topCornerRects = mutableListOf<Rect>()
        val otherRects = mutableListOf<Rect>()
        for (rect in cutout.boundingRects) {
            val inTopBand = rect.top <= topBandPx &&
                rect.bottom <= topBandPx &&
                (winH <= 0 || rect.height() < winH / 3)
            if (inTopBand) topCornerRects += rect else otherRects += rect
        }

        if (topCornerRects.isNotEmpty() && winW > 0) {
            var otherLeft = 0
            var otherRight = 0
            for (rect in otherRects) {
                if (rect.centerX() < winW / 2) {
                    otherLeft = max(otherLeft, rect.right)
                } else {
                    otherRight = max(otherRight, winW - rect.left)
                }
            }
            val waterfall = cutout.waterfallInsets
            left = max(otherLeft, waterfall.left)
            right = max(otherRight, waterfall.right)
            top = max(top, topCornerRects.maxOf { it.bottom })
        }

        val builder = WindowInsets.Builder(insets)
            .setInsets(WindowInsets.Type.displayCutout(), Insets.of(left, top, right, bottom))

        // 部分机型状态栏比角落摄像头更矮：让顶栏按状态栏避让时也落在摄像头正下方。
        if (topCornerRects.isNotEmpty() &&
            insets.isVisible(WindowInsets.Type.statusBars()) &&
            statusBars.top < top
        ) {
            builder.setInsets(
                WindowInsets.Type.statusBars(),
                Insets.of(statusBars.left, top, statusBars.right, statusBars.bottom),
            )
        }
        return builder.build()
    }
}

private object NormalizedCutoutRegistry {
    private val registrations = WeakHashMap<View, NormalizedCutoutRegistration>()

    fun acquire(view: View) {
        synchronized(registrations) {
            val registration = registrations.getOrPut(view) {
                NormalizedCutoutRegistration(view).also { it.install() }
            }
            registration.refCount += 1
        }
    }

    fun release(view: View) {
        synchronized(registrations) {
            val registration = registrations[view] ?: return
            registration.refCount -= 1
            if (registration.refCount <= 0) {
                registration.uninstall()
                registrations.remove(view)
            }
        }
    }
}
