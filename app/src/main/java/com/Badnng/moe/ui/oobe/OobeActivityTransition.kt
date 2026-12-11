/*
 * The HyperOS activity transition call and circular PixelCopy capture follow
 * HyperCeiler provision at commit 7266aaa0d698ad10795381c5bf23651c2e1719d0.
 * Copyright (C) 2023-2026 HyperCeiler Contributions
 * SPDX-License-Identifier: AGPL-3.0-only
 */
package com.Badnng.moe.ui.oobe

import android.app.Activity
import android.app.ActivityOptions
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import kotlin.math.min

internal object OobeActivityTransition {
    fun createLaunchOptions(
        activity: Activity,
        source: View,
        useHyperOsTransition: Boolean,
        hyperOsBlurEnabled: Boolean,
        isActiveLaunch: () -> Boolean = { true },
        shouldKeepSourceHidden: () -> Boolean,
        onLaunchStarted: () -> Unit = {},
        onReturnStarted: () -> Unit = {},
        onReturnFinished: () -> Unit = {},
        onReady: (options: Bundle?, usesHyperOsCallbacks: Boolean) -> Unit,
    ) {
        if (!useHyperOsTransition) {
            onReady(null, false)
            return
        }
        if (source.width <= 0 || source.height <= 0) {
            onReady(null, false)
            return
        }
        val handler = Handler(Looper.getMainLooper())
        val captureAndLaunch = Runnable {
            if (!isActiveLaunch() || activity.isFinishing || activity.isDestroyed) {
                onReady(null, false)
                return@Runnable
            }
            captureCircularBitmap(activity, source, handler) { bitmap ->
                val hyperOsOptions = if (bitmap != null) {
                    createHyperOsOptions(
                        source = source,
                        bitmap = bitmap,
                        handler = handler,
                        foregroundColor = if (hyperOsBlurEnabled) 0x00FFFFFF else 0x99000000.toInt(),
                        isActiveLaunch = isActiveLaunch,
                        shouldKeepSourceHidden = shouldKeepSourceHidden,
                        onLaunchStarted = onLaunchStarted,
                        onReturnStarted = onReturnStarted,
                        onReturnFinished = onReturnFinished,
                    )
                } else {
                    null
                }
                if (bitmap != null && hyperOsOptions == null && !bitmap.isRecycled) {
                    bitmap.recycle()
                }
                val options = hyperOsOptions ?: runCatching {
                    ActivityOptions.makeScaleUpAnimation(
                        source,
                        0,
                        0,
                        source.width,
                        source.height,
                    )
                }.getOrNull()
                onReady(options?.toBundle(), hyperOsOptions != null)
            }
        }
        if (source.isAttachedToWindow) {
            // 第一帧 postOnAnimation 在 Choreographer.CALLBACK_ANIMATION 阶段执行（早于 draw/提交），
            // 嵌套第二帧 postOnAnimation 才能确保清除按压遮罩后的干净帧已提交到窗口 Surface 再截取 PixelCopy，
            // 避免返回交接时浮层截图偏暗、切回真实按钮出现明暗闪烁。
            source.postOnAnimation {
                if (!isActiveLaunch() || activity.isFinishing || activity.isDestroyed) {
                    onReady(null, false)
                    return@postOnAnimation
                }
                if (source.isAttachedToWindow) {
                    source.postOnAnimation(captureAndLaunch)
                } else {
                    captureAndLaunch.run()
                }
            }
        } else {
            captureAndLaunch.run()
        }
    }

