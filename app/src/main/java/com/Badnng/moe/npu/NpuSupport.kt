package com.Badnng.moe.npu

import android.content.Context
import android.os.Build
import android.system.Os
import android.util.Log
import java.io.File
import java.util.Locale

/**
 * NPU 可用性状态码。UI 据此决定开关是否可点,以及用什么文案解释原因。
 */
enum class NpuStatusCode {
    /** 可以启用 NPU。 */
    AVAILABLE,

    /** 不是高通骁龙平台。 */
    NOT_QUALCOMM,

    /** 是高通平台,但不在骁龙 8 系移动平台白名单内。 */
    SOC_NOT_WHITELISTED,

    /** 无法识别 SoC 型号(ROM 屏蔽了型号信息)。 */
    SOC_UNKNOWN,

    /** 设备 ABI 不含 arm64-v8a,QNN 运行时无法加载。 */
    ABI_UNSUPPORTED,

    /** QNN 运行时未下载到应用私有目录。 */
    RUNTIME_NOT_DOWNLOADED,

    /** 缺少本机所需 HTP 架构的运行时库。 */
    HTP_ARCH_LIB_MISSING,

    /** 缺少 det 模型文件(det_ctx.onnx)。 */
    MODEL_NOT_FOUND,
}

/**
 * 一次 NPU 能力探测的结果。
 *
 * @param status      机器可读状态
 * @param message     面向用户的中文提示
 * @param detail      诊断细节(SoC 型号、架构、缺失的文件等),用于日志和开发者面板
 * @param socModel    识别到的 SoC 型号,例如 SM8650
 * @param socName     对应的市场名称,例如「骁龙 8 Gen 3」
 * @param htpArch     需要的 Hexagon HTP 架构号,例如 75
 */
data class NpuCapability(
    val status: NpuStatusCode,
    val message: String,
    val detail: String,
    val socModel: String?,
    val socName: String?,
    val htpArch: Int?,
) {
    val supported: Boolean get() = status == NpuStatusCode.AVAILABLE

    companion object {
        internal fun of(
            status: NpuStatusCode,
            message: String,
            detail: String = "",
            socModel: String? = null,
            socName: String? = null,
            htpArch: Int? = null,
        ) = NpuCapability(status, message, detail, socModel, socName, htpArch)
    }
}

/**
 * 骁龙 8 系移动平台 → Hexagon HTP 架构的白名单条目。
 *
 * HTP 架构号必须与 qnn-runtime 实际提供的 `libQnnHtpV{arch}Stub.so` 对应,
 * 否则设备上无法启动 HTP 后端。
 */
internal data class SnapdragonEntry(
    /** SoC 型号,匹配时忽略大小写与后缀(如 -AB / P)。 */
    val socModels: List<String>,
    /** `ro.board.platform` 平台代号。 */
    val platformCodenames: List<String>,
    /** 市场名称,仅用于提示文案。 */
    val marketingName: String,
    /** Hexagon HTP 架构号。 */
    val htpArch: Int,
)

internal class NpuDeviceIdentity(
    val socModel: String?,
    val platform: String?,
    val socManufacturer: String?,
    val hardware: String?,
    val board: String?,
) {
    private val declaredVendor = socManufacturer?.trim()
        ?.takeUnless { it.isEmpty() || it.equals("unknown", ignoreCase = true) }

    val isQualcomm = declaredVendor?.let(::isQualcommName)
        ?: listOf(hardware, board, platform).any(::isQualcommName)

    val supportedSoc: SnapdragonEntry?
        get() = if (isQualcomm) NpuSupport.matchWhitelist(socModel, platform) else null

    private fun isQualcommName(value: String?): Boolean {
        val name = value?.trim().orEmpty()
        return name.equals("qti", ignoreCase = true) ||
            name.contains("qcom", ignoreCase = true) || name.contains("qualcomm", ignoreCase = true)
    }
}

