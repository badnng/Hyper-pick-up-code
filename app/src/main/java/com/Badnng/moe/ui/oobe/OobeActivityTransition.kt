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
        shouldKeepSourceHidden: () -> Boolean,
        onReady: (Bundle?) -> Unit,
    ) {
        if (!useHyperOsTransition) {
            onReady(null)
            return
        }
        if (source.width <= 0 || source.height <= 0) {
            onReady(null)
            return
        }
        val handler = Handler(Looper.getMainLooper())
        captureCircularBitmap(activity, source, handler) { bitmap ->
            val hyperOsOptions = if (bitmap != null) {
                createHyperOsOptions(
                    source = source,
                    bitmap = bitmap,
                    handler = handler,
                    foregroundColor = if (hyperOsBlurEnabled) 0x00FFFFFF else 0x99000000.toInt(),
                    shouldKeepSourceHidden = shouldKeepSourceHidden,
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
            onReady(options?.toBundle())
        }
    }

    private fun createHyperOsOptions(
        source: View,
        bitmap: Bitmap,
        handler: Handler,
        foregroundColor: Int,
        shouldKeepSourceHidden: () -> Boolean,
    ): ActivityOptions? {
        val location = IntArray(2)
        source.getLocationInWindow(location)
        val sourceContainer = source.tag as? View ?: source
        val onExitStarted = Runnable {
            if (shouldKeepSourceHidden()) {
                sourceContainer.visibility = View.INVISIBLE
            }
        }
        val onExitFinished = Runnable {
            // 进入转场结束时目标页仍在前台，保持隐藏以避免返回动画开始时出现双箭头叠加；
            // 若在返回欢迎页后才回调（如返回转场结束或快速退出），则恢复真实箭头可见性。
            val visibility = if (shouldKeepSourceHidden()) View.INVISIBLE else View.VISIBLE
            source.visibility = visibility
            sourceContainer.visibility = visibility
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
            null,
            onExitFinished,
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
