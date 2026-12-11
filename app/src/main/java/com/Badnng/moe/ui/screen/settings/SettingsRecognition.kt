@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.Badnng.moe.ui.screen.settings

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.contextmenu.builder.item
import androidx.compose.foundation.text.contextmenu.data.TextContextMenuKeys
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.foundation.text.contextmenu.modifier.filterTextContextMenuComponents
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess as Md3eExpandLess
import androidx.compose.material.icons.filled.ExpandMore as Md3eExpandMore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults as Md3eButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import com.Badnng.moe.npu.NpuAccelerator
import com.Badnng.moe.npu.NpuCapability
import com.Badnng.moe.npu.NpuDeviceQuery
import com.Badnng.moe.npu.NpuLibLoader
import com.Badnng.moe.npu.NpuModelDownloader
import com.Badnng.moe.npu.NpuStatusCode
import com.Badnng.moe.npu.NpuSupport
import com.Badnng.moe.ui.component.NpuDownloadSheet
import com.Badnng.moe.recognition.CustomRequestMode
import com.Badnng.moe.recognition.MimoBillingMode
import com.Badnng.moe.recognition.OnlineRecognitionModel
import com.Badnng.moe.recognition.OnlineRecognitionPreferences
import com.Badnng.moe.recognition.OnlineRecognitionProvider
import com.Badnng.moe.recognition.SecureApiKeyStore
import com.Badnng.moe.privacy.PrivacyConsent
import com.Badnng.moe.ui.component.OnlineRecognitionProviderIcon
import com.Badnng.moe.ui.component.rememberOnlineRecognitionModels
import com.Badnng.moe.ui.component.PrivacyConsentBottomSheet
import com.Badnng.moe.ui.miuix.MiuixSettingsLazyColumn
import com.Badnng.moe.ui.miuix.rememberMiuixStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.Badnng.moe.ui.miuix.MiuixReadableCard as MiuixCard
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixHorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults as MiuixTextFieldDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.CollapseList
import top.yukonga.miuix.kmp.icon.symbol.ExpandList
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Show
import com.Badnng.moe.ui.miuix.vector
import com.Badnng.moe.ui.miuix.LocalPageBackdrop
import com.Badnng.moe.ui.miuix.MiuixGlassDropdownOption
import com.Badnng.moe.ui.miuix.MiuixGlassRichDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonLocation
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class RecognitionPrivacyAction {
    ONLINE_RECOGNITION,
    NPU_DOWNLOAD,
}