/**
 * 高通 Hexagon NPU(QNN HTP 后端)可用性探测。
 *
 * 设计原则:**任何一项不满足就明确拒绝**,不允许"看起来能开但实际跑不起来"的状态。
 * 依次检查:平台厂商 → SoC 白名单 → ABI → QNN 运行时是否已下载 → 本机 HTP 架构库是否存在
 * → det 模型文件是否存在。
 *
 * 白名单只覆盖骁龙 8 系移动平台(865/870/888/8 Gen 1/8+ Gen 1/8 Gen 2/8 Gen 3/
 * 8s Gen 3/8 Elite/8s Gen 4/8 Gen 5/8 Elite Gen 5/8 Elite Gen 6/8 Elite Extreme Gen 6)。
 * 7 系、6 系、4 系、XR、车机、X Elite 等
 * 一律视为不支持,即使它们同样带有 Hexagon NPU。
 */
object NpuSupport {

    internal const val HTP_V85 = 85
    private val QUALCOMM_SOC_NUMBER = Regex("^(?:SM|MSM|SDM|SDA|QCS|QCM|QRB|SC|SA|SXR)\\d+")

    /** 白名单表。注意同一 HTP 架构会对应多个 SoC 型号。 */
    private val WHITELIST: List<SnapdragonEntry> = listOf(
        SnapdragonEntry(
            socModels = listOf("SM8250", "SM8250-AB", "SM8250-AC"),
            platformCodenames = listOf("kona"),
            marketingName = "骁龙 865 / 865+ / 870",
            htpArch = 68,
        ),
        SnapdragonEntry(
            socModels = listOf("SM8350", "SM8350-AB", "SM8350-AC"),
            platformCodenames = listOf("lahaina"),
            marketingName = "骁龙 888 / 888+",
            htpArch = 68,
        ),
        SnapdragonEntry(
            socModels = listOf("SM8450"),
            platformCodenames = listOf("taro"),
            marketingName = "骁龙 8 Gen 1",
            htpArch = 69,
        ),
        SnapdragonEntry(
            socModels = listOf("SM8475", "SM8475-AB"),
            platformCodenames = listOf("cape"),
            marketingName = "骁龙 8+ Gen 1",
            htpArch = 69,
        ),
        SnapdragonEntry(
            socModels = listOf("SM8550", "SM8550-AB", "SM8550-AC"),
            platformCodenames = listOf("kalama"),
            marketingName = "骁龙 8 Gen 2",
            htpArch = 73,
        ),
        SnapdragonEntry(
            socModels = listOf("SM8650", "SM8650-AB", "SM8650-AC"),
            platformCodenames = listOf("pineapple"),
            marketingName = "骁龙 8 Gen 3",
            htpArch = 75,
        ),
        SnapdragonEntry(
            socModels = listOf("SM8635"),
            platformCodenames = emptyList(),
            marketingName = "骁龙 8s Gen 3",
            htpArch = 75,
        ),
        SnapdragonEntry(
            socModels = listOf("SM8750", "SM8750-AB", "SM8750-3-AB"),
            platformCodenames = listOf("sun", "sunrise"),
            marketingName = "骁龙 8 Elite",
            htpArch = 79,
        ),
        SnapdragonEntry(
            socModels = listOf("SM8735"),
            platformCodenames = emptyList(),
            marketingName = "骁龙 8s Gen 4",
            htpArch = 79,
        ),
        SnapdragonEntry(
            socModels = listOf("SM8845"),
            platformCodenames = emptyList(),
            marketingName = "骁龙 8 Gen 5",
            htpArch = 81,
        ),
        SnapdragonEntry(
            socModels = listOf("SM8850"),
            platformCodenames = listOf("sunrise2"),
            marketingName = "骁龙 8 Elite Gen 5",
            htpArch = 81,
        ),
        // 两款 Gen 5 共用 canoe，只有平台代号时按系列识别。
        SnapdragonEntry(
            socModels = emptyList(),
            platformCodenames = listOf("canoe"),
            marketingName = "骁龙 8 Gen 5 系列",
            htpArch = 81,
        ),
        SnapdragonEntry(
            socModels = listOf("SM8950"),
            platformCodenames = emptyList(),
            marketingName = "骁龙 8 Elite Gen 6",
            htpArch = 85,
        ),
        SnapdragonEntry(
            socModels = listOf("SM8975"),
            platformCodenames = emptyList(),
            marketingName = "骁龙 8 Elite Extreme Gen 6",
            htpArch = 85,
        ),
    )

