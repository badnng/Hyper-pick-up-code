package com.Badnng.moe.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.util.Log
import androidx.annotation.Keep
import androidx.collection.intSetOf
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.room.InvalidationTracker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.Badnng.moe.BuildConfig
import com.Badnng.moe.data.db.OrderDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * 进程内单调递增的“用户操作后立即刷新”版本号。
 *
 * 进程重启后计数归零，旧 Work 携带的版本必然不小于 0，因此不会把尚未渲染的提交误跳过，
 * 最坏只是多刷一次。计数器只在完整刷新成功后推进，失败时仍交给 Worker 重试。
 */
internal class WidgetRefreshGeneration {
    private val completed = AtomicLong(0L)

    fun current(): Long = completed.get()

    fun markCompleted(): Long = completed.incrementAndGet()

    /** 入队时捕获的版本之后已有更晚完成的立即刷新，这份 Work 的刷新就过期了。 */
    fun isSuperseded(scheduled: Long): Boolean = scheduled >= 0L && scheduled < completed.get()
}

/** 监听数据库提交而不是某个识别入口，覆盖服务、通知、手表以及备份恢复的直接 DAO 写入。 */
object OrderWidgetUpdates {
    private const val WORK_NAME = "order-widget-refresh"
    private const val PREVIEW_DESIGN_VERSION = 5
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val monitoringMutex = Mutex()
    private val previewMutex = Mutex()
    private var observer: InvalidationTracker.Observer? = null
    private var preferenceListener: SharedPreferences.OnSharedPreferenceChangeListener? = null
    private var configurationCallbacks: ComponentCallbacks? = null
    private var wallpaperReceiver: BroadcastReceiver? = null

    private val receivers = listOf(
        SquareOrderWidgetReceiver::class.java, WideOrderWidgetReceiver::class.java, TallOrderWidgetReceiver::class.java,
    )

    internal val refreshGeneration = WidgetRefreshGeneration()

    private fun widgetIds(context: Context): List<Int> {
        val manager = AppWidgetManager.getInstance(context)
        return receivers.flatMap { manager.getAppWidgetIds(ComponentName(context, it)).toList() }
    }

