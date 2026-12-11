package com.Badnng.moe.helper

import android.content.Context
import android.util.Log
import com.Badnng.moe.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.io.PrintWriter
import java.io.RandomAccessFile
import java.io.StringWriter
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val LOG_IO_BUFFER_SIZE = 8192

/**
 * 计算 [text] 按 UTF-8 编码后的字节数，不创建临时 ByteArray。
 * 与 JVM/Android 的 UTF-8 编码器保持一致：孤立代理项按替换字符（1 字节）计。
 */
internal fun utf8ByteLength(text: String): Long {
    var bytes = 0L
    var index = 0
    while (index < text.length) {
        val code = text[index].code
        when {
            code < 0x80 -> bytes += 1
            code < 0x800 -> bytes += 2
            code in 0xD800..0xDBFF -> {
                val next = if (index + 1 < text.length) text[index + 1].code else -1
                if (next in 0xDC00..0xDFFF) {
                    bytes += 4
                    index++
                } else {
                    bytes += 1
                }
            }
            code in 0xDC00..0xDFFF -> bytes += 1
            else -> bytes += 3
        }
        index++
    }
    return bytes
}

/**
 * 从 `logcat -v time` 行中提取 tag，格式为
 * `MM-DD HH:MM:SS.mmm PID TID LEVEL TAG: message`。
 *
 * 逐字符扫描前缀，允许列之间出现任意数量的空格（便于对齐），不创建 split 列表。
 * 不是 logcat 行时返回 null。
 */
internal fun extractLogcatTag(line: String): String? {
    val length = line.length
    var index = 0
    var token = 0
    while (token < 5) {
        while (index < length && line[index] == ' ') index++
        val tokenStart = index
        while (index < length && line[index] != ' ') index++
        if (tokenStart == index) return null
        token++
    }
    while (index < length && line[index] == ' ') index++
    if (index >= length) return null

    val tagStart = index
    val colon = line.indexOf(':', tagStart)
    if (colon < 0) return null
    var tagEnd = colon
    while (tagEnd > tagStart && line[tagEnd - 1] == ' ') tagEnd--
    if (tagEnd == tagStart) return null
    return line.substring(tagStart, tagEnd)
}

/**
 * 保留 [file] 末尾约 [keepBytes] 字节，且从完整行边界开始，返回截断后的实际字节数。
 * 使用流式复制，避免把整个日志文件读入 List<String>；找不到行边界时保留原始尾部。
 */
internal fun trimLogFileToTailBytes(file: File, keepBytes: Long): Long {
    if (!file.isFile) return 0L
    val fileLength = file.length()
    if (fileLength <= keepBytes) return fileLength
    if (keepBytes <= 0L) {
        FileOutputStream(file, false).use { }
        return 0L
    }

    val tailStart = fileLength - keepBytes
    var copyStart = tailStart
    RandomAccessFile(file, "r").use { raf ->
        raf.seek(tailStart)
        val startsAtLineBoundary = if (tailStart == 0L) {
            true
        } else {
            raf.seek(tailStart - 1)
            raf.read() == '\n'.code
        }
        if (!startsAtLineBoundary) {
            raf.seek(tailStart)
            while (true) {
                val next = raf.read()
                if (next == -1) break
                if (next == '\n'.code) {
                    copyStart = raf.filePointer
                    break
                }
            }
        }
    }
    // 尾部没有换行时 copyStart 会落到 EOF；此时退化为保留原始尾部，避免把日志清空。
    if (copyStart >= fileLength) copyStart = tailStart

    val parent = file.absoluteFile.parentFile ?: return fileLength
    val temp = File.createTempFile("${file.name}.", ".trim", parent)
    try {
        RandomAccessFile(file, "r").use { input ->
            input.seek(copyStart)
            temp.outputStream().buffered(LOG_IO_BUFFER_SIZE).use { output ->
                val buffer = ByteArray(LOG_IO_BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                }
            }
        }
        Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        return file.length()
    } finally {
        if (temp.exists()) temp.delete()
    }
}

object AppLogger {

