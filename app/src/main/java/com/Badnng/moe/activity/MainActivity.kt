package com.Badnng.moe.activity

import android.Manifest
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.content.ContextCompat
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.lifecycleScope
import com.Badnng.moe.R
import com.Badnng.moe.data.db.OrderDatabase
import com.Badnng.moe.helper.DailyExpressGroupingHelper
import com.Badnng.moe.helper.EdgeToEdgeHelper
import com.Badnng.moe.helper.StorageCleanupHelper
import com.Badnng.moe.privacy.PrivacyConsent
import com.Badnng.moe.recognition.OnlineRecognitionPreferences
import com.Badnng.moe.rules.RecognitionRuleEngine
import com.Badnng.moe.service.ScreenCaptureService
import com.Badnng.moe.ui.component.PrivacyConsentBottomSheet
import com.Badnng.moe.ui.miuix.rememberMiuixStyle
import com.Badnng.moe.ui.screen.HomeScreen
import com.Badnng.moe.ui.screen.OnboardingScreen
import com.Badnng.moe.ui.miuix.MiuixVisualEffectsPolicy
import com.Badnng.moe.ui.oobe.OOBE_HOME_ENTER_MILLIS
import com.Badnng.moe.ui.oobe.OobeActivityTransition
import com.Badnng.moe.ui.oobe.OobeHomeReadiness
import com.Badnng.moe.ui.oobe.OobeHomeSpringEasing
import com.Badnng.moe.ui.oobe.OobeSinOutEasing
import com.Badnng.moe.ui.oobe.OobeVisualBackend
import com.Badnng.moe.ui.oobe.OobeVisualBackendResolver
import com.Badnng.moe.ui.oobe.homeToOobeTransform
import com.Badnng.moe.ui.oobe.oobeToHomeTransform
import com.Badnng.moe.ui.theme.MD3E_MONET_ENABLED_KEY
import com.Badnng.moe.ui.theme.MIUIX_MONET_ENABLED_KEY
import com.Badnng.moe.ui.theme.澎湃记Theme
import com.Badnng.moe.helper.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    var intentToProcess by mutableStateOf<Intent?>(null)
    private var widgetHomeGeneration by mutableIntStateOf(0)
    private lateinit var projectionManager: MediaProjectionManager
    private var isFromNotification = false
    private lateinit var settingsPrefs: SharedPreferences
    private var showOnboarding by mutableStateOf(false)
    private var homeWarmupAllowed by mutableStateOf(false)
    private var startupMaintenanceScheduled = false
    private var hideOnboardingForHome by mutableStateOf(false)
    private var onboardingLaunchInProgress by mutableStateOf(false)
    private var onboardingUsesHyperOsTransition = false
    private var onboardingReturnPending = false
    private var onboardingReturnTransitionStarted = false
    private var onboardingSourcePreRevealed = false
    private var onboardingLaunchGeneration = 0
    private var onboardingWelcomeSinkMode by mutableStateOf(WelcomeSinkMode.Hidden)
    private var onboardingReturnPreRevealJob: Job? = null
    private var onboardingReturnTimeoutJob: Job? = null
    private var onboardingSourceView: View? = null
    private var homeRevealGeneration by mutableIntStateOf(0)
    private val settingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "theme_mode" || key == "amoled_pure_black") {
            EdgeToEdgeHelper.applyGestureEdgeToEdge(this)
        }
    }

    private val captureLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val serviceIntent = Intent(this, ScreenCaptureService::class.java).apply {
                putExtra("resultCode", result.resultCode)
                putExtra("data", result.data)
            }
            ContextCompat.startForegroundService(this, serviceIntent)
            lifecycleScope.launch {
                delay(500)
                moveTaskToBack(true)
            }
        }
    }

    private val onboardingContentLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        when (result.resultCode) {
            OnboardingContentActivity.RESULT_SHOW_COMPLETION -> {
                cancelOnboardingReturnJobs()
                onboardingUsesHyperOsTransition = false
                onboardingReturnPending = false
                onboardingReturnTransitionStarted = false
                onboardingSourcePreRevealed = false
                onboardingWelcomeSinkMode = WelcomeSinkMode.Hidden
                releaseOnboardingSource()
                launchOnboardingCompletion()
            }
            RESULT_OK -> {
                cancelOnboardingReturnJobs()
                onboardingUsesHyperOsTransition = false
                onboardingReturnPending = false
                onboardingReturnTransitionStarted = false
                onboardingSourcePreRevealed = false
                onboardingWelcomeSinkMode = WelcomeSinkMode.Hidden
                completeOnboarding()
                onboardingSourceView = null
                onboardingLaunchInProgress = false
            }
            else -> handleOnboardingContentCancelled()
        }
    }

    private val onboardingCompletionLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            completeOnboarding()
            onboardingSourceView = null
            onboardingLaunchInProgress = false
        } else {
            restoreOnboardingAfterExit()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.Badnng.moe.helper.AppLogger.app("MainActivity onCreate")
        EdgeToEdgeHelper.applyGestureEdgeToEdge(this)
        settingsPrefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        if (
            !settingsPrefs.contains("theme_mode") ||
            !settingsPrefs.contains(MD3E_MONET_ENABLED_KEY) ||
            !settingsPrefs.contains(MIUIX_MONET_ENABLED_KEY)
        ) {
            settingsPrefs.edit().apply {
                if (!settingsPrefs.contains("theme_mode")) {
                    putString("theme_mode", "system")
                }
                if (!settingsPrefs.contains(MD3E_MONET_ENABLED_KEY)) {
                    putBoolean(MD3E_MONET_ENABLED_KEY, true)
                }
                if (!settingsPrefs.contains(MIUIX_MONET_ENABLED_KEY)) {
                    putBoolean(MIUIX_MONET_ENABLED_KEY, false)
                }
            }.apply()
        }
        settingsPrefs.registerOnSharedPreferenceChangeListener(settingsListener)

        // 检查是否从通知进入
        isFromNotification = intent?.getBooleanExtra("from_notification", false) == true

        // 启动保活服务（仅在开启时）
        val keepAlivePrefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        // 只读取开关偏好，避免在 setContent 前构造 XMS SDK。
        val wearableSyncEnabled = getSharedPreferences("wearable_sync", Context.MODE_PRIVATE)
            .getBoolean("wearable_sync_enabled", false)
        val shouldStartKeepAlive = keepAlivePrefs
            .getBoolean("persistent_notification_enabled", false) || wearableSyncEnabled

        projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        widgetHomeGeneration = savedInstanceState?.getInt("widget_home_generation") ?: 0
        processHomeIntent(intent)

        val shouldShowOnboarding =
            !settingsPrefs.getBoolean("onboarding_completed", false) ||
                settingsPrefs.getBoolean("show_onboarding_on_next_launch", false)
        showOnboarding = shouldShowOnboarding
        homeWarmupAllowed = !shouldShowOnboarding
        if (shouldShowOnboarding) OobeHomeReadiness.reset() else scheduleStartupMaintenance()

        lifecycleScope.launch {
            OobeHomeReadiness.welcomeSourceReleaseRequested.collectLatest { requested ->
                if (requested && showOnboarding) releaseOnboardingSource()
            }
        }

        lifecycleScope.launch {
            OobeHomeReadiness.welcomeSinkDismissRequests.collect {
                if (showOnboarding && !hideOnboardingForHome && onboardingLaunchInProgress) {
                    onboardingReturnPending = true
                    beginOnboardingWelcomeSinkDismiss()
                    scheduleOnboardingReturnRevealIfNeeded(fromTransitionStart = false)
                }
            }
        }

        if (!shouldShowOnboarding && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        setContent {
            val homeScale = remember { Animatable(1f) }
            val homeAlpha = remember { Animatable(1f) }
            var startedRevealGeneration by remember { mutableIntStateOf(0) }
            val homeReadinessScope = rememberCoroutineScope()
            val homeLaidOut = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

            val isMiuixStyle = rememberMiuixStyle()
            val hapticFeedback = LocalHapticFeedback.current
            val performHaptic: () -> Unit = {
                if (settingsPrefs.getBoolean("haptic_enabled", true)) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
            var showPolicyConsent by remember { mutableStateOf(false) }
            var policyUpdateChecked by remember { mutableStateOf(false) }

            LaunchedEffect(showOnboarding) {
                if (!showOnboarding && !policyUpdateChecked) {
                    policyUpdateChecked = true
                    if (PrivacyConsent.hasPolicyUpdate(settingsPrefs)) {
                        showPolicyConsent = true
                    }
                }
            }

            LaunchedEffect(showOnboarding) {
                if (showOnboarding && !homeWarmupAllowed) {
                    delay(2400L)
                    homeWarmupAllowed = true
                }
            }

            LaunchedEffect(homeWarmupAllowed) {
                if (homeWarmupAllowed) {
                    scheduleStartupMaintenance()
                }
            }

            LaunchedEffect(homeRevealGeneration) {
                if (homeRevealGeneration == 0) return@LaunchedEffect
                homeScale.snapTo(1.4f)
                homeAlpha.snapTo(0f)
                startedRevealGeneration = homeRevealGeneration
                coroutineScope {
                    launch {
                        delay(60L)
                        homeAlpha.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = 230,
                                easing = OobeSinOutEasing,
                            ),
                        )
                    }
                    launch {
                        homeScale.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = OOBE_HOME_ENTER_MILLIS,
                                easing = OobeHomeSpringEasing,
                            ),
                        )
                    }
                }
            }

            val welcomeSinkProgress = remember { Animatable(0f) }

            LaunchedEffect(onboardingWelcomeSinkMode) {
                when (onboardingWelcomeSinkMode) {
                    WelcomeSinkMode.Hidden -> welcomeSinkProgress.snapTo(0f)
                    WelcomeSinkMode.Active -> welcomeSinkProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 320,
                            easing = FastOutSlowInEasing,
                        ),
                    )
                    WelcomeSinkMode.Dismissing -> {
                        val current = welcomeSinkProgress.value.coerceIn(0f, 1f)
                        if (current <= 0.003f) {
                            welcomeSinkProgress.snapTo(0f)
                        } else {
                            val durationMillis = (220f * current).toInt().coerceIn(80, 220)
                            welcomeSinkProgress.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(
                                    durationMillis = durationMillis,
                                    easing = LinearOutSlowInEasing,
                                ),
                            )
                        }
                    }
                }
            }

            Box(Modifier.fillMaxSize()) {
                澎湃记Theme {
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val waitingForReveal =
                                    homeRevealGeneration > startedRevealGeneration
                                alpha = if (waitingForReveal) 0f else homeAlpha.value
                                val scale = if (waitingForReveal) 1.4f else homeScale.value
                                scaleX = scale
                                scaleY = scale
                            }
                            .then(
                                if (showOnboarding) {
                                    Modifier.clearAndSetSemantics { }
                                } else {
                                    Modifier
                                },
                            ),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        // 首次冷启动展示 OOBE 欢迎动画时，等入场动画结束后再组合主页，
                        // 避免主页视图树与数据库初始化和欢迎动画争抢主线程与 GPU。
                        if (!showOnboarding || homeWarmupAllowed) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .onSizeChanged { size ->
                                        if (size.width > 0 &&
                                            size.height > 0 &&
                                            homeLaidOut.compareAndSet(false, true)
                                        ) {
                                            homeReadinessScope.launch {
                                                withFrameNanos { }
                                                withFrameNanos { }
                                                OobeHomeReadiness.markReady()
                                            }
                                        }
                                    },
                            ) {
                                // 小组件要求回到主页：为两套 UI 统一重建主页局部导航状态，
                                // 不改各自的详情栈、Pager 或大屏布局逻辑。
                                key(widgetHomeGeneration) {
                                    HomeScreen(intentToProcess = intentToProcess)
                                }
                            }
                        }
                    }

                    PrivacyConsentBottomSheet(
                        show = showPolicyConsent,
                        isMiuix = isMiuixStyle,
                        title = "隐私政策已更新",
                        confirmLabel = "同意并继续",
                        onDismiss = {
                            performHaptic()
                            showPolicyConsent = false
                            // 未重新同意 → 撤销同意并关闭在线识别与联网更新
                            PrivacyConsent.revoke(settingsPrefs)
                            settingsPrefs.edit()
                                .putString(
                                    OnlineRecognitionPreferences.MODE_KEY,
                                    OnlineRecognitionPreferences.MODE_OFFLINE,
                                )
                                .apply()
                            Toast.makeText(
                                applicationContext,
                                "已撤销同意，在线识别与联网更新已关闭",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onConfirm = {
                            performHaptic()
                            showPolicyConsent = false
                            PrivacyConsent.accept(settingsPrefs)
                            Toast.makeText(
                                applicationContext,
                                "已重新同意《澎湃记用户协议与隐私说明》",
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    )
                }

                AnimatedContent(
                    targetState = showOnboarding,
                    label = "onboarding_transition",
                    transitionSpec = {
                        if (initialState && !targetState) {
                            oobeToHomeTransform()
                        } else {
                            homeToOobeTransform()
                        }
                    },
                ) { isOnboarding ->
                    if (isOnboarding) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(if (hideOnboardingForHome) 0f else 1f),
                        ) {
                            if (!hideOnboardingForHome) {
                                OnboardingScreen(
                                    onComplete = {
                                        completeOnboarding()
                                    },
                                    welcomeEnabled = !onboardingLaunchInProgress,
                                    onWelcomeStart = ::launchOnboardingContent,
                                    onWelcomeIntroFinished = {
                                        homeWarmupAllowed = true
                                    },
                                    welcomeSinkProgress = { welcomeSinkProgress.value },
                                )
                            }
                        }
                    } else {
                        Box(Modifier.fillMaxSize())
                    }
                }
            }
        }

        // 让主页先完成首帧，再启动前台保活服务；服务内的 XMS 恢复逻辑本身也在后台执行。
        if (shouldStartKeepAlive) {
            window.decorView.postOnAnimation {
                if (!isFinishing && !isDestroyed) {
                    com.Badnng.moe.service.KeepAliveService.start(this)
                }
            }
        }
    }

    private fun scheduleStartupMaintenance() {
        if (startupMaintenanceScheduled) return
        startupMaintenanceScheduled = true
        lifecycleScope.launch(Dispatchers.IO) {
            // 初始化规则引擎
            RecognitionRuleEngine.initialize(applicationContext)
            Log.d("RuleEngine", "规则引擎初始化完成")

            // 启动在线规则自动更新
            com.Badnng.moe.rules.RuleAutoUpdateManager.start(applicationContext)

            StorageCleanupHelper.runStartupCleanup(applicationContext)
            runCatching {
                val db = OrderDatabase.getDatabase(applicationContext)
                DailyExpressGroupingHelper.regroupPendingExpressByDay(
                    orderDao = db.orderDao(),
                    groupDao = db.orderGroupDao(),
                    context = applicationContext
                )
            }
        }
    }

    private fun launchOnboardingContent(source: View) {
        if (onboardingLaunchInProgress || isFinishing || isDestroyed) return
        cancelOnboardingReturnJobs()
        val launchGeneration = ++onboardingLaunchGeneration
        homeWarmupAllowed = true
        onboardingLaunchInProgress = true
        onboardingUsesHyperOsTransition = false
        onboardingReturnPending = false
        onboardingReturnTransitionStarted = false
        onboardingSourcePreRevealed = false
        onboardingSourceView = source
        val backend = OobeVisualBackendResolver.resolve(applicationContext)
        OobeActivityTransition.createLaunchOptions(
            activity = this,
            source = source,
            useHyperOsTransition = MiuixVisualEffectsPolicy
                .allowsOobeArrowTransition(applicationContext),
            hyperOsBlurEnabled = backend == OobeVisualBackend.HyperOsEnhanced,
            isActiveLaunch = { launchGeneration == onboardingLaunchGeneration },
            shouldKeepSourceHidden = {
                !onboardingSourcePreRevealed &&
                    (onboardingLaunchInProgress || hideOnboardingForHome || !showOnboarding)
            },
            onLaunchStarted = {
                if (!hideOnboardingForHome && showOnboarding && !onboardingReturnPending) {
                    onboardingWelcomeSinkMode = WelcomeSinkMode.Active
                }
            },
            onReturnStarted = {
                onboardingReturnPending = true
                beginOnboardingWelcomeSinkDismiss()
                scheduleOnboardingReturnRevealIfNeeded(fromTransitionStart = true)
            },
            onReturnFinished = {
                if (!hideOnboardingForHome && showOnboarding && (onboardingReturnPending || onboardingLaunchInProgress)) {
                    finishOnboardingReturn(snapSinkToZero = false)
                }
            },
        ) { options, usesHyperOsCallbacks ->
            if (launchGeneration != onboardingLaunchGeneration) return@createLaunchOptions
            if (isFinishing || isDestroyed) {
                restoreOnboardingLaunchState()
                return@createLaunchOptions
            }
            onboardingUsesHyperOsTransition = usesHyperOsCallbacks
            runCatching {
                val intent = Intent(this, OnboardingContentActivity::class.java)
                if (options != null) {
                    onboardingContentLauncher.launch(intent, RawActivityOptionsCompat(options))
                } else {
                    onboardingContentLauncher.launch(intent)
                }
                if (!usesHyperOsCallbacks && !onboardingReturnPending) {
                    onboardingWelcomeSinkMode = WelcomeSinkMode.Active
                }
            }.onFailure {
                restoreOnboardingLaunchState()
            }
        }
    }

    private fun launchOnboardingCompletion() {
        runCatching {
            onboardingCompletionLauncher.launch(
                Intent(this, OnboardingCompleteActivity::class.java),
            )
            @Suppress("DEPRECATION")
            overridePendingTransition(
                R.anim.oobe_page_enter_right,
                R.anim.oobe_page_exit_left,
            )
        }.onFailure {
            restoreOnboardingAfterExit()
        }
    }

    private fun beginOnboardingWelcomeSinkDismiss() {
        if (onboardingWelcomeSinkMode == WelcomeSinkMode.Active) {
            onboardingWelcomeSinkMode = WelcomeSinkMode.Dismissing
        }
    }

    private fun handleOnboardingContentCancelled() {
        OobeHomeReadiness.restoreWelcomeSource()
        hideOnboardingForHome = false
        beginOnboardingWelcomeSinkDismiss()
        if (!onboardingUsesHyperOsTransition) {
            finishOnboardingReturn(snapSinkToZero = false)
            return
        }
        onboardingReturnPending = true
        // HyperOS 返回转场前段继续隐藏源箭头以避免双箭头叠加；
        // 卡片收缩落位后由 scheduleOnboardingReturnRevealIfNeeded 在浮层下方提前恢复可见，
        // 避免等待异步 onReturnFinished/超时才重绘导致浮层撤掉后出现 1~3 帧空白闪烁。
        if (!onboardingSourcePreRevealed) {
            hideOnboardingSource()
        }
        scheduleOnboardingReturnRevealIfNeeded(fromTransitionStart = false)
    }

    private fun scheduleOnboardingReturnRevealIfNeeded(fromTransitionStart: Boolean) {
        if (!onboardingUsesHyperOsTransition || !onboardingLaunchInProgress || hideOnboardingForHome || !showOnboarding) {
            return
        }
        val launchGeneration = onboardingLaunchGeneration
        val durationScale = ValueAnimator.getDurationScale()
        if (durationScale <= 0f) {
            finishOnboardingReturn(snapSinkToZero = false)
            return
        }
        val reanchorToTransitionStart = fromTransitionStart && !onboardingReturnTransitionStarted
        if (reanchorToTransitionStart) {
            onboardingReturnTransitionStarted = true
            cancelOnboardingReturnJobs()
        }
        val useTransitionAnchor = onboardingReturnTransitionStarted
        if (!onboardingSourcePreRevealed && onboardingReturnPreRevealJob == null) {
            val baseDelayMs = if (useTransitionAnchor) {
                ONBOARDING_RETURN_PREREVEAL_DELAY_MS
            } else {
                ONBOARDING_RETURN_PREREVEAL_FALLBACK_DELAY_MS
            }
            val preRevealDelayMs = (baseDelayMs * durationScale)
                .toLong()
                .coerceIn(60L, 4000L)
            onboardingReturnPreRevealJob = lifecycleScope.launch {
                delay(preRevealDelayMs)
                if (
                    launchGeneration == onboardingLaunchGeneration &&
                    onboardingReturnPending &&
                    !hideOnboardingForHome &&
                    showOnboarding
                ) {
                    onboardingSourcePreRevealed = true
                    restoreOnboardingSourceVisibility()
                }
            }
        }
        if (onboardingReturnTimeoutJob == null) {
            val baseTimeoutMs = if (useTransitionAnchor) {
                ONBOARDING_RETURN_TIMEOUT_MS
            } else {
                ONBOARDING_RETURN_TIMEOUT_FALLBACK_MS
            }
            val timeoutMs = (baseTimeoutMs * durationScale)
                .toLong()
                .coerceIn(200L, 6000L)
            onboardingReturnTimeoutJob = lifecycleScope.launch {
                delay(timeoutMs)
                if (launchGeneration == onboardingLaunchGeneration && onboardingLaunchInProgress) {
                    finishOnboardingReturn(snapSinkToZero = false)
                }
            }
        }
    }

    private fun finishOnboardingReturn(snapSinkToZero: Boolean) {
        restoreOnboardingAfterExit(snapSinkToZero = snapSinkToZero)
    }

    private fun cancelOnboardingReturnJobs() {
        onboardingReturnPreRevealJob?.cancel()
        onboardingReturnPreRevealJob = null
        onboardingReturnTimeoutJob?.cancel()
        onboardingReturnTimeoutJob = null
    }

    private fun restoreOnboardingAfterExit(snapSinkToZero: Boolean = true) {
        cancelOnboardingReturnJobs()
        onboardingUsesHyperOsTransition = false
        onboardingReturnPending = false
        onboardingReturnTransitionStarted = false
        onboardingSourcePreRevealed = false
        if (snapSinkToZero) {
            onboardingWelcomeSinkMode = WelcomeSinkMode.Hidden
        } else {
            beginOnboardingWelcomeSinkDismiss()
        }
        OobeHomeReadiness.restoreWelcomeSource()
        hideOnboardingForHome = false
        restoreOnboardingSourceVisibility()
        onboardingSourceView = null
        onboardingLaunchInProgress = false
    }

    private fun restoreOnboardingLaunchState() {
        cancelOnboardingReturnJobs()
        onboardingUsesHyperOsTransition = false
        onboardingReturnPending = false
        onboardingReturnTransitionStarted = false
        onboardingSourcePreRevealed = false
        onboardingWelcomeSinkMode = WelcomeSinkMode.Hidden
        restoreOnboardingSourceVisibility()
        onboardingSourceView = null
        onboardingLaunchInProgress = false
    }

    private fun restoreOnboardingSourceVisibility() {
        onboardingSourceView?.let { source ->
            (source.tag as? View)?.let { container ->
                if (container.visibility != View.VISIBLE) container.visibility = View.VISIBLE
            }
            if (source.visibility != View.VISIBLE) source.visibility = View.VISIBLE
        }
    }

    private fun hideOnboardingSource() {
        onboardingSourceView?.let { source ->
            (source.tag as? View)?.let { container ->
                if (container.visibility != View.INVISIBLE) container.visibility = View.INVISIBLE
            }
            if (source.visibility != View.INVISIBLE) source.visibility = View.INVISIBLE
        }
    }

    private fun releaseOnboardingSource() {
        hideOnboardingSource()
        onboardingSourceView = null
        hideOnboardingForHome = true
    }

    private fun completeOnboarding() {
        cancelOnboardingReturnJobs()
        onboardingUsesHyperOsTransition = false
        onboardingReturnPending = false
        onboardingReturnTransitionStarted = false
        onboardingSourcePreRevealed = false
        onboardingWelcomeSinkMode = WelcomeSinkMode.Hidden
        hideOnboardingSource()
        hideOnboardingForHome = true
        if (showOnboarding) homeRevealGeneration += 1
        settingsPrefs.edit()
            .putBoolean("onboarding_completed", true)
            .putBoolean("show_onboarding_on_next_launch", false)
            .apply()
        showOnboarding = false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        processHomeIntent(intent)
        AppLogger.app("MainActivity onNewIntent, fromNotification=${intent?.getBooleanExtra("from_notification", false)}")
        // 检查是否从通知进入
        isFromNotification = intent?.getBooleanExtra("from_notification", false) == true
    }

    override fun onResume() {
        super.onResume()
        AppLogger.app("MainActivity onResume")
        EdgeToEdgeHelper.applyGestureEdgeToEdge(this)
        if (settingsPrefs.getBoolean("persistent_notification_enabled", true)) {
            com.Badnng.moe.service.KeepAliveService.hideNotification(this)
        }
    }

    override fun onPause() {
        super.onPause()
        if (settingsPrefs.getBoolean("persistent_notification_enabled", true)) {
            com.Badnng.moe.service.KeepAliveService.showNotification(this)
        }
    }

    override fun onDestroy() {
        if (::settingsPrefs.isInitialized) {
            settingsPrefs.unregisterOnSharedPreferenceChangeListener(settingsListener)
        }
        com.Badnng.moe.helper.AppLogger.app("MainActivity onDestroy")
        com.Badnng.moe.helper.AppLogger.flush()
        super.onDestroy()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        AppLogger.app("MainActivity onUserLeaveHint, fromNotification=$isFromNotification")
        // 从通知进入后，按 Home 键离开时从最近任务移除
        if (isFromNotification) {
            finishAndRemoveTask()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("widget_home_generation", widgetHomeGeneration)
        super.onSaveInstanceState(outState)
        outState.putBoolean("isFromNotification", isFromNotification)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        isFromNotification = savedInstanceState.getBoolean("isFromNotification", false)
    }

    private fun processHomeIntent(incoming: Intent?) {
        if (incoming?.getBooleanExtra(com.Badnng.moe.widget.OrderWidgetNavigation.OPEN_HOME, false) == true) {
            widgetHomeGeneration += 1
            isFromNotification = false
            com.Badnng.moe.ui.component.BlurState.hide()
            incoming.removeExtra(com.Badnng.moe.widget.OrderWidgetNavigation.OPEN_HOME)
            com.Badnng.moe.widget.OrderWidgetNavigation.haptic(this)
            intentToProcess = null
        } else {
            intentToProcess = incoming
        }
    }

    fun isFromNotification(): Boolean = isFromNotification

    // 外部跳转（如身份码）前调用，避免 onUserLeaveHint 抢先把任务移除导致跳转失败。
    fun clearNotificationLaunchState() {
        isFromNotification = false
    }

    private class RawActivityOptionsCompat(
        private val options: Bundle,
    ) : ActivityOptionsCompat() {
        override fun toBundle(): Bundle = options
    }

    private enum class WelcomeSinkMode {
        Hidden,
        Active,
        Dismissing,
    }

    private companion object {
        const val ONBOARDING_RETURN_PREREVEAL_DELAY_MS = 290L
        const val ONBOARDING_RETURN_PREREVEAL_FALLBACK_DELAY_MS = 350L
        const val ONBOARDING_RETURN_TIMEOUT_MS = 550L
        const val ONBOARDING_RETURN_TIMEOUT_FALLBACK_MS = 620L
    }
}