    private fun createHyperOsOptions(
        source: View,
        bitmap: Bitmap,
        handler: Handler,
        foregroundColor: Int,
        isActiveLaunch: () -> Boolean,
        shouldKeepSourceHidden: () -> Boolean,
        onLaunchStarted: () -> Unit,
        onReturnStarted: () -> Unit,
        onReturnFinished: () -> Unit,
    ): ActivityOptions? {
        val location = IntArray(2)
        source.getLocationInWindow(location)
        val sourceContainer = source.tag as? View ?: source
        val onExitStarted = Runnable {
            if (!isActiveLaunch()) return@Runnable
            if (shouldKeepSourceHidden()) {
                if (source.visibility != View.INVISIBLE) source.visibility = View.INVISIBLE
                if (sourceContainer.visibility != View.INVISIBLE) sourceContainer.visibility = View.INVISIBLE
                onLaunchStarted()
            }
        }
        val onExitFinished = Runnable {
            if (!isActiveLaunch()) return@Runnable
            // 进入转场结束时目标页仍在前台，保持隐藏以避免返回动画开始时出现双箭头叠加；
            // 若在返回欢迎页后才回调（如快速退出），则按状态决定是否保持隐藏。
            val visibility = if (shouldKeepSourceHidden()) View.INVISIBLE else View.VISIBLE
            if (source.visibility != visibility) source.visibility = visibility
            if (sourceContainer.visibility != visibility) sourceContainer.visibility = visibility
        }
        val onReenterStarted = Runnable {
            if (!isActiveLaunch()) return@Runnable
            if (shouldKeepSourceHidden()) {
                if (source.visibility != View.INVISIBLE) source.visibility = View.INVISIBLE
                if (sourceContainer.visibility != View.INVISIBLE) sourceContainer.visibility = View.INVISIBLE
            }
            onReturnStarted()
        }
        val onReenterFinished = Runnable {
            if (!isActiveLaunch()) return@Runnable
            onReturnFinished()
        }
        val commonParameterTypes = arrayOf<Class<*>>(
            View::class.java,
            Bitmap::class.java,
            Integer.TYPE,
            Integer.TYPE,
            Integer.TYPE,
            Integer.TYPE,
            java.lang.Float.TYPE,
            Handler::class.java,
            Runnable::class.java,
            Runnable::class.java,
            Runnable::class.java,
            Runnable::class.java,
        )
        val commonArguments = arrayOf<Any?>(
            source,
            bitmap,
            location[0],
            location[1],
            ((source.width - source.paddingLeft - source.paddingRight) / 2).coerceAtLeast(1),
            foregroundColor,
            1f,
            handler,
            onExitStarted,
            onExitFinished,
            onReenterStarted,
            onReenterFinished,
        )

        return invokeHiddenActivityOptions(
            methodName = "makeScaleUpDown",
            parameterTypes = commonParameterTypes + Integer.TYPE,
            arguments = commonArguments + ANIM_LAUNCH_ACTIVITY_FROM_ROUNDED_VIEW,
        ) ?: invokeHiddenActivityOptions(
            methodName = "makeScaleUpAnimationFromRoundedView",
            parameterTypes = commonParameterTypes,
            arguments = commonArguments,
        )
    }

    private fun invokeHiddenActivityOptions(
        methodName: String,
        parameterTypes: Array<Class<*>>,
        arguments: Array<out Any?>,
    ): ActivityOptions? = runCatching {
        ActivityOptions::class.java
            .getMethod(methodName, *parameterTypes)
            .apply { isAccessible = true }
            .invoke(null, *arguments) as? ActivityOptions
    }.getOrNull()

    private fun captureCircularBitmap(
        activity: Activity,
        source: View,
        handler: Handler,
        onReady: (Bitmap?) -> Unit,
    ) {
        val location = IntArray(2)
        source.getLocationInWindow(location)
        val width = source.width
        val height = source.height
        if (width <= 0 || height <= 0 || activity.isFinishing || activity.isDestroyed) {
            onReady(null)
            return
        }
        val bitmap = runCatching {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: run {
            onReady(null)
            return
        }
        val area = Rect(
            location[0],
            location[1],
            location[0] + width,
            location[1] + height,
        )
        runCatching {
            PixelCopy.request(
                activity.window,
                area,
                bitmap,
                { result ->
                    if (result == PixelCopy.SUCCESS) {
                        onReady(cropToCircle(bitmap))
                    } else {
                        bitmap.recycle()
                        onReady(null)
                    }
                },
                handler,
            )
        }.onFailure {
            bitmap.recycle()
            onReady(null)
        }
    }

    private fun cropToCircle(source: Bitmap): Bitmap {
        val size = min(source.width, source.height)
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val bounds = Rect(0, 0, size, size)
        canvas.drawARGB(0, 0, 0, 0)
        val radius = size / 2f
        canvas.drawCircle(radius, radius, radius, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(source, null, bounds, paint)
        paint.xfermode = null
        source.recycle()
        return output
    }

    private const val ANIM_LAUNCH_ACTIVITY_FROM_ROUNDED_VIEW = 102
}