@Composable
fun RecognitionSettingsContent(
    performHaptic: () -> Unit,
    topPadding: Dp = 0.dp,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
    onNavigateToPromptEditor: () -> Unit = {},
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val preferences = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val keyStore = remember { SecureApiKeyStore(context) }
    val clipboardManager = remember(context) {
        context.getSystemService(ClipboardManager::class.java)
    }
    val isMiuix = rememberMiuixStyle()
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var recognitionMode by remember {
        val savedMode = OnlineRecognitionPreferences.savedMode(context)
            ?: OnlineRecognitionPreferences.MODE_OFFLINE
        mutableStateOf(
            if (savedMode == OnlineRecognitionPreferences.MODE_ONLINE &&
                !PrivacyConsent.isCurrentPolicyAccepted(preferences)
            ) {
                OnlineRecognitionPreferences.MODE_OFFLINE
            } else {
                savedMode
            },
        )
    }
    var provider by remember {
        mutableStateOf(OnlineRecognitionPreferences.provider(context))
    }
    var model by remember {
        mutableStateOf(OnlineRecognitionPreferences.model(context, provider))
    }
    var mimoBillingMode by remember {
        mutableStateOf(OnlineRecognitionPreferences.mimoBillingMode(context))
    }
    var customRequestMode by remember {
        mutableStateOf(OnlineRecognitionPreferences.customRequestMode(context))
    }
    var customBaseUrl by remember {
        val savedUrl = OnlineRecognitionPreferences.customBaseUrl(context)
        mutableStateOf(TextFieldValue(savedUrl, TextRange(savedUrl.length)))
    }
    var apiKeyInput by remember(provider) {
        mutableStateOf(TextFieldValue("", TextRange(0)))
    }
    var apiKeyLoaded by remember(provider) { mutableStateOf(false) }
    var apiKeyEdited by remember(provider) { mutableStateOf(false) }
    // 模型列表只使用「点击完成后」的凭据；输入过程中既不落盘也不触发请求。
    var apiKeyCommitted by remember(provider) { mutableStateOf("") }
    var apiKeyEditing by remember(provider) { mutableStateOf(true) }
    var apiKeyVisible by remember { mutableStateOf(false) }
    var privacyAccepted by remember {
        mutableStateOf(PrivacyConsent.isCurrentPolicyAccepted(preferences))
    }
    var pendingPrivacyAction by remember { mutableStateOf<RecognitionPrivacyAction?>(null) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    val modelDirectory = rememberOnlineRecognitionModels(
        provider = provider,
        mimoBillingMode = mimoBillingMode,
        customBaseUrl = customBaseUrl.text,
        apiKey = apiKeyCommitted,
        enabled = apiKeyLoaded &&
            recognitionMode == OnlineRecognitionPreferences.MODE_ONLINE &&
            privacyAccepted,
    )

    // NPU 加速状态
    var npuEnabled by remember { mutableStateOf(NpuAccelerator.isEnabled(context)) }
    var npuCapability by remember { mutableStateOf<NpuCapability?>(null) }
    var npuDeviceInfo by remember { mutableStateOf<NpuDeviceQuery.Info?>(null) }
    // 下载和界面显示都使用白名单架构。设备自报的架构用于诊断。
    val npuArch = remember(npuDeviceInfo) { NpuSupport.resolveHtpArch(npuDeviceInfo) }
    val npuChecked = npuEnabled && npuCapability?.supported == true
    var showNpuDownloadSheet by remember { mutableStateOf(false) }
    var npuSheetIsUpdate by remember { mutableStateOf(false) }
    var npuDownloadProgress by remember { mutableStateOf<List<NpuModelDownloader.FileProgress>>(emptyList()) }
    var npuDownloading by remember { mutableStateOf(false) }
    var npuUpdateResult by remember { mutableStateOf<NpuModelDownloader.UpdateCheckResult?>(null) }
    var npuDetecting by remember { mutableStateOf(false) }

    // 查询 NPU 设备信息（系统属性与私有目录扫描，全部在 IO 线程执行）
    LaunchedEffect(Unit) {
        val (deviceInfo, capability) = withContext(Dispatchers.IO) {
            NpuDeviceQuery.query() to NpuSupport.detect(context)
        }
        npuDeviceInfo = deviceInfo
        npuCapability = capability
    }

    // 进入识别方式页面且开启 NPU 开关时，若已同意用户协议则自动比对本地与远端 manifest.json 的 MD5；
    // 未同意协议时不检查更新。
    LaunchedEffect(recognitionMode, npuChecked, npuArch, privacyAccepted) {
        if (recognitionMode == OnlineRecognitionPreferences.MODE_OFFLINE &&
            npuChecked &&
            npuArch != null &&
            privacyAccepted
        ) {
            npuUpdateResult = NpuModelDownloader(context).checkRuntimeUpdate(npuArch)
        } else {
            npuUpdateResult = null
        }
    }

    fun startNpuDownload(isUpdate: Boolean) {
        val arch = npuArch ?: return
        if (npuDownloading) return
        npuSheetIsUpdate = isUpdate
        showNpuDownloadSheet = true
        npuDownloading = true
        npuDownloadProgress = emptyList()
        val downloader = NpuModelDownloader(context)
        downloader.onProgress = { progressList ->
            // 回调来自 IO 线程,Compose state 必须在主线程写入
            mainHandler.post { npuDownloadProgress = progressList }
        }
        scope.launch {
            try {
                val result = downloader.download(
                    arch = arch,
                    baseUrl = NpuModelDownloader.DEFAULT_BASE_URL,
                    manifest = npuUpdateResult?.manifest,
                    forceUpdate = isUpdate,
                )
                when (result) {
                    is NpuModelDownloader.Result.Success -> {
                        Log.i("NpuDownload", "下载成功: ${result.files.size} 个文件")
                        npuDownloading = false
                        val cap = withContext(Dispatchers.IO) { NpuSupport.detect(context) }
                        npuCapability = cap
                        if (cap.supported) {
                            NpuAccelerator.setEnabled(context, true)
                            npuEnabled = true
                        }
                        if (isUpdate) {
                            npuUpdateResult = npuUpdateResult?.copy(
                                hasUpdate = false,
                                outdatedFiles = emptyList(),
                                error = null,
                            ) ?: NpuModelDownloader.UpdateCheckResult(
                                hasUpdate = false,
                                remoteVersion = null,
                                manifest = null,
                                outdatedFiles = emptyList(),
                            )
                            showNpuDownloadSheet = false
                            Toast.makeText(context, "NPU 运行库已更新完成", Toast.LENGTH_SHORT).show()
                        } else {
                            showNpuDownloadSheet = false
                        }
                    }
                    is NpuModelDownloader.Result.Failed -> {
                        Log.e("NpuDownload", "下载失败: ${result.errors}")
                        npuDownloading = false
                        Toast.makeText(
                            context,
                            if (isUpdate) {
                                "NPU 运行库更新失败：${result.errors.firstOrNull() ?: "未知错误"}"
                            } else {
                                "NPU 资源下载失败：${result.errors.firstOrNull() ?: "未知错误"}"
                            },
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                    NpuModelDownloader.Result.Cancelled -> {
                        npuDownloading = false
                        Toast.makeText(
                            context,
                            if (isUpdate) "已取消 NPU 运行库更新" else "已取消 NPU 资源下载",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            } catch (t: Throwable) {
                Log.e("NpuDownload", "下载异常", t)
                npuDownloading = false
                Toast.makeText(
                    context,
                    if (isUpdate) {
                        "NPU 运行库更新失败：${t.message ?: t.javaClass.simpleName}"
                    } else {
                        "NPU 资源下载失败：${t.message ?: t.javaClass.simpleName}"
                    },
                    Toast.LENGTH_LONG,
                ).show()
            } finally {
                if (npuDownloadProgress.isEmpty()) {
                    npuDownloading = false
                }
            }
        }
    }

    SideEffect(preferences) {
        if (!PrivacyConsent.isCurrentPolicyAccepted(preferences) &&
            preferences.getString(
                OnlineRecognitionPreferences.MODE_KEY,
                OnlineRecognitionPreferences.MODE_OFFLINE,
            ) == OnlineRecognitionPreferences.MODE_ONLINE
        ) {
            preferences.edit()
                .putString(
                    OnlineRecognitionPreferences.MODE_KEY,
                    OnlineRecognitionPreferences.MODE_OFFLINE,
                )
                .apply()
        }
    }

    LaunchedEffect(provider) {
        model = OnlineRecognitionPreferences.model(context, provider)
        val savedKey = withContext(Dispatchers.IO) { keyStore.get(provider) }.orEmpty()
        if (!apiKeyEdited) {
            apiKeyInput = TextFieldValue(savedKey, TextRange(savedKey.length))
            apiKeyCommitted = savedKey
            apiKeyEditing = savedKey.isBlank()
        }
        apiKeyVisible = false
        apiKeyLoaded = true
    }

    fun setMode(mode: String) {
        performHaptic()
        if (mode == OnlineRecognitionPreferences.MODE_ONLINE &&
            !PrivacyConsent.isCurrentPolicyAccepted(preferences)
        ) {
            pendingPrivacyAction = RecognitionPrivacyAction.ONLINE_RECOGNITION
            showPrivacyDialog = true
            return
        }
        recognitionMode = mode
        preferences.edit().putString(OnlineRecognitionPreferences.MODE_KEY, mode).apply()
    }

    fun setProvider(newProvider: OnlineRecognitionProvider) {
        performHaptic()
        provider = newProvider
        preferences.edit()
            .putString(OnlineRecognitionPreferences.PROVIDER_KEY, newProvider.key)
            .apply()
    }

    fun setModel(newModel: OnlineRecognitionModel) {
        performHaptic()
        OnlineRecognitionPreferences.saveModel(context, provider, newModel.id)
        model = OnlineRecognitionPreferences.model(context, provider)
    }

    fun updateApiKey(value: TextFieldValue) {
        apiKeyEdited = true
        apiKeyInput = value
    }

    fun commitApiKey() {
        apiKeyEdited = true
        val normalized = apiKeyInput.text.trim()
        if (normalized != apiKeyInput.text) {
            apiKeyInput = TextFieldValue(normalized, TextRange(normalized.length))
        }
        keyStore.save(provider, normalized)
        apiKeyCommitted = normalized
        // 空密钥无法获取模型目录，保持输入框展开并给出提示。
        apiKeyEditing = normalized.isBlank()
        apiKeyVisible = false
        focusManager.clearFocus()
    }

    fun editApiKey() {
        apiKeyEdited = true
        apiKeyInput = TextFieldValue(apiKeyCommitted, TextRange(apiKeyCommitted.length))
        apiKeyEditing = true
    }

    fun pasteApiKey() {
        val clip = clipboardManager.primaryClip ?: return
        if (clip.itemCount == 0) return
        val pastedText = clip.getItemAt(0).coerceToText(context)?.toString() ?: return
        val selectionStart = apiKeyInput.selection.min.coerceIn(0, apiKeyInput.text.length)
        val selectionEnd = apiKeyInput.selection.max.coerceIn(0, apiKeyInput.text.length)
        val updatedText = apiKeyInput.text.replaceRange(selectionStart, selectionEnd, pastedText)
        updateApiKey(
            TextFieldValue(
                text = updatedText,
                selection = TextRange(selectionStart + pastedText.length),
            )
        )
    }

    val clearFocusModifier = Modifier.pointerInput(focusManager) {
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial,
                    )
                    val up = waitForUpOrCancellation(PointerEventPass.Final)
                    if (up != null && !down.isConsumed && !up.isConsumed) {
                        focusManager.clearFocus()
                    }
                }
            }

    // NPU 开关回调(Miuix / MD3E 两个分支共用同一份逻辑)
    val onNpuEnabledChange: (Boolean) -> Unit = { checked ->
        performHaptic()
        if (checked) {
            if (!npuDetecting) {
                npuDetecting = true
                scope.launch {
                    try {
                        val cap = withContext(Dispatchers.IO) { NpuSupport.detect(context) }
                        if (cap.supported) {
                            NpuAccelerator.setEnabled(context, true)
                            npuEnabled = true
                        } else {
                            when (cap.status) {
                                NpuStatusCode.RUNTIME_NOT_DOWNLOADED,
                                NpuStatusCode.HTP_ARCH_LIB_MISSING,
                                NpuStatusCode.MODEL_NOT_FOUND -> {
                                    if (!PrivacyConsent.isCurrentPolicyAccepted(preferences)) {
                                        pendingPrivacyAction = RecognitionPrivacyAction.NPU_DOWNLOAD
                                        showPrivacyDialog = true
                                    } else {
                                        npuSheetIsUpdate = false
                                        npuDownloadProgress = emptyList()
                                        showNpuDownloadSheet = true
                                    }
                                }
                                else -> {
                                    npuCapability = cap
                                    Toast.makeText(context, cap.message, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    } finally {
                        npuDetecting = false
                    }
                }
            }
        } else {
            NpuAccelerator.setEnabled(context, false)
            npuEnabled = false
        }
    }

    val showNpuUpdateButton = privacyAccepted && npuChecked && npuUpdateResult?.hasUpdate == true

    val onNpuUpdateClick: () -> Unit = {
        performHaptic()
        if (showNpuUpdateButton) {
            startNpuDownload(isUpdate = true)
        }
    }

    if (isMiuix) {
        val sections = MiuixRecognitionSettingsSections(
                recognitionMode = recognitionMode,
                provider = provider,
                model = model,
                mimoBillingMode = mimoBillingMode,
                customRequestMode = customRequestMode,
                customBaseUrl = customBaseUrl,
                availableModels = modelDirectory.models,
                modelsLoading = modelDirectory.loading,
                modelsError = modelDirectory.error,
                apiKeyInput = apiKeyInput,
                apiKeyCommitted = apiKeyCommitted,
                apiKeyEditing = apiKeyEditing,
                apiKeyVisible = apiKeyVisible,
                npuEnabled = npuChecked,
                npuCapability = npuCapability,
                npuDeviceInfo = npuDeviceInfo,
                npuArch = npuArch,
                showNpuUpdateButton = showNpuUpdateButton,
                npuRemoteVersion = npuUpdateResult?.remoteVersion,
                onNpuEnabledChange = onNpuEnabledChange,
                onNpuUpdateClick = onNpuUpdateClick,
                onModeSelected = ::setMode,
                onProviderSelected = ::setProvider,
                onModelSelected = ::setModel,
                onMimoBillingModeSelected = { selected ->
                    performHaptic()
                    mimoBillingMode = selected
                    preferences.edit()
                        .putString(OnlineRecognitionPreferences.MIMO_BILLING_KEY, selected.key)
                        .apply()
                },
                onCustomRequestModeSelected = { selected ->
                    performHaptic()
                    customRequestMode = selected
                    preferences.edit()
                        .putString(OnlineRecognitionPreferences.CUSTOM_REQUEST_MODE_KEY, selected.key)
                        .apply()
                },
                onCustomBaseUrlChange = { value ->
                    customBaseUrl = value
                    preferences.edit()
                        .putString(OnlineRecognitionPreferences.CUSTOM_BASE_URL_KEY, value.text.trim())
                        .apply()
                },
                onApiKeyChange = ::updateApiKey,
                onApiKeyCommit = ::commitApiKey,
                onApiKeyEdit = ::editApiKey,
                onApiKeyVisibilityChange = { apiKeyVisible = !apiKeyVisible },
                canPasteApiKey = clipboardManager::hasPrimaryClip,
                onPasteApiKey = ::pasteApiKey,
                performHaptic = performHaptic,
                onNavigateToPromptEditor = onNavigateToPromptEditor,
            )
        val bottomInset = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .exclude(WindowInsets.ime)
            .asPaddingValues()
            .calculateBottomPadding()
        MiuixSettingsLazyColumn(
            sections = sections,
            contentPadding = PaddingValues(top = topPadding, bottom = 32.dp + bottomInset),
            modifier = clearFocusModifier.imePadding(),
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .then(clearFocusModifier)
                .imePadding()
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Spacer(Modifier.height(topPadding))
            Md3eRecognitionSettings(
                recognitionMode = recognitionMode,
                provider = provider,
                model = model,
                mimoBillingMode = mimoBillingMode,
                customRequestMode = customRequestMode,
                customBaseUrl = customBaseUrl,
                availableModels = modelDirectory.models,
                modelsLoading = modelDirectory.loading,
                modelsError = modelDirectory.error,
                apiKeyInput = apiKeyInput,
                apiKeyCommitted = apiKeyCommitted,
                apiKeyEditing = apiKeyEditing,
                apiKeyVisible = apiKeyVisible,
                onModeSelected = ::setMode,
                onProviderSelected = ::setProvider,
                onModelSelected = ::setModel,
                onMimoBillingModeSelected = { selected ->
                    performHaptic()
                    mimoBillingMode = selected
                    preferences.edit()
                        .putString(OnlineRecognitionPreferences.MIMO_BILLING_KEY, selected.key)
                        .apply()
                },
                onCustomRequestModeSelected = { selected ->
                    performHaptic()
                    customRequestMode = selected
                    preferences.edit()
                        .putString(OnlineRecognitionPreferences.CUSTOM_REQUEST_MODE_KEY, selected.key)
                        .apply()
                },
                onCustomBaseUrlChange = { value ->
                    customBaseUrl = value
                    preferences.edit()
                        .putString(OnlineRecognitionPreferences.CUSTOM_BASE_URL_KEY, value.text.trim())
                        .apply()
                },
                onApiKeyChange = ::updateApiKey,
                onApiKeyCommit = ::commitApiKey,
                onApiKeyEdit = ::editApiKey,
                onApiKeyVisibilityChange = { apiKeyVisible = !apiKeyVisible },
                canPasteApiKey = clipboardManager::hasPrimaryClip,
                onPasteApiKey = ::pasteApiKey,
                npuEnabled = npuChecked,
                npuCapability = npuCapability,
                npuDeviceInfo = npuDeviceInfo,
                npuArch = npuArch,
                showNpuUpdateButton = showNpuUpdateButton,
                npuRemoteVersion = npuUpdateResult?.remoteVersion,
                onNpuEnabledChange = onNpuEnabledChange,
                onNpuUpdateClick = onNpuUpdateClick,
                performHaptic = performHaptic,
                onNavigateToPromptEditor = onNavigateToPromptEditor,
            )
            Spacer(
                Modifier
                    .height(32.dp)
                    .windowInsetsPadding(
                        WindowInsets.systemBars
                            .union(WindowInsets.displayCutout)
                            .exclude(WindowInsets.ime)
                            .only(WindowInsetsSides.Bottom),
                    ),
            )
        }
    }

    // NPU 下载/更新 BottomSheet
    NpuDownloadSheet(
        show = showNpuDownloadSheet,
        isMiuix = isMiuix,
        arch = npuArch,
        progress = npuDownloadProgress,
        isDownloading = npuDownloading,
        isUpdate = npuSheetIsUpdate,
        remoteVersion = npuUpdateResult?.remoteVersion,
        onDownload = {
            if (!PrivacyConsent.isCurrentPolicyAccepted(preferences)) {
                pendingPrivacyAction = RecognitionPrivacyAction.NPU_DOWNLOAD
                showNpuDownloadSheet = false
                showPrivacyDialog = true
            } else {
                startNpuDownload(isUpdate = npuSheetIsUpdate)
            }
        },
        onDismiss = {
            if (!npuDownloading) {
                showNpuDownloadSheet = false
            }
        },
    )

    PrivacyConsentBottomSheet(
        show = showPrivacyDialog,
        isMiuix = isMiuix,
        title = when (pendingPrivacyAction) {
            RecognitionPrivacyAction.NPU_DOWNLOAD -> "下载 NPU 加速资源"
            else -> "启用在线识别"
        },
        onDismiss = {
            performHaptic()
            pendingPrivacyAction = null
            showPrivacyDialog = false
        },
        onConfirm = {
            performHaptic()
            PrivacyConsent.accept(preferences)
            privacyAccepted = true
            val action = pendingPrivacyAction
            pendingPrivacyAction = null
            showPrivacyDialog = false
            when (action) {
                RecognitionPrivacyAction.NPU_DOWNLOAD -> {
                    npuSheetIsUpdate = false
                    npuDownloadProgress = emptyList()
                    showNpuDownloadSheet = true
                }
                else -> {
                    preferences.edit()
                        .putString(
                            OnlineRecognitionPreferences.MODE_KEY,
                            OnlineRecognitionPreferences.MODE_ONLINE,
                        )
                        .apply()
                    recognitionMode = OnlineRecognitionPreferences.MODE_ONLINE
                }
            }
        },
    )
}

private fun npuUpdateButtonLabel(remoteVersion: String?): String =
    remoteVersion?.takeIf { it.isNotBlank() }?.let { "更新运行库 ($it)" } ?: "更新运行库"

@Composable
private fun NpuDeviceInfoRow(label: String, value: String, maxLines: Int = Int.MAX_VALUE) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixText(
            text = label,
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.width(12.dp))
        MiuixText(
            text = value,
            modifier = Modifier.weight(1f, fill = false),
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MiuixRecognitionSettingsSections(
    recognitionMode: String,
    provider: OnlineRecognitionProvider,
    model: OnlineRecognitionModel,
    mimoBillingMode: MimoBillingMode,
    customRequestMode: CustomRequestMode,
    customBaseUrl: TextFieldValue,
    availableModels: List<OnlineRecognitionModel>,
    modelsLoading: Boolean,
    modelsError: String?,
    apiKeyInput: TextFieldValue,
    apiKeyCommitted: String,
    apiKeyEditing: Boolean,
    apiKeyVisible: Boolean,
    npuEnabled: Boolean,
    npuCapability: NpuCapability?,
    npuDeviceInfo: NpuDeviceQuery.Info?,
    /**
     * 展示用的 HTP 架构 = [NpuSupport.resolveHtpArch] 的结论(白名单口径),由调用方算好传入。
     * 不用 [NpuDeviceQuery.Info.htpArch] 显示,否则界面会报设备自报的错架构(真机 SM8475 报 v68)。
     */
    npuArch: Int?,
    showNpuUpdateButton: Boolean,
    npuRemoteVersion: String?,
    onNpuEnabledChange: (Boolean) -> Unit,
    onNpuUpdateClick: () -> Unit,
    onModeSelected: (String) -> Unit,
    onProviderSelected: (OnlineRecognitionProvider) -> Unit,
    onModelSelected: (OnlineRecognitionModel) -> Unit,
    onMimoBillingModeSelected: (MimoBillingMode) -> Unit,
    onCustomRequestModeSelected: (CustomRequestMode) -> Unit,
    onCustomBaseUrlChange: (TextFieldValue) -> Unit,
    onApiKeyChange: (TextFieldValue) -> Unit,
    onApiKeyCommit: () -> Unit,
    onApiKeyEdit: () -> Unit,
    onApiKeyVisibilityChange: () -> Unit,
    canPasteApiKey: () -> Boolean,
    onPasteApiKey: () -> Unit,
    performHaptic: () -> Unit,
    onNavigateToPromptEditor: () -> Unit,
): List<@Composable () -> Unit> = buildList {
    add {
        SmallTitle("识别方式")
        MiuixCard(modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            val recognitionModes = listOf(
                OnlineRecognitionPreferences.MODE_OFFLINE,
                OnlineRecognitionPreferences.MODE_ONLINE,
            )
            GlassDropdownPreference(
                title = "识别方式",
                items = listOf("离线识别", "在线识别"),
                selectedIndex = recognitionModes.indexOf(recognitionMode).coerceAtLeast(0),
                backdrop = LocalPageBackdrop.current,
                onSelectedIndexChange = { index ->
                    onModeSelected(recognitionModes[index])
                },
            )
        }
    }

    // NPU 加速开关 + 设备信息卡片(离线识别模式下显示)
    add {
        if (recognitionMode == OnlineRecognitionPreferences.MODE_OFFLINE) {
            SmallTitle("NPU 加速")
            MiuixCard(modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                // NPU 开关
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        MiuixText(
                            text = "骁龙 NPU 加速",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        MiuixText(
                            text = if (npuDeviceInfo?.isQualcomm == false) {
                                "当前设备非高通骁龙平台，不支持 NPU 加速"
                            } else {
                                "使用高通 Hexagon NPU 加速文字检测，识别更快更省电"
                            },
                            fontSize = 13.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    MiuixSwitch(
                        checked = npuEnabled,
                        enabled = npuDeviceInfo?.isQualcomm != false,
                        onCheckedChange = { checked ->
                            onNpuEnabledChange(checked)
                        },
                    )
                }

                // 设备信息(开关开启后显示)
                if (npuEnabled) {
                    MiuixHorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        thickness = 0.5.dp,
                        color = MiuixTheme.colorScheme.outline.copy(alpha = 0.22f),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NpuDeviceInfoRow("设备型号", Build.MODEL ?: "未知")
                        NpuDeviceInfoRow("处理器", npuCapability?.socName ?: npuDeviceInfo?.socModel ?: "未知")
                        NpuDeviceInfoRow(
                            "NPU 架构",
                            (npuArch ?: npuDeviceInfo?.htpArch)?.let { "Hexagon HTP v$it" }
                                ?: "未识别",
                        )
                        NpuDeviceInfoRow(
                            "状态",
                            when {
                                npuCapability?.supported == true -> "可用"
                                npuCapability != null -> npuCapability.message ?: "未知"
                                else -> "检测中..."
                            },
                            maxLines = 3,
                        )
                    }
                }
            }
            if (showNpuUpdateButton) {
                MiuixTextButton(
                    text = npuUpdateButtonLabel(npuRemoteVersion),
                    onClick = onNpuUpdateClick,
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 12.dp)
                        .fillMaxWidth()
                        .height(50.dp),
                    colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }

    add {
        if (recognitionMode == OnlineRecognitionPreferences.MODE_ONLINE) {
            SmallTitle("在线识别服务")
            MiuixCard(modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                MiuixProviderDropdown(
                    provider = provider,
                    onSelected = onProviderSelected,
                )
                if (provider == OnlineRecognitionProvider.CUSTOM) {
                    GlassDropdownPreference(
                        title = "请求模式",
                        items = CustomRequestMode.entries.map { it.displayName },
                        selectedIndex = CustomRequestMode.entries.indexOf(customRequestMode).coerceAtLeast(0),
                        backdrop = LocalPageBackdrop.current,
                        onSelectedIndexChange = { index ->
                            onCustomRequestModeSelected(CustomRequestMode.entries[index])
                        },
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MiuixTextField(
                            value = customBaseUrl,
                            onValueChange = onCustomBaseUrlChange,
                            label = "API 请求地址",
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        )
                        MiuixText(
                            text = "请填写到 /responses 或 /chat/completions 前的 API 请求地址。",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        MiuixText(
                            text = CUSTOM_PROVIDER_WARNING,
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        MiuixText(
                            text = CUSTOM_MODEL_RECOMMENDATION,
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                GlassDropdownPreference(
                    title = "模型",
                    items = availableModels.map { it.displayName },
                    selectedIndex = availableModels.indexOfFirst { it.id == model.id }.coerceAtLeast(0),
                    backdrop = LocalPageBackdrop.current,
                    onSelectedIndexChange = { index ->
                        onModelSelected(availableModels[index])
                    },
                )
                val modelsStatus = modelDirectoryStatus(
                    apiKeyCommitted = apiKeyCommitted,
                    loading = modelsLoading,
                    error = modelsError,
                    modelsEmpty = availableModels.isEmpty(),
                )
                if (modelsStatus != null) {
                    MiuixText(
                        text = modelsStatus,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        style = MiuixTheme.textStyles.body2,
                        color = if (!modelsLoading && modelsError != null) {
                            MiuixTheme.colorScheme.error
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                    )
                }
                if (apiKeyEditing) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MiuixTextField(
                            value = apiKeyInput,
                            onValueChange = onApiKeyChange,
                            label = "${provider.displayName} API 密钥",
                            modifier = Modifier
                                .fillMaxWidth()
                                .apiKeyPasteContextMenu(canPasteApiKey, onPasteApiKey),
                            colors = MiuixTextFieldDefaults.textFieldColors(
                                backgroundColor = MiuixTheme.colorScheme.surfaceContainer,
                                borderColor = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                            ),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            visualTransformation = if (apiKeyVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                MiuixIconButton(onClick = onApiKeyVisibilityChange) {
                                    MiuixIcon(
                                        imageVector = if (apiKeyVisible) {
                                            MiuixIcons.Symbol.Hide.vector()
                                        } else {
                                            MiuixIcons.Symbol.Show.vector()
                                        },
                                        contentDescription = if (apiKeyVisible) "隐藏密钥" else "显示密钥",
                                    )
                                }
                            },
                        )
                        MiuixText(
                            text = "密钥由 Android Keystore 加密，仅保存在当前设备",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        MiuixTextButton(
                            text = "完成",
                            onClick = {
                                performHaptic()
                                onApiKeyCommit()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                performHaptic()
                                onApiKeyEdit()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        MiuixText(
                            text = "已保存 ${provider.displayName} API 密钥",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        MiuixText(
                            text = "修改",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }

    add {
        if (recognitionMode == OnlineRecognitionPreferences.MODE_ONLINE) {
            SmallTitle("识别提示词")
            MiuixCard(modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                ArrowPreference(
                    title = "自定义 Prompt",
                    summary = "编辑在线识别使用的系统提示词",
                    onClick = {
                        performHaptic()
                        onNavigateToPromptEditor()
                    },
                )
            }
        }
    }

    add {
        if (recognitionMode == OnlineRecognitionPreferences.MODE_ONLINE &&
            provider == OnlineRecognitionProvider.MIMO
        ) {
                SmallTitle("计费模式")
                MiuixCard(modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                    MimoBillingMode.entries.forEach { item ->
                        RadioButtonPreference(
                            title = item.displayName,
                            summary = if (item == MimoBillingMode.PAY_AS_YOU_GO) {
                                "api.xiaomimimo.com"
                            } else {
                                "token-plan-cn.xiaomimimo.com"
                            },
                            selected = mimoBillingMode == item,
                            onClick = { onMimoBillingModeSelected(item) },
                            radioButtonLocation = RadioButtonLocation.End,
                        )
                    }
                }
        }
    }

    add {
        if (recognitionMode == OnlineRecognitionPreferences.MODE_ONLINE &&
            (provider == OnlineRecognitionProvider.MIMO ||
                provider == OnlineRecognitionProvider.ZHIPU ||
                provider == OnlineRecognitionProvider.MINIMAX ||
                provider == OnlineRecognitionProvider.MOONSHOT ||
                provider == OnlineRecognitionProvider.OPENCODE_GO ||
                provider == OnlineRecognitionProvider.DEEPSEEK)
        ) {
            SmallTitle("使用说明")
            ProviderUsageGuide(
                provider = provider,
                isMiuix = true,
                performHaptic = performHaptic,
            )
        }
    }
}

@Composable
private fun MiuixProviderDropdown(
    provider: OnlineRecognitionProvider,
    onSelected: (OnlineRecognitionProvider) -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        MiuixGlassRichDropdownPreference(
            title = "供应商",
            options = OnlineRecognitionProvider.entries.map { item ->
                MiuixGlassDropdownOption(
                    text = item.displayName,
                    leadingContent = {
                        Box(
                            modifier = Modifier.size(width = 38.dp, height = 28.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            OnlineRecognitionProviderIcon(
                                provider = item,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    },
                )
            },
            selectedIndex = OnlineRecognitionProvider.entries.indexOf(provider).coerceAtLeast(0),
            onSelectedIndexChange = { index ->
                onSelected(OnlineRecognitionProvider.entries[index])
            },
            backdrop = LocalPageBackdrop.current,
            showValue = false,
        )
        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OnlineRecognitionProviderIcon(
                provider = provider,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.width(8.dp))
            MiuixText(
                text = provider.displayName,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Md3eRecognitionSettings(
    recognitionMode: String,
    provider: OnlineRecognitionProvider,
    model: OnlineRecognitionModel,
    mimoBillingMode: MimoBillingMode,
    customRequestMode: CustomRequestMode,
    customBaseUrl: TextFieldValue,
    availableModels: List<OnlineRecognitionModel>,
    modelsLoading: Boolean,
    modelsError: String?,
    apiKeyInput: TextFieldValue,
    apiKeyCommitted: String,
    apiKeyEditing: Boolean,
    apiKeyVisible: Boolean,
    onModeSelected: (String) -> Unit,
    onProviderSelected: (OnlineRecognitionProvider) -> Unit,
    onModelSelected: (OnlineRecognitionModel) -> Unit,
    onMimoBillingModeSelected: (MimoBillingMode) -> Unit,
    onCustomRequestModeSelected: (CustomRequestMode) -> Unit,
    onCustomBaseUrlChange: (TextFieldValue) -> Unit,
    onApiKeyChange: (TextFieldValue) -> Unit,
    onApiKeyCommit: () -> Unit,
    onApiKeyEdit: () -> Unit,
    onApiKeyVisibilityChange: () -> Unit,
    canPasteApiKey: () -> Boolean,
    onPasteApiKey: () -> Unit,
    npuEnabled: Boolean,
    npuCapability: NpuCapability?,
    npuDeviceInfo: NpuDeviceQuery.Info?,
    /** 展示用的 HTP 架构(白名单口径),见 Miuix 版的同名参数说明。 */
    npuArch: Int?,
    showNpuUpdateButton: Boolean,
    npuRemoteVersion: String?,
    onNpuEnabledChange: (Boolean) -> Unit,
    onNpuUpdateClick: () -> Unit,
    performHaptic: () -> Unit,
    onNavigateToPromptEditor: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Md3eSection("识别方式") {
            SettingsCard {
                Md3eDropdown(
                    title = "识别方式",
                    selectedText = if (recognitionMode == OnlineRecognitionPreferences.MODE_ONLINE) {
                        "在线识别"
                    } else {
                        "离线识别"
                    },
                    options = listOf(
                        OnlineRecognitionPreferences.MODE_OFFLINE to "离线识别",
                        OnlineRecognitionPreferences.MODE_ONLINE to "在线识别",
                    ),
                    onSelected = { onModeSelected(it) },
                )
            }
        }

        // NPU 加速开关 + 设备信息卡片(离线识别模式下显示)
        if (recognitionMode == OnlineRecognitionPreferences.MODE_OFFLINE) {
            Md3eSection("NPU 加速") {
                SettingsCard(contentPadding = PaddingValues(0.dp)) {
                    // NPU 开关
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "骁龙 NPU 加速",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (npuDeviceInfo?.isQualcomm == false) {
                                    "当前设备非高通骁龙平台，不支持 NPU 加速"
                                } else {
                                    "使用高通 Hexagon NPU 加速文字检测，识别更快更省电"
                                },
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                        Switch(
                            checked = npuEnabled,
                            enabled = npuDeviceInfo?.isQualcomm != false,
                            onCheckedChange = { checked -> onNpuEnabledChange(checked) },
                        )
                    }

                    // 设备信息(开关开启后显示)
                    if (npuEnabled) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Md3eNpuDeviceInfoRow("设备型号", Build.MODEL ?: "未知")
                            Md3eNpuDeviceInfoRow("处理器", npuCapability?.socName ?: npuDeviceInfo?.socModel ?: "未知")
                            Md3eNpuDeviceInfoRow(
                                "NPU 架构",
                                (npuArch ?: npuDeviceInfo?.htpArch)?.let { "Hexagon HTP v$it" }
                                    ?: "未识别",
                            )
                            Md3eNpuDeviceInfoRow(
                                "状态",
                                when {
                                    npuCapability?.supported == true -> "可用"
                                    npuCapability != null -> npuCapability.message ?: "未知"
                                    else -> "检测中..."
                                },
                                maxLines = 3,
                            )
                        }
                    }
                }
                if (showNpuUpdateButton) {
                    Button(
                        onClick = onNpuUpdateClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shapes = Md3eButtonDefaults.shapes(),
                    ) {
                        Text(npuUpdateButtonLabel(npuRemoteVersion))
                    }
                }
            }
        }

        if (recognitionMode == OnlineRecognitionPreferences.MODE_ONLINE) {
            Md3eSection("在线识别服务") {
                SettingsCard {
                    Md3eProviderDropdown(provider, onProviderSelected)
                    Spacer(Modifier.height(12.dp))
                    if (provider == OnlineRecognitionProvider.CUSTOM) {
                        Md3eDropdown(
                            title = "请求模式",
                            selectedText = customRequestMode.displayName,
                            options = CustomRequestMode.entries.map { it.key to it.displayName },
                            onSelected = { key ->
                                onCustomRequestModeSelected(CustomRequestMode.fromKey(key))
                            },
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = customBaseUrl,
                            onValueChange = onCustomBaseUrlChange,
                            label = { Text("API 请求地址") },
                            modifier = Modifier.fillMaxWidth(),
                            supportingText = {
                                Text("请填写到 /responses 或 /chat/completions 前的 API 请求地址。")
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            shape = MaterialTheme.shapes.large,
                        )
                        Text(
                            text = CUSTOM_PROVIDER_WARNING,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = CUSTOM_MODEL_RECOMMENDATION,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Md3eModelDropdown(
                            model = model,
                            models = availableModels,
                            onSelected = onModelSelected,
                        )
                    } else {
                        Md3eModelDropdown(
                            model = model,
                            models = availableModels,
                            onSelected = onModelSelected,
                        )
                    }
                    val modelsStatus = modelDirectoryStatus(
                        apiKeyCommitted = apiKeyCommitted,
                        loading = modelsLoading,
                        error = modelsError,
                        modelsEmpty = availableModels.isEmpty(),
                    )
                    if (modelsStatus != null) {
                        Text(
                            text = modelsStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (!modelsLoading && modelsError != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    if (apiKeyEditing) {
                        OutlinedTextField(
                            value = apiKeyInput,
                            onValueChange = onApiKeyChange,
                            label = { Text("${provider.displayName} API 密钥") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .apiKeyPasteContextMenu(canPasteApiKey, onPasteApiKey),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            visualTransformation = if (apiKeyVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(onClick = onApiKeyVisibilityChange) {
                                    Icon(
                                        imageVector = if (apiKeyVisible) {
                                            Icons.Default.VisibilityOff
                                        } else {
                                            Icons.Default.Visibility
                                        },
                                        contentDescription = if (apiKeyVisible) "隐藏密钥" else "显示密钥",
                                    )
                                }
                            },
                            supportingText = {
                                Text("密钥由 Android Keystore 加密，仅保存在当前设备")
                            },
                            shape = MaterialTheme.shapes.large,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            ),
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                performHaptic()
                                onApiKeyCommit()
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shapes = Md3eButtonDefaults.shapes(),
                        ) {
                            Text("完成")
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    performHaptic()
                                    onApiKeyEdit()
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "已保存 ${provider.displayName} API 密钥",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = "修改",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            Md3eSection("识别提示词") {
                SettingsCard {
                    ListItem(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                performHaptic()
                                onNavigateToPromptEditor()
                            },
                        headlineContent = { Text("自定义 Prompt") },
                        supportingContent = { Text("编辑在线识别使用的系统提示词") },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }

            if (provider == OnlineRecognitionProvider.MIMO) {
                Md3eSection("计费模式") {
                    SettingsCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        MimoBillingMode.entries.forEach { item ->
                            val selected = mimoBillingMode == item
                            ListItem(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onMimoBillingModeSelected(item) },
                                leadingContent = {
                                    RadioButton(
                                        selected = selected,
                                        onClick = null,
                                    )
                                },
                                headlineContent = {
                                    Text(
                                        text = item.displayName,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = if (item == MimoBillingMode.PAY_AS_YOU_GO) {
                                            "api.xiaomimimo.com"
                                        } else {
                                            "token-plan-cn.xiaomimimo.com"
                                        },
                                    )
                                },
                                colors = ListItemDefaults.colors(
                                    containerColor = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    } else {
                                        Color.Transparent
                                    },
                                    headlineColor = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    supportingColor = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                ),
                            )
                        }
                    }
                }
            }

            if (provider == OnlineRecognitionProvider.MIMO ||
                provider == OnlineRecognitionProvider.ZHIPU ||
                provider == OnlineRecognitionProvider.MINIMAX ||
                provider == OnlineRecognitionProvider.MOONSHOT ||
                provider == OnlineRecognitionProvider.OPENCODE_GO ||
                provider == OnlineRecognitionProvider.DEEPSEEK
            ) {
                Md3eSection("使用说明") {
                    ProviderUsageGuide(
                        provider = provider,
                        isMiuix = false,
                        performHaptic = performHaptic,
                    )
                }
            }
        }
    }
}

private data class ProviderGuideStep(
    val text: String,
    val linkLabel: String? = null,
    val link: String? = null,
)

private data class ProviderGuideSection(
    val title: String? = null,
    val steps: List<ProviderGuideStep>,
)

@Composable
internal fun ProviderUsageGuide(
    provider: OnlineRecognitionProvider,
    isMiuix: Boolean,
    performHaptic: () -> Unit,
    miuixHorizontalPadding: Dp = 12.dp,
) {
    val sections = remember(provider) { providerGuideSections(provider) }
    if (sections.isEmpty()) return

    var expanded by remember(provider) { mutableStateOf(false) }
    val toggleExpanded = {
        performHaptic()
        expanded = !expanded
    }

    if (isMiuix) {
        MiuixCard(
            onClick = toggleExpanded,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = miuixHorizontalPadding)
                .padding(bottom = 12.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiuixText(
                        text = "${provider.displayName}使用说明",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.primary,
                    )
                    MiuixIcon(
                        imageVector = if (expanded) {
                            MiuixIcons.Symbol.CollapseList.vector()
                        } else {
                            MiuixIcons.Symbol.ExpandList.vector()
                        },
                        contentDescription = if (expanded) "收起" else "展开",
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                AnimatedVisibility(visible = expanded) {
                    MiuixProviderGuideSections(sections, performHaptic)
                }
            }
        }
    } else {
        Surface(
            onClick = toggleExpanded,
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
            ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${provider.displayName}使用说明",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = if (expanded) {
                            Icons.Default.Md3eExpandLess
                        } else {
                            Icons.Default.Md3eExpandMore
                        },
                        contentDescription = if (expanded) "收起" else "展开",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AnimatedVisibility(visible = expanded) {
                    Md3eProviderGuideSections(sections, performHaptic)
                }
            }
        }
    }
}

@Composable
private fun MiuixProviderGuideSections(
    sections: List<ProviderGuideSection>,
    performHaptic: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = Modifier.padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        sections.forEach { section ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                section.title?.let {
                    MiuixText(
                        text = it,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
                section.steps.forEachIndexed { index, step ->
                    Row(verticalAlignment = Alignment.Top) {
                        MiuixText(
                            text = "${index + 1}.",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MiuixTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MiuixText(
                                text = step.text,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            if (step.link != null && step.linkLabel != null) {
                                MiuixText(
                                    text = step.linkLabel,
                                    modifier = Modifier.clickable {
                                        performHaptic()
                                        uriHandler.openUri(step.link)
                                    },
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Md3eProviderGuideSections(
    sections: List<ProviderGuideSection>,
    performHaptic: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = Modifier.padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        sections.forEach { section ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                section.title?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                section.steps.forEachIndexed { index, step ->
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = "${index + 1}.",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = step.text,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (step.link != null && step.linkLabel != null) {
                                Text(
                                    text = step.linkLabel,
                                    modifier = Modifier.clickable {
                                        performHaptic()
                                        uriHandler.openUri(step.link)
                                    },
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun providerGuideSections(
    provider: OnlineRecognitionProvider,
): List<ProviderGuideSection> = when (provider) {
    OnlineRecognitionProvider.ZHIPU -> listOf(
        ProviderGuideSection(
            steps = listOf(
                ProviderGuideStep(
                    text = "打开智谱开放平台官网进行注册，并按照指示完成实名认证。",
                    linkLabel = "https://bigmodel.cn/",
                    link = "https://bigmodel.cn/",
                ),
                ProviderGuideStep(
                    text = "实名认证后，进入 API 管理页面。",
                    linkLabel = "https://bigmodel.cn/apikey/platform",
                    link = "https://bigmodel.cn/apikey/platform",
                ),
                ProviderGuideStep(
                    text = "点击右上角的“新建 key”按钮，填写备注名，将生成的密钥复制到上方输入框并选择模型即可使用。",
                ),
                ProviderGuideStep(
                    text = "推荐模型：GLM-4.6V-FlashX（最便宜而且速度最快）",
                ),
            ),
        ),
    )

    OnlineRecognitionProvider.MIMO -> listOf(
        ProviderGuideSection(
            steps = listOf(
                ProviderGuideStep(
                    text = "打开小米 MiMo 开放平台官网，并确认使用方式为 Token Plan 或按量计费。",
                    linkLabel = "https://platform.xiaomimimo.com/",
                    link = "https://platform.xiaomimimo.com/",
                ),
            ),
        ),
        ProviderGuideSection(
            title = "按量计费（钱包余额）",
            steps = listOf(
                ProviderGuideStep(
                    text = "注册并按照指示完成实名认证。实名认证成功后有 5 元按量计费赠金供测试。",
                ),
                ProviderGuideStep(
                    text = "实名认证后，进入 API Key 管理页面。",
                    linkLabel = "https://platform.xiaomimimo.com/console/api-keys",
                    link = "https://platform.xiaomimimo.com/console/api-keys",
                ),
                ProviderGuideStep(
                    text = "点击右上角的“新建 API key”按钮并填写备注名，将生成的密钥复制到上方输入框，计费方式选择“按量计费”，然后选择模型即可使用。",
                ),
            ),
        ),
        ProviderGuideSection(
            title = "Token Plan（套餐）",
            steps = listOf(
                ProviderGuideStep(
                    text = "登录后进入 Token Plan 管理页面。",
                    linkLabel = "https://platform.xiaomimimo.com/console/plan-manage",
                    link = "https://platform.xiaomimimo.com/console/plan-manage",
                ),
                ProviderGuideStep(
                    text = "在下方的专属 API key 处点击复制，将密钥粘贴到上方输入框，计费方式选择“Token Plan”，然后选择模型即可使用。",
                ),
            ),
        ),
    )

    OnlineRecognitionProvider.MINIMAX -> listOf(
        ProviderGuideSection(
            steps = listOf(
                ProviderGuideStep(
                    text = "打开 MiniMax 开放平台官网进行注册或登录，并按照指引完成实名认证。实名认证成功后赠送 15 元代金券。完成后请确认使用方式为按量计费或 Token Plan。",
                    linkLabel = "https://platform.minimaxi.com/console/",
                    link = "https://platform.minimaxi.com/console/",
                ),
            ),
        ),
        ProviderGuideSection(
            title = "按量计费",
            steps = listOf(
                ProviderGuideStep(
                    text = "进入账户管理页面，按照平台指引开通按量计费并获取 API Key。",
                    linkLabel = "https://platform.minimaxi.com/console/access",
                    link = "https://platform.minimaxi.com/console/access",
                ),
                ProviderGuideStep(
                    text = "将获取的 API Key 复制到上方输入框，然后选择模型即可使用。",
                ),
            ),
        ),
        ProviderGuideSection(
            title = "Token Plan（套餐）",
            steps = listOf(
                ProviderGuideStep(
                    text = "进入 Token Plan 页面，根据需要开通套餐并获取对应的 API Key。",
                    linkLabel = "https://platform.minimaxi.com/console/plan",
                    link = "https://platform.minimaxi.com/console/plan",
                ),
                ProviderGuideStep(
                    text = "将套餐对应的 API Key 复制到上方输入框，然后选择模型即可使用。",
                ),
            ),
        ),
    )

    OnlineRecognitionProvider.MOONSHOT -> listOf(
        ProviderGuideSection(
            steps = listOf(
                ProviderGuideStep(
                    text = "打开Kimi API 开放平台官网进行注册或登录，并按照指引完成实名认证。实名认证成功后赠送 15 元代金券。",
                    linkLabel = "https://platform.kimi.com/console/",
                    link = "https://platform.kimi.com/console/",
                ),
                ProviderGuideStep(
                    text = "进入 API Key 管理页面，创建并复制 API Key。",
                    linkLabel = "https://platform.kimi.com/console/api-keys",
                    link = "https://platform.kimi.com/console/api-keys",
                ),
                ProviderGuideStep(
                    text = "将获取的 API Key 复制到上方输入框，然后选择模型即可使用。",
                ),
            ),
        ),
    )

    OnlineRecognitionProvider.OPENCODE_GO -> listOf(
        ProviderGuideSection(
            steps = listOf(
                ProviderGuideStep(
                    text = "通过专属链接注册并订阅 OpenCode Go（约 $10/月）。使用此链接可额外获得 5 美金使用额度（不可叠加，仅抵消回血用）。",
                    linkLabel = "https://opencode.ai/go?ref=TGNQAJ1FDP",
                    link = "https://opencode.ai/go?ref=TGNQAJ1FDP",
                ),
                ProviderGuideStep(
                    text = "进入 OpenCode 账号页面，点击列表中的“API 密钥”，创建并复制你的 API Key。",
                    linkLabel = "https://opencode.ai/auth",
                    link = "https://opencode.ai/auth",
                ),
                ProviderGuideStep(
                    text = "由于部分模型不允许在中国提供服务，我们剔除了相关模型。",
                ),
                ProviderGuideStep(
                    text = "将 API Key 复制到上方输入框，然后选择模型即可使用。",
                ),
                ProviderGuideStep(
                    text = "Go 订阅有 5 小时、每周和每月用量限制，超过限制后可回退到 Zen 余额继续使用（需在控制台开启）。",
                ),
            ),
        ),
    )

    OnlineRecognitionProvider.DEEPSEEK -> listOf(
        ProviderGuideSection(
            steps = listOf(
                ProviderGuideStep(
                    text = "打开 DeepSeek 开放平台官网进行注册或登录。",
                    linkLabel = "https://platform.deepseek.com/",
                    link = "https://platform.deepseek.com/",
                ),
                ProviderGuideStep(
                    text = "进入 API Keys 页面，创建并复制你的 API Key。",
                    linkLabel = "https://platform.deepseek.com/api_keys",
                    link = "https://platform.deepseek.com/api_keys",
                ),
                ProviderGuideStep(
                    text = "将 API Key 复制到上方输入框，然后选择模型“DeepSeek V4 Flash Vision Exp”即可使用。",
                ),
            ),
        ),
    )

    else -> emptyList()
}

@Composable
private fun Md3eSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )
        content()
    }
}

@Composable
private fun SettingsCard(
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(contentPadding),
            content = content,
        )
    }
}

@Composable
private fun Md3eNpuDeviceInfoRow(label: String, value: String, maxLines: Int = Int.MAX_VALUE) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            modifier = Modifier.weight(1f, fill = false),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Md3eProviderDropdown(
    provider: OnlineRecognitionProvider,
    onSelected: (OnlineRecognitionProvider) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        Md3eDropdownAnchor(
            title = "供应商",
            selectedText = provider.displayName,
            expanded = expanded,
            selectedIcon = { OnlineRecognitionProviderIcon(provider, Modifier.size(28.dp)) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            OnlineRecognitionProvider.entries.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.displayName) },
                    leadingIcon = { OnlineRecognitionProviderIcon(item, Modifier.size(28.dp)) },
                    onClick = {
                        onSelected(item)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun Md3eModelDropdown(
    model: OnlineRecognitionModel,
    models: List<OnlineRecognitionModel>,
    summary: String = model.displayName,
    onSelected: (OnlineRecognitionModel) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (models.isNotEmpty()) expanded = !expanded },
    ) {
        Md3eDropdownAnchor(
            title = "模型",
            selectedText = summary,
            expanded = expanded,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            models.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.displayName) },
                    onClick = {
                        onSelected(item)
                        expanded = false
                    },
                )
            }
        }
    }
}

private fun modelDirectoryStatus(
    apiKeyCommitted: String,
    loading: Boolean,
    error: String?,
    modelsEmpty: Boolean,
): String? = when {
    apiKeyCommitted.isBlank() -> "填写 API 密钥并点击完成后自动获取模型列表"
    loading -> "正在获取模型…"
    error != null -> error
    modelsEmpty -> "该供应商没有符合识图要求的可用模型"
    else -> null
}

@Composable
private fun Md3eDropdown(
    title: String,
    selectedText: String,
    options: List<Pair<String, String>>,
    onSelected: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        Md3eDropdownAnchor(
            title = title,
            selectedText = selectedText,
            expanded = expanded,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (key, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onSelected(key)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun Md3eDropdownAnchor(
    title: String,
    selectedText: String,
    expanded: Boolean,
    modifier: Modifier = Modifier,
    selectedIcon: (@Composable () -> Unit)? = null,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.width(12.dp))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selectedIcon != null) {
                    selectedIcon()
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = selectedText,
                    modifier = Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
        }
    }
}

private object ApiKeyPasteMenuKey

private fun Modifier.apiKeyPasteContextMenu(
    canPaste: () -> Boolean,
    onPaste: () -> Unit,
): Modifier = filterTextContextMenuComponents { component ->
    component.key != TextContextMenuKeys.PasteKey || !canPaste()
}.appendTextContextMenuComponents {
    if (canPaste()) {
        item(
            key = ApiKeyPasteMenuKey,
            label = "粘贴",
        ) {
            onPaste()
            close()
        }
    }
}

private const val CUSTOM_PROVIDER_WARNING =
    "使用第三方供应商时，我们无法保证您的第三方供应商是否安全，请自行辨别。"

private const val CUSTOM_MODEL_RECOMMENDATION =
    "您应该使用多模态模型作为识别模型。为了保证使用体验，请选择参数量相对较小、" +
        "非思考模式下也足够聪明且速度较快的模型，如 GLM-V4.7-Flash、MiMo 2.5 等。"