    private const val TAG = "NpuSupport"

    /** NPU 模型资源所在目录(相对于 filesDir)。 */
    const val NPU_MODEL_DIR = "models/npu"

    /**
     * [NPU_MODEL_DIR] 的别名,取值同为 `"models/npu"`。
     *
     * 模型既可能被**下载**到 `filesDir/<同路径>`,也可能**内置**在 assets,
     * [resolveModelPath] 用同一套路径约定解析两者,所以仓库里不存在
     * "assets 版路径"与"filesDir 版路径"的区别。保留这个名字只为与
     * `com.paddle.ocr.engine.ORTSessionManager` 的调用口径一致。
     */
    const val NPU_MODEL_ASSET_DIR = NPU_MODEL_DIR

    /** det 的 EPContext 模型文件名(固定 shape,已离线编译)。 */
    const val DET_CTX_NAME = "det_ctx.onnx"

    /**
     * 把 `ADSP_LIBRARY_PATH` 指向**Skel 所在的那个目录** —— **越早调用越好**。
     *
     * 解析顺序:**外载目录(`filesDir/npu_libs/<abi>/`)优先,回落 `nativeLibraryDir`**。
     * 前者有 Skel 说明走的是"so 外置"方案(见 [NpuLibLoader]),后者是传统的内置方案。
     *
     * ## 为什么必须这么做(真机实测得出的结论)
     *
     * QNN 的 DSP 侧算子库 `libQnnHtpV{arch}Skel.so` 由 **DSP 进程(cdsprpcd)按文件路径**
     * 打开,它读不到 APK 内部,也不走 `dlopen` 的搜索路径。而不少设备
     * (实测小米 houji / SM8650)在系统里**预设**了:
     *
     * ```
     * ADSP_LIBRARY_PATH=/odm/lib/rfsa/adsp;/vendor/lib/rfsa/adsp;/system/lib/rfsa/adsp;...
     * ```
     *
     * ORT 检测到该变量已存在就会**沿用它**,于是 DSP 加载的是**系统自带那份** Skel,
     * 其版本与外载的 QNN 主机侧库不一致。在 QAIRT 2.50 的真机验证中，这会导致:
     *
     * ```
     * QNN SetupBackend failed  Failed to create device.
     * Error: QNN_DEVICE_ERROR_INVALID_CONFIG: Invalid config values
     * ```
     *
     * 后果非常隐蔽:ORT 不会让建会话失败,只是把算子悄悄分回 CPU,
     * 于是界面显示 `backend=NPU` 而实际跑在 CPU 上。
     *
     * 真机对照(骁龙 8 Gen 3):
     *
     * | ADSP_LIBRARY_PATH | 结果 |
     * |---|---|
     * | 系统预设值(不设置) | 回落 CPU |
     * | 指向应用私有目录(`filesDir/npu_libs/arm64-v8a`,so 外置方案) | **整图接管 HTP,det 74ms** |
     *
     * ## 时机很关键
     *
     * FastRPC 在**首次连接 DSP 时**读取该变量并缓存。若此前已有任何代码触发过
     * DSP 连接,后续再设就无效 —— 所以应当在 `Application.onCreate()` 里
     * 最先调用本方法,而不是等到建 ORT 会话时才设。
     *
     * @param arch 本机 HTP 架构号;为 null 时按目录内容推断(外置目录里任意 Skel 即可)。
     * @return 最终生效的值;失败时返回原值(不抛异常,失败不致命但 NPU 可能不可用)
     */
    fun ensureAdspLibraryPath(context: Context, arch: Int? = null): String {
        // 1) so 外置方案:优先指向应用私有目录里那份 Skel
        val external = NpuLibLoader.skelSearchDir(context, arch)
        val expanded = context.applicationContext.applicationInfo.nativeLibraryDir ?: ""
        val target = external ?: expanded

        if (target.isBlank()) return System.getenv("ADSP_LIBRARY_PATH").orEmpty()
        val current = System.getenv("ADSP_LIBRARY_PATH").orEmpty()
        // 已经正好是目标目录就不必重设
        if (current == target) return current
        // ⚠️ **只设目标目录,不要把系统路径拼进来。**
        // 实测(骁龙 8 Gen 3)拼接系统路径后 QNN 仍会去系统目录找到不匹配的 Skel 而失败;
        // 单独指向目标目录才能稳定接管(见类文档里的对照表)。
        return try {
            Os.setenv("ADSP_LIBRARY_PATH", target, true)
            Log.i(
                TAG,
                "ADSP_LIBRARY_PATH -> $target" +
                    "(${if (external != null) "外载目录" else "nativeLibraryDir"};" +
                    "原值:${current.ifBlank { "<空>" }})",
            )
            target
        } catch (t: Throwable) {
            Log.w(TAG, "设置 ADSP_LIBRARY_PATH 失败,NPU 可能回落到系统 Skel", t)
            current
        }
    }