    private const val TAG = "AppLogger"
    private const val LOG_DIR = "logs"
    private const val RETENTION_DAYS = 3
    private const val MAX_APP_LOG_SIZE = 6L * 1024 * 1024 // 6MB
    private const val APP_LOG_TRIM_BYTES = 4L * 1024 * 1024 // 截断后保留约 4MB
    private const val DATE_CHECK_INTERVAL_MS = 30_000L
    private const val FLUSH_INTERVAL_MS = 3_000L

    // 识别相关 tag，匹配的行写入 recognition.log
    private val RECOGNITION_TAGS = setOf(
        "ExpressExtract", "ProcessTextActivity", "ProcessTextRecognition",
        "RecognitionMonitor", "ShareReceiver", "ShareRecognition",
        "SmsRecognition", "PaddleOcrHelper",
        "PickupTwoPassEngine", "PickupWordRuleRepo",
        // 在线识别请求与模型目录状态，便于排查「模型列表为空/获取失败」。
        "OnlineRecognition", "OnlineRecognitionModels",
    )
    // 更新相关 tag，匹配的行写入 update.log
    private val UPDATE_TAGS = setOf(
        "UpdateCheck", "RuleEngine", "RuleModels",
        "RuleOnlineUpdater", "RuleRepository", "RulesScreen"
    )

    /**
     * 所有 writer 及其字节计数只在持有 [writeLock] 时访问，
     * logcat 读取线程、周期 flush 线程、日期切换与清理路径因此互斥。
     */
    private val writeLock = Any()

    private var crashWriter: BufferedWriter? = null
    private var appWriter: BufferedWriter? = null
    private var recognitionWriter: BufferedWriter? = null
    private var updateWriter: BufferedWriter? = null
    private var appLogFile: File? = null
    private var appLogBytes = 0L
    private var logcatWritersDate: String? = null

    @Volatile
    private var currentDate: String = ""

    @Volatile
    private var logsDir: File? = null

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var flusherJob: Job? = null

    @Volatile
    private var logcatProcess: Process? = null

