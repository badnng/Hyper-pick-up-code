package com.Badnng.moe.data.db

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 为真机 Macrobenchmark 准备可重复的数据集。普通测试运行不执行任何写操作：
 * -P android.testInstrumentationRunnerArguments.benchmarkFixtureAction=seed
 * -P android.testInstrumentationRunnerArguments.benchmarkFixtureAction=cleanup
 */
@RunWith(AndroidJUnit4::class)
class BenchmarkDataFixtureTest {
    @Test
    fun manageBenchmarkFixture() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        when (InstrumentationRegistry.getArguments().getString("benchmarkFixtureAction")) {
            "seed" -> BenchmarkDataFixture.seed(instrumentation.targetContext)
            "cleanup" -> BenchmarkDataFixture.cleanup(instrumentation.targetContext)
        }
    }
}

private object BenchmarkDataFixture {
    private const val ORDER_ID_PREFIX = "compose-benchmark-order-"
    private const val GROUP_ID_BASE = 9_000_000L
    // 订单主键使用两段互不重叠的显式区间：独立订单 0..119、组成员 1000..1047。
    // 任何情况下都不能让两段重叠，否则 @Insert(ABORT) 会抛
    // UNIQUE constraint failed: orders.id。
    private const val STANDALONE_ORDER_ID_BASE = 0
    private const val GROUP_MEMBER_ORDER_ID_BASE = 1_000
    private const val STANDALONE_ORDER_COUNT = 120
    private const val GROUP_COUNT = 12
    private const val ORDERS_PER_GROUP = 4
    private const val BASE_CREATED_AT = 1_700_000_000_000L
    private const val BENCHMARK_SOURCE_PACKAGE = "com.Badnng.moe.baselineprofile"
    private const val PREFS_NAME = "settings"
    private const val PREF_AUTO_GROUP_ENABLED = "auto_group_enabled"
    private const val PREF_ONBOARDING_COMPLETED = "onboarding_completed"
    private const val PREF_SHOW_ONBOARDING_ON_NEXT_LAUNCH = "show_onboarding_on_next_launch"

    fun seed(context: Context) = runBlocking {
        require(GROUP_MEMBER_ORDER_ID_BASE >= STANDALONE_ORDER_ID_BASE + STANDALONE_ORDER_COUNT) {
            "独立订单与组成员的 ID 区间重叠"
        }
        // 先只清理上一次写入的种子区间，绝不触碰用户订单。
        cleanup(context)
        // 固定测试环境：关闭自动分组，并把 OOBE 记为已完成，避免冷启动落到欢迎页。
        // 用 commit 保证测试结束前写入磁盘，随后的 Macrobenchmark 冷启动能立即读到。
        val prefsWritten = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PREF_AUTO_GROUP_ENABLED, false)
            .putBoolean(PREF_ONBOARDING_COMPLETED, true)
            .putBoolean(PREF_SHOW_ONBOARDING_ON_NEXT_LAUNCH, false)
            .commit()
        check(prefsWritten) { "基准偏好写入失败" }

        val screenshotPaths = createScreenshots(context)
        val database = OrderDatabase.getDatabase(context)
        val orderDao = database.orderDao()
        val groupDao = database.orderGroupDao()

        repeat(STANDALONE_ORDER_COUNT) { index ->
            // REPLACE 只可能命中种子命名空间内、由 cleanup 本应删掉的旧行，
            // 因此重跑 seed 幂等，同时不会覆盖任何用户订单。
            orderDao.insertOrReplace(
                benchmarkOrder(
                    idIndex = STANDALONE_ORDER_ID_BASE + index,
                    contentIndex = index,
                    screenshotPath = screenshotPaths[index % screenshotPaths.size],
                ),
            )
        }