    /**
     * 把"逻辑路径"解析成实际可读路径,支持**按需下载**:
     *
     * 先在应用私有目录里找模型文件,找不到再回落到 assets。
     * 返回 null 表示两处都没有。
     *
     * 于是"内置"与"下载"用的是同一套路径约定,切换不需要改代码。
     */
    fun resolveModelPath(context: Context, filePath: String, expectedBytes: Long? = null): String? {
        val downloaded = File(context.applicationContext.filesDir, filePath)
        if (downloaded.isFile) {
            val bytes = downloaded.length()
            if (bytes > 0 && (expectedBytes == null || bytes == expectedBytes)) return downloaded.absolutePath
        }
        return if (assetExists(context, filePath)) filePath else null
    }

    internal fun detCtxRelativePath(arch: Int): String = "$NPU_MODEL_DIR/ctx/$arch/$DET_CTX_NAME"

    internal fun detCtxRemotePath(arch: Int): String = "qnn-runtime/V$arch/$DET_CTX_NAME"

    private fun resolveDetModel(context: Context, arch: Int): String? {
        val expectedBytes = if (arch == HTP_V85) NpuLibLoader.archFileSizes(arch)?.detCtx else null
        return resolveModelPath(context, detCtxRelativePath(arch), expectedBytes)
    }

    /**
     * det 的 EPContext 模型文件路径(私有目录优先,assets 兜底)。
     */
    fun detCtxPath(context: Context, arch: Int): String? =
        resolveDetModel(context, arch)

    /**
     * **模型指纹** = 模型字节的 `sha256` 前 6 字节(12 位小写十六进制)。
     *
     * 解析顺序与 [resolveModelPath] 一致:**先 filesDir、后 assets**。
     * 找不到模型时返回 null(调用方应视为"无指纹")。
     *
     * @return 12 位小写 hex;读取或摘要失败返回 null(不抛异常)
     */
    fun modelFingerprint(context: Context, assetPath: String): String? = runCatching {
        val app = context.applicationContext
        val downloaded = File(app.filesDir, assetPath)
        val bytes = if (downloaded.isFile) {
            downloaded.readBytes()
        } else {
            app.assets.open(assetPath).use { it.readBytes() }
        }
        val md = java.security.MessageDigest.getInstance("SHA-256")
        md.digest(bytes).take(6).joinToString("") { "%02x".format(it) }
    }.getOrNull()

    /**
     * QNN context binary 的**端侧**缓存目录,默认 `filesDir/npu_cache`。
     *
     * 仓库默认走 ctx-only(直接加载分发下来的 `det_ctx.onnx`),正常不会往这里写东西;
     * 保留本函数是为了让 [com.paddle.ocr.engine.ORTSessionManager] 在
     * "模型本身不是 EPContext" 的兜底路径上仍有落盘位置。
     */
    fun contextCacheDir(context: Context, dirName: String = "npu_cache"): File =
        File(context.applicationContext.filesDir, dirName)