    fun start(context: Context, removedIds: Set<Int> = emptySet()) {
        val app = context.applicationContext
        scope.launch {
            try {
                monitoringMutex.withLock {
                    val present = widgetIds(app).any { it !in removedIds }
                    val settings = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
                    if (present && observer == null) {
                        observer = object : InvalidationTracker.Observer("orders", "order_groups") {
                            override fun onInvalidated(tables: Set<String>) = enqueue(app)
                        }.also { OrderDatabase.getDatabase(app).invalidationTracker.addObserver(it) }
                        preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                            if (key == null || key == "custom_brand_icons" || key in OrderWidgetAppearance.preferenceKeys) enqueue(app)
                        }.also(settings::registerOnSharedPreferenceChangeListener)
                        configurationCallbacks = object : ComponentCallbacks {
                            override fun onConfigurationChanged(newConfig: Configuration) = enqueue(app)
                            override fun onLowMemory() = Unit
                        }.also(app::registerComponentCallbacks)
                        wallpaperReceiver = object : BroadcastReceiver() {
                            override fun onReceive(context: Context, intent: Intent) = enqueue(app)
                        }.also {
                            app.registerReceiver(it, IntentFilter(Intent.ACTION_WALLPAPER_CHANGED), Context.RECEIVER_NOT_EXPORTED)
                        }
                        // 进程恢复时补偿上次被系统终止前未完成的刷新。
                        enqueue(app, replace = false)
                    } else if (!present && observer != null) {
                        observer?.let { OrderDatabase.getDatabase(app).invalidationTracker.removeObserver(it) }
                        preferenceListener?.let(settings::unregisterOnSharedPreferenceChangeListener)
                        configurationCallbacks?.let(app::unregisterComponentCallbacks)
                        wallpaperReceiver?.let(app::unregisterReceiver)
                        observer = null
                        preferenceListener = null
                        configurationCallbacks = null
                        wallpaperReceiver = null
                        WorkManager.getInstance(app).cancelUniqueWork(WORK_NAME)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w("OrderWidget", "Unable to monitor widget changes", error)
            }
        }
    }

    fun enqueue(context: Context, replace: Boolean = true) {
        if (widgetIds(context).isEmpty()) return
        // 在入队时固化版本：250ms 内如果用户已经触发过立即刷新，Worker 直接跳过这次重复渲染。
        val scheduledGeneration = refreshGeneration.current()
        // 把防抖放到持久化工作队列中，不依赖 Application 协程等待期间进程仍存活。
        val request = OneTimeWorkRequestBuilder<OrderWidgetRefreshWorker>()
            .setInitialDelay(250, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(OrderWidgetRefreshWorker.KEY_REFRESH_GENERATION to scheduledGeneration),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME, if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request,
        )
    }

    suspend fun refreshInstance(context: Context, id: Int) {
        val info = AppWidgetManager.getInstance(context).getAppWidgetInfo(id) ?: return
        val widget = when (info.provider.className) {
            SquareOrderWidgetReceiver::class.java.name -> SquareOrderWidget()
            WideOrderWidgetReceiver::class.java.name -> WideOrderWidget()
            TallOrderWidgetReceiver::class.java.name -> TallOrderWidget()
            else -> return
        }
        val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(id)
        updateAppWidgetState(context, glanceId) { state ->
            state[WidgetRevision] = (state[WidgetRevision] ?: 0L) + 1L
        }
        widget.update(context, glanceId)
    }

    /** 仅用于用户操作后的立即刷新；后台 Worker 请走 [refreshAllInBackground]，避免推进版本号。 */
    suspend fun refreshAll(context: Context) {
        refreshAllInstances(context)
        // 点击完成后的立即刷新已经读到本次提交，250ms 后的 Worker 可跳过旧版本，避免二次闪烁。
        refreshGeneration.markCompleted()
    }

    /**
     * Worker 专用：后台刷新可能在新的数据库提交之前就读完数据，不能推进版本号，
     * 否则另一个更晚的 Worker 会把真正未渲染的提交误判为已处理。
     */
    internal suspend fun refreshAllInBackground(context: Context) {
        refreshAllInstances(context)
    }

    private suspend fun refreshAllInstances(context: Context) {
        var failure: Exception? = null
        widgetIds(context).forEach { id ->
            try {
                refreshInstance(context, id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failure = error // 一个已删除/异常实例不能阻止其他实例刷新。
            }
        }
        // 任一实例失败都不推进版本，让 Worker 保留重试机会。
        failure?.let { throw it }
    }

    /** Android 15+ 系统预览。没有放置小组件时也在打开应用后生成，不额外常驻监听。 */
    fun publishPreviews(context: Context) {
        val app = context.applicationContext
        scope.launch {
            previewMutex.withLock {
                try {
                    val settings = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
                    val signature = "$PREVIEW_DESIGN_VERSION:${BuildConfig.VERSION_CODE}:" +
                        app.resources.configuration.uiMode + ":" +
                        OrderWidgetAppearance.preferenceKeys.sorted().joinToString { "${it}=${settings.all[it]}" }
                    val metadata = app.getSharedPreferences("order_widget_previews", Context.MODE_PRIVATE)
                    val installed = AppWidgetManager.getInstance(app).installedProviders.associateBy { it.provider }
                    val manager = GlanceAppWidgetManager(app)
                    receivers.forEach { receiver ->
                        val info = installed[ComponentName(app, receiver)] ?: return@forEach
                        if (metadata.getString(receiver.name, null) == signature &&
                            info.generatedPreviewCategories and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0) {
                            return@forEach
                        }
                        val result = manager.setWidgetPreviews(receiver.kotlin,
                            intSetOf(AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN))
                        if (result == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS) {
                            metadata.edit().putString(receiver.name, signature).apply()
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Log.w("OrderWidget", "Unable to publish widget previews", error)
                }
            }
        }
    }
}

@Keep
class OrderWidgetRefreshWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = try {
        val scheduledGeneration = inputData.getLong(KEY_REFRESH_GENERATION, -1L)
        if (!OrderWidgetUpdates.refreshGeneration.isSuperseded(scheduledGeneration)) {
            OrderWidgetUpdates.refreshAllInBackground(applicationContext)
        }
        // 跳过重复刷新时仍补一次预览签名检查，设计/版本变化不依赖订单刷新。
        OrderWidgetUpdates.publishPreviews(applicationContext)
        Result.success()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Log.w("OrderWidget", "Unable to refresh widgets", error)
        if (runAttemptCount < 3) Result.retry() else Result.failure()
    }

    internal companion object {
        const val KEY_REFRESH_GENERATION = "refresh_generation"
    }
}