        repeat(GROUP_COUNT) { groupIndex ->
            val groupId = GROUP_ID_BASE + groupIndex
            val groupOrderType = if (groupIndex % 2 == 0) "餐食" else "快递"
            val groupScreenshotPaths = List(ORDERS_PER_GROUP) { orderIndex ->
                screenshotPaths[(groupIndex + orderIndex) % screenshotPaths.size]
            }
            // 只可能删除种子分组区间内的旧行，保证 seed 重跑不撞主键。
            groupDao.getGroupById(groupId)?.let { groupDao.deleteGroup(it) }
            groupDao.insertGroup(
                OrderGroup(
                    id = groupId,
                    name = "性能基线分组 ${groupIndex + 1}",
                    orderType = groupOrderType,
                    brandName = "性能品牌 ${groupIndex % 4 + 1}",
                    screenshotPath = groupScreenshotPaths.first(),
                    sourceApp = "Compose Benchmark",
                    sourcePackage = BENCHMARK_SOURCE_PACKAGE,
                    recognizedText = "固定基线分组 $groupIndex",
                    createdAt = BASE_CREATED_AT + 200_000L + groupIndex * 1_000L,
                    orderCount = ORDERS_PER_GROUP,
                    screenshotPathsJson = JSONArray(groupScreenshotPaths).toString(),
                ),
            )
            repeat(ORDERS_PER_GROUP) { orderIndex ->
                val contentIndex = groupIndex * ORDERS_PER_GROUP + orderIndex
                orderDao.insertOrReplace(
                    benchmarkOrder(
                        idIndex = GROUP_MEMBER_ORDER_ID_BASE + contentIndex,
                        contentIndex = contentIndex,
                        screenshotPath = groupScreenshotPaths[orderIndex],
                        groupId = groupId,
                        orderType = groupOrderType,
                    ),
                )
            }
        }
        Unit
    }

    fun cleanup(context: Context): Unit = runBlocking {
        val database = OrderDatabase.getDatabase(context)
        val orderDao = database.orderDao()
        orderDao.getAllOrdersList()
            .filter { it.id.startsWith(ORDER_ID_PREFIX) }
            .forEach { orderDao.delete(it) }
        val groupDao = database.orderGroupDao()
        groupDao.getAllGroupsList()
            .filter {
                it.sourcePackage == BENCHMARK_SOURCE_PACKAGE &&
                    it.id >= GROUP_ID_BASE &&
                    it.id < GROUP_ID_BASE + GROUP_COUNT
            }
            .forEach { groupDao.deleteGroup(it) }
        context.getFileStreamPath("compose-benchmark")?.deleteRecursively()
        Unit
    }

    private fun benchmarkOrder(
        idIndex: Int,
        contentIndex: Int,
        screenshotPath: String,
        groupId: Long? = null,
        orderType: String = if (contentIndex % 2 == 0) "餐食" else "快递",
    ): OrderEntity {
        val code = "B${contentIndex.toString().padStart(4, '0')}"
        return OrderEntity(
            id = "$ORDER_ID_PREFIX$idIndex",
            takeoutCode = code,
            qrCodeData = "hypernote://benchmark/$contentIndex",
            screenshotPath = screenshotPath,
            recognizedText = "性能基线订单 $contentIndex 取餐码 $code",
            isCompleted = false,
            createdAt = BASE_CREATED_AT + contentIndex * 1_000L,
            orderType = orderType,
            brandName = "性能品牌 ${contentIndex % 8 + 1}",
            sourceApp = "Compose Benchmark",
            sourcePackage = BENCHMARK_SOURCE_PACKAGE,
            fullText = "固定测试数据 $contentIndex",
            pickupLocation = "基线门店 ${contentIndex % 12 + 1}",
            groupId = groupId,
        )
    }

    private fun createScreenshots(context: Context): List<String> {
        val directory = File(context.filesDir, "compose-benchmark").apply { mkdirs() }
        return List(4) { index ->
            val file = File(directory, "screenshot-$index.png")
            val bitmap = Bitmap.createBitmap(720, 1280, Bitmap.Config.RGB_565)
            val canvas = Canvas(bitmap)
            canvas.drawColor(if (index % 2 == 0) Color.WHITE else Color.rgb(245, 247, 250))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(32 + index * 20, 48, 64)
                textSize = 42f
            }
            canvas.drawText("Hyper Note Benchmark ${index + 1}", 48f, 96f, paint)
            paint.textSize = 30f
            repeat(18) { line ->
                canvas.drawText("固定订单内容 ${line + 1}  ·  B${(index * 100 + line).toString().padStart(4, '0')}", 48f, 180f + line * 54f, paint)
            }
            file.outputStream().buffered().use { output ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
            }
            bitmap.recycle()
            file.absolutePath
        }
    }
}