    /**
     * **已安装的预编译 ctx** 的实际路径(私有目录优先,assets 兜底)。
     *
     * ## 仓库走 ctx-only,文件名固定,不带指纹
     *
     * 与 demo 不同,澎湃记**不做端侧编译**(不打包 `libQnnHtpPrepare.so`,省 79.81 MB),
     * 分发下来的检测 ctx 由 [detCtxPath] 按 HTP 架构解析。
     *
     * 注意:**这里绝不能让调用方再去触发端侧编译** —— 加载 ctx 时若带着已存在的
     * 同名文件走 `ep.context_enable=1`,ORT 会报
     * `Failed to generate EP context model since the file already exists`。
     *
     * @param arch   本机 HTP 架构号(v75 的 ctx 不能用在 v73 上,所以路径里必须带 arch)
     * @param model  模型标签,目前只有 `"det"`
     * @param shapeKey 模型指纹。**ctx-only 下不参与路径拼接**(没有端侧编译就没有指纹名),
     *        保留该参数只为与调用方签名兼容。
     */
    @Suppress("UNUSED_PARAMETER")
    fun installedCtxPath(context: Context, arch: Int, model: String, shapeKey: String? = null): String? =
        if (model == "det") {
            detCtxPath(context, arch)
        } else {
            resolveModelPath(context, "$NPU_MODEL_DIR/ctx/$arch/${model}_ctx.onnx")
        }

    /**
     * 探测本机 + 本包能否启用 NPU。
     *
     * @param context 任意 Context
     * @param requireModel 是否要求 det 模型文件已存在。
     */
    fun detect(context: Context, requireModel: Boolean = true): NpuCapability {
        val device = readDeviceIdentity()
        val socModel = device.socModel
        val platform = device.platform

        // 1) 优先按已知 SoC 映射确定 HTP 架构；表外高通设备按设备自报的权威 Skel 架构探测
        val matched = device.supportedSoc
        val arch: Int
        val socName: String
        if (matched != null) {
            arch = matched.htpArch
            socName = matched.marketingName
        } else {
            val info = NpuDeviceQuery.query()
            if (!device.isQualcomm && !info.isQualcomm) {
                return NpuCapability.of(
                    status = NpuStatusCode.NOT_QUALCOMM,
                    message = "本机不是高通骁龙平台，NPU 加速不可用",
                    detail = "socManufacturer=${device.socManufacturer} hardware=${device.hardware} " +
                        "board=${device.board} platform=$platform",
                    socModel = socModel,
                )
            }
            val deviceArches = info.archEvidence
                .filter { it.authoritative }
                .map { it.arch }
                .distinct()
            val detectedArch = resolveSupportedHtpArch(device, deviceArches, info.isQualcomm)
            if (detectedArch == null) {
                val unknown = socModel.isNullOrBlank() && platform.isNullOrBlank()
                return NpuCapability.of(
                    status = if (unknown) NpuStatusCode.SOC_UNKNOWN else NpuStatusCode.SOC_NOT_WHITELISTED,
                    message = if (deviceArches.isEmpty()) {
                        "未检测到受支持的 Hexagon HTP 架构，NPU 加速不可用"
                    } else {
                        "当前设备的 Hexagon HTP(${deviceArches.joinToString { "v$it" }})暂未提供对应运行库，NPU 加速不可用"
                    },
                    detail = "socModel=$socModel platform=$platform hardware=${device.hardware} deviceArches=$deviceArches",
                    socModel = socModel,
                )
            }
            arch = detectedArch
            socName = socModel ?: platform ?: "高通骁龙"
        }

        // 3) ABI 必须是 64 位 arm
        val abis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        if (!abis.contains("arm64-v8a")) {
            return NpuCapability.of(
                status = NpuStatusCode.ABI_UNSUPPORTED,
                message = "设备 ABI 不含 arm64-v8a,QNN 运行时无法加载",
                detail = "supportedAbis=${abis.joinToString(",")}",
                socModel = socModel,
                socName = socName,
                htpArch = arch,
            )
        }

        // 4) QNN 运行时是否已下载到私有目录
        val externalReady = NpuLibLoader.isReady(context, arch)
        if (!externalReady) {
            val missing = NpuLibLoader.missingLibs(context, arch)
            return NpuCapability.of(
                status = NpuStatusCode.RUNTIME_NOT_DOWNLOADED,
                message = "QNN 运行时未下载到应用目录,需要下载后才能启用 NPU",
                detail = "缺少=${missing}; " +
                    "外载目录=${NpuLibLoader.externalDir(context).absolutePath} " +
                    "现有=${NpuLibLoader.presentLibs(context)}",
                socModel = socModel,
                socName = socName,
                htpArch = arch,
            )
        }

        // 5) 本机所需 HTP 架构的运行时库是否存在
        val stubName = "libQnnHtpV${arch}Stub.so"
        val haveStub = File(NpuLibLoader.externalDir(context), stubName).isFile
        if (!haveStub) {
            return NpuCapability.of(
                status = NpuStatusCode.HTP_ARCH_LIB_MISSING,
                message = "缺少骁龙 $socName 所需的 HTP v$arch 运行时库($stubName)",
                detail = "本机需要 v$arch, " +
                    "外载目录现有=${NpuLibLoader.presentLibs(context)}",
                socModel = socModel,
                socName = socName,
                htpArch = arch,
            )
        }

        // 6) det 模型文件(EPContext)是否存在
        if (requireModel && resolveDetModel(context, arch) == null) {
            return NpuCapability.of(
                status = NpuStatusCode.MODEL_NOT_FOUND,
                message = "缺少 NPU det 模型文件(det_ctx.onnx)",
                detail = "请先下载 filesDir/${detCtxRelativePath(arch)}",
                socModel = socModel,
                socName = socName,
                htpArch = arch,
            )
        }

        return NpuCapability.of(
            status = NpuStatusCode.AVAILABLE,
            message = "$socName(Hexagon HTP v$arch)可用",
            detail = "soc=$socModel arch=$arch",
            socModel = socModel,
            socName = socName,
            htpArch = arch,
        )
    }