    @Volatile
    private var logcatCaptureJob: Job? = null
    private val logcatLifecycleMutex = Mutex()

    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val fileNameFormat = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.getDefault())

    // ==================== 初始化 ====================

    fun init(context: Context) {
        logsDir = File(context.filesDir, LOG_DIR).apply { mkdirs() }
        synchronized(writeLock) {
            currentDate = formatDate()
            openWritersLocked()
        }
        ensurePeriodicFlush()

        // 延迟 5 秒后执行清理和压缩，避免启动时 IO 阻塞
        scope.launch {
            delay(5000)
            cleanupOldLogs(context)
            compressPreviousDayLogs(context)
        }

        // 设置崩溃处理器
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                crash(throwable, thread.name)
            } catch (_: Throwable) {
            } finally {
                try {
                    flush()
                } catch (_: Throwable) {
                }
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }

        app("AppLogger initialized, date=$currentDate")

        // 启动 logcat 捕获，记录全部系统日志
        startLogcatCapture()
    }

    // ==================== Logcat 捕获 ====================

    private fun startLogcatCapture() {
        // 评测变体彻底关闭常驻日志管道，避免污染 Macrobenchmark / Perfetto 基线。
        if (!BuildConfig.ENABLE_LOGCAT_CAPTURE) return
        logcatCaptureJob = scope.launch {
            var process: Process? = null
            try {
                Runtime.getRuntime().exec(arrayOf("logcat", "-c")).waitFor()
                if (!isActive) return@launch

                val logcat = Runtime.getRuntime().exec(
                    arrayOf("logcat", "-v", "time")
                )
                process = logcat
                logcatProcess = logcat
                if (!isActive) return@launch

                BufferedReader(InputStreamReader(logcat.inputStream), LOG_IO_BUFFER_SIZE).use { reader ->
                    synchronized(writeLock) {
                        openLogcatWritersLocked()
                    }

                    var lastDateCheck = System.currentTimeMillis()
                    while (true) {
                        val line = reader.readLine() ?: break
                        val now = System.currentTimeMillis()
                        synchronized(writeLock) {
                            // 每 30 秒检查一次日期切换
                            if (now - lastDateCheck >= DATE_CHECK_INTERVAL_MS) {
                                lastDateCheck = now
                                val today = formatDate(now)
                                if (today != currentDate) {
                                    switchDayLocked(today)
                                }
                            }
                            writeLogcatLineLocked(line)
                        }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    Log.e(TAG, "logcat capture failed", e)
                }
            } finally {
                if (logcatProcess === process) {
                    logcatProcess = null
                }
                process?.destroy()
                synchronized(writeLock) {
                    closeLogcatWritersLocked()
                }
            }
        }
    }

    private fun writeLogcatLineLocked(line: String) {
        appWriter?.let { writer ->
            writer.write(line)
            writer.write("\n")
            // 打开文件时读一次 length()，之后完全依赖内存累加，避免逐行 stat。
            appLogBytes += utf8ByteLength(line) + 1L
        }

        val tag = extractLogcatTag(line)
        if (tag != null) {
            if (tag in RECOGNITION_TAGS) {
                recognitionWriter?.let {
                    it.write(line)
                    it.write("\n")
                }
            }
            if (tag in UPDATE_TAGS) {
                updateWriter?.let {
                    it.write(line)
                    it.write("\n")
                }
            }
        }

        if (appWriter != null && appLogBytes > MAX_APP_LOG_SIZE) {
            truncateAppLogLocked()
        }
    }

    private fun truncateAppLogLocked() {
        val file = appLogFile ?: return
        // 先关闭 app.log 的 writer，确保统计与实际文件一致后再流式截断。
        quietClose(appWriter)
        appWriter = null

        val keptBytes = try {
            trimLogFileToTailBytes(file, APP_LOG_TRIM_BYTES)
        } catch (e: Exception) {
            Log.e(TAG, "truncate app.log failed", e)
            runCatching { file.length() }.getOrDefault(0L)
        }

        try {
            appWriter = getWriter(file)
            appLogBytes = keptBytes
        } catch (e: Exception) {
            Log.e(TAG, "reopen app.log failed", e)
            appLogBytes = keptBytes
        }
    }

    // ==================== 日志方法（保留接口兼容，实际由 logcat 捕获写入） ====================

    fun recognition(message: String) {
        checkDateSwitch()
    }

    fun app(message: String) {
        checkDateSwitch()
    }

    fun update(message: String) {
        checkDateSwitch()
    }

    fun service(message: String) {
        checkDateSwitch()
    }

    fun crash(throwable: Throwable, tag: String = "") {
        try {
            checkDateSwitch()
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            val trace = sw.toString()
            val header = if (tag.isNotEmpty()) "[$tag] ${throwable.message}" else throwable.message ?: "Unknown crash"
            synchronized(writeLock) {
                writeLogLocked(crashWriter, "CRASH", "$header\n$trace")
                // 崩溃现场把 app/recognition/update 的缓冲也落盘，避免最多 3 秒日志丢失。
                flushAllLocked()
            }
        } catch (_: Throwable) {
        } finally {
            try {
                flush()
            } catch (_: Throwable) {
            }
        }
    }

    // ==================== 内部写入 ====================

    private fun writeLogLocked(writer: BufferedWriter?, level: String, message: String) {
        try {
            val time = formatTime()
            writer?.apply {
                write("[$time] [$level] $message\n")
                flush()
            }
        } catch (e: Exception) {
            Log.e(TAG, "writeLog failed: $level", e)
        }
    }

    private fun checkDateSwitch() {
        try {
            val today = formatDate()
            if (today == currentDate) return
            synchronized(writeLock) {
                if (today != currentDate) {
                    switchDayLocked(today)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "checkDateSwitch failed", e)
        }
    }

    private fun switchDayLocked(today: String) {
        val logcatActive = logcatWritersDate != null
        closeAllWritersLocked()
        currentDate = today
        openWritersLocked()
        if (logcatActive) {
            openLogcatWritersLocked()
            Log.d(TAG, "logcat date switched to $today")
        }
    }

    private fun openWritersLocked() {
        val dir = logDirectoryLocked(currentDate)
        // recognition.log 和 update.log 由 logcat 捕获线程按 tag 分流写入
        // crash.log 仍由 crash() 方法直接写入
        crashWriter = getWriter(File(dir, "crash.log"))
    }

    private fun openLogcatWritersLocked() {
        val dir = logDirectoryLocked(currentDate)
        val appFile = File(dir, "app.log")
        // 先全部打开成功再发布字段，避免部分失败后留下“半开”的 writer 状态。
        val nextAppWriter = getWriter(appFile)
        val nextRecognitionWriter = try {
            getWriter(File(dir, "recognition.log"))
        } catch (e: Exception) {
            quietClose(nextAppWriter)
            throw e
        }
        val nextUpdateWriter = try {
            getWriter(File(dir, "update.log"))
        } catch (e: Exception) {
            quietClose(nextAppWriter)
            quietClose(nextRecognitionWriter)
            throw e
        }

        appLogFile = appFile
        // 仅在打开/切换文件时 stat 一次，运行期由 appLogBytes 累加。
        appLogBytes = if (appFile.exists()) appFile.length() else 0L
        appWriter = nextAppWriter
        recognitionWriter = nextRecognitionWriter
        updateWriter = nextUpdateWriter
        logcatWritersDate = currentDate
    }

    private fun logDirectoryLocked(day: String): File {
        return File(logsDir, day).apply { mkdirs() }
    }

    private fun getWriter(file: File): BufferedWriter {
        // 显式 UTF-8 与 utf8ByteLength 的计数口径保持一致。
        return BufferedWriter(
            OutputStreamWriter(FileOutputStream(file, true), Charsets.UTF_8),
            LOG_IO_BUFFER_SIZE,
        )
    }

    private fun closeLogcatWritersLocked() {
        quietClose(appWriter)
        quietClose(recognitionWriter)
        quietClose(updateWriter)
        appWriter = null
        recognitionWriter = null
        updateWriter = null
        appLogFile = null
        appLogBytes = 0L
        logcatWritersDate = null
    }

    private fun closeAllWritersLocked() {
        closeLogcatWritersLocked()
        quietClose(crashWriter)
        crashWriter = null
    }

    private fun quietClose(writer: BufferedWriter?) {
        try {
            writer?.close()
        } catch (_: Exception) {
        }
    }

    private fun quietFlush(writer: BufferedWriter?) {
        try {
            writer?.flush()
        } catch (_: Exception) {
        }
    }

    private fun flushAllLocked() {
        quietFlush(crashWriter)
        quietFlush(appWriter)
        quietFlush(recognitionWriter)
        quietFlush(updateWriter)
    }

    private fun ensurePeriodicFlush() {
        if (flusherJob?.isActive == true) return
        flusherJob = scope.launch {
            while (isActive) {
                delay(FLUSH_INTERVAL_MS)
                synchronized(writeLock) {
                    flushAllLocked()
                }
            }
        }
    }

    private fun formatDate(now: Long = System.currentTimeMillis()): String {
        return synchronized(dateFormat) { dateFormat.format(Date(now)) }
    }

    private fun formatTime(): String {
        return synchronized(timeFormat) { timeFormat.format(Date()) }
    }

    private fun formatLogFileName(): String {
        return synchronized(fileNameFormat) { fileNameFormat.format(Date()) }
    }

    // ==================== 压缩 ====================

    fun flush() {
        synchronized(writeLock) {
            flushAllLocked()
        }
    }

    fun compressTodayLogs(context: Context): File? {
        flush()
        val todayDir = File(logsDir, formatDate())
        if (!todayDir.exists() || !todayDir.isDirectory) return null

        val logFiles = todayDir.listFiles { f -> f.extension == "log" && f.length() > 0 }
        if (logFiles.isNullOrEmpty()) return null

        val zipName = "${formatLogFileName()}-com.Badnng.moe-Log.zip"
        val zipFile = File(logsDir, zipName)

        return try {
            ZipOutputStream(zipFile.outputStream()).use { zos ->
                zos.setLevel(Deflater.BEST_COMPRESSION)
                for (file in logFiles) {
                    val entry = ZipEntry(file.name)
                    zos.putNextEntry(entry)
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
            // 压缩成功后删除原目录
            todayDir.deleteRecursively()
            zipFile
        } catch (e: Exception) {
            Log.e(TAG, "compressTodayLogs failed", e)
            zipFile.delete()
            null
        }
    }

    private fun compressPreviousDayLogs(context: Context) {
        val today = formatDate()
        val dirs = logsDir?.listFiles { f -> f.isDirectory && f.name != today } ?: return

        for (dir in dirs) {
            val logFiles = dir.listFiles { f -> f.extension == "log" && f.length() > 0 } ?: continue
            if (logFiles.isEmpty()) continue

            val zipName = "${dir.name}-${formatLogFileName()}-com.Badnng.moe-Log.zip"
            val zipFile = File(logsDir, zipName)

            try {
                ZipOutputStream(zipFile.outputStream()).use { zos ->
                    zos.setLevel(Deflater.BEST_COMPRESSION)
                    for (file in logFiles) {
                        val entry = ZipEntry(file.name)
                        zos.putNextEntry(entry)
                        file.inputStream().use { it.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
                dir.deleteRecursively()
            } catch (e: Exception) {
                Log.e(TAG, "compressPreviousDayLogs failed for ${dir.name}", e)
                zipFile.delete()
            }
        }
    }

    // ==================== 清理 ====================

    suspend fun clearLogs(context: Context): Boolean = withContext(Dispatchers.IO + NonCancellable) {
        logcatLifecycleMutex.withLock {
            val directory = File(context.filesDir, LOG_DIR)
            try {
                logcatProcess?.destroy()
                logcatCaptureJob?.cancelAndJoin()
                logcatCaptureJob = null
                logcatProcess = null
                synchronized(writeLock) {
                    closeAllWritersLocked()
                }

                val cleared = !directory.exists() || directory.deleteRecursively()
                logsDir = directory.apply { mkdirs() }
                synchronized(writeLock) {
                    currentDate = formatDate()
                    openWritersLocked()
                }
                startLogcatCapture()
                cleared
            } catch (e: Exception) {
                Log.e(TAG, "clearLogs failed", e)
                logsDir = directory.apply { mkdirs() }
                synchronized(writeLock) {
                    currentDate = formatDate()
                    closeAllWritersLocked()
                    openWritersLocked()
                }
                if (logcatCaptureJob?.isActive != true) startLogcatCapture()
                false
            }
        }
    }

    fun cleanupOldLogs(context: Context) {
        val cutoff = System.currentTimeMillis() - RETENTION_DAYS * 24L * 60 * 60 * 1000
        val files = logsDir?.listFiles() ?: return

        for (file in files) {
            if (file.lastModified() < cutoff) {
                file.deleteRecursively()
            }
        }
    }

    // ==================== 导出 ====================

    fun getTodayLogFiles(context: Context): List<File> {
        // 周期 flush 最多延迟 3 秒；导出前同步刷盘，保证用户拿到完整当天日志。
        flush()
        val today = formatDate()
        val dir = File(logsDir, today)
        if (!dir.exists()) return emptyList()
        return dir.listFiles { f -> f.extension == "log" && f.length() > 0 }?.toList() ?: emptyList()
    }

    fun getExportableFiles(context: Context): List<File> {
        flush()
        val files = mutableListOf<File>()

        // 当天日志目录
        val todayDir = File(logsDir, formatDate())
        if (todayDir.exists()) {
            todayDir.listFiles { f -> f.extension == "log" && f.length() > 0 }?.let { files.addAll(it) }
        }

        // 之前的压缩包
        logsDir?.listFiles { f -> f.extension == "zip" }?.let { files.addAll(it) }

        return files
    }
}