    /**
     * 由 SoC 型号 / 平台代号反查 HTP 架构(**白名单口径**)。
     *
     * 供 [NpuDeviceQuery] 补充诊断信息。表外机型返回 null。
     */
    fun htpArchForSoc(socModel: String?, platform: String?): Int? =
        matchWhitelist(socModel, platform)?.htpArch

    /**
     * 当前运行库与模型是否支持该 Hexagon HTP 架构（v68/v69/v73/v75/v79/v81/v85）。
     */
    fun isSupportedHtpArch(arch: Int): Boolean =
        NpuLibLoader.archFileSizes(arch) != null

    /**
     * 解析本机 HTP 架构 —— **全局唯一入口**。
     *
     * 优先命中已知 SoC 映射（避免部分机型多套 Skel 并存导致架构漂移）；
     * 表外高通设备自动回落到设备自报的权威 Skel 架构，只要属于已支持的 HTP 版本即可启用。
     *
     * @param deviceInfo 已经查过的设备信息(可选)。
     * @return 受支持的 HTP 架构号；设备不支持时返回 null。
     */
    fun resolveHtpArch(deviceInfo: NpuDeviceQuery.Info? = null): Int? {
        val device = readDeviceIdentity()
        val whitelist = device.supportedSoc?.htpArch
        if (whitelist != null) {
            if (deviceInfo != null) {
                val deviceArches = deviceInfo.archEvidence
                    .filter { it.authoritative }
                    .map { it.arch }
                    .distinct()
                if (deviceArches.isNotEmpty() && whitelist !in deviceArches) {
                    val evidenceText = deviceInfo.archEvidence.joinToString { "v${it.arch}[${it.kind}]" }
                    Log.w(
                        TAG,
                        "架构证据不一致:已知映射 v$whitelist,设备自报 $deviceArches —— " +
                            "以已知映射为准;证据=$evidenceText",
                    )
                }
            }
            return whitelist
        }
        val info = deviceInfo ?: NpuDeviceQuery.query()
        val deviceArches = info.archEvidence
            .filter { it.authoritative }
            .map { it.arch }
            .distinct()
        return resolveSupportedHtpArch(device, deviceArches, info.isQualcomm)
    }

    internal fun resolveSupportedHtpArch(
        device: NpuDeviceIdentity,
        deviceArches: List<Int>,
        deviceIsQualcomm: Boolean = false,
    ): Int? {
        device.supportedSoc?.htpArch?.let { return it }
        if (!device.isQualcomm && !deviceIsQualcomm) return null
        return deviceArches.filter(::isSupportedHtpArch).maxOrNull()
    }

    // ------------------------------------------------------------------ 内部实现

    internal fun matchWhitelist(socModel: String?, platform: String?): SnapdragonEntry? {
        val normalizedSoc = socModel?.uppercase(Locale.ROOT)?.trim()
        if (!normalizedSoc.isNullOrEmpty()) {
            // 兼容带连字符的型号后缀，例如 SM8650-AB。
            WHITELIST.firstOrNull { entry ->
                entry.socModels.any { candidate ->
                    normalizedSoc == candidate || normalizedSoc.startsWith("$candidate-")
                }
            }?.let { return it }
            val modelNumber = QUALCOMM_SOC_NUMBER.find(normalizedSoc)?.value
            if (modelNumber != null && WHITELIST.none { modelNumber in it.socModels }) return null
        }
        val normalizedPlatform = platform?.lowercase(Locale.ROOT)?.trim()
        if (!normalizedPlatform.isNullOrEmpty()) {
            WHITELIST.firstOrNull { entry ->
                entry.platformCodenames.any { it == normalizedPlatform }
            }?.let { return it }
        }
        return null
    }

    private fun readDeviceIdentity() = NpuDeviceIdentity(
        socModel = readSocModel(),
        platform = readPlatformCodename(),
        socManufacturer = Build.SOC_MANUFACTURER ?: readSystemProperty("ro.soc.manufacturer"),
        hardware = Build.HARDWARE,
        board = Build.BOARD,
    )

    /**
     * 读取 SoC 型号。来源按可靠性排序:
     * Build.SOC_MODEL(API 31+) → 系统属性 ro.soc.model → /proc/cpuinfo 的 Hardware 行。
     */
    private fun readSocModel(): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { Build.SOC_MODEL }.getOrNull()
                ?.takeIf { it.isNotBlank() && it != "unknown" }
                ?.let { return it }
        }
        readSystemProperty("ro.soc.model")?.let { return it }
        readSystemProperty("ro.chipname")?.let { return it }
        readSystemProperty("ro.board.platform")?.let {
            if (it.startsWith("sm", ignoreCase = true) || it.startsWith("msm", ignoreCase = true)) return it
        }
        return readCpuInfoHardware()
    }

    /** 读取平台代号,例如 kalama / pineapple / taro。 */
    private fun readPlatformCodename(): String? =
        readSystemProperty("ro.board.platform")
            ?: readSystemProperty("ro.hardware")
            ?: readSystemProperty("ro.product.board")

    /**
     * 反射读取系统属性。这是隐藏 API,部分 ROM 会拦截,失败时静默返回 null,
     * 因此它只作为 Build.* 之外的补充来源。
     */
    private fun readSystemProperty(key: String): String? = runCatching {
        val clazz = Class.forName("android.os.SystemProperties")
        val get = clazz.getMethod("get", String::class.java)
        (get.invoke(null, key) as? String)?.trim()?.takeIf { it.isNotEmpty() && it != "unknown" }
    }.getOrNull()

    private fun readCpuInfoHardware(): String? = runCatching {
        val proc = File("/proc/cpuinfo")
        if (!proc.canRead()) return@runCatching null
        proc.readLines()
            .firstOrNull { it.startsWith("Hardware", ignoreCase = true) }
            ?.substringAfter(':')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    private fun assetExists(context: Context, path: String): Boolean = runCatching {
        context.assets.open(path).use { true }
    }.getOrDefault(false)
}
