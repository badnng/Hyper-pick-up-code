package com.Badnng.moe.ui.theme

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.OnBackInvokedDefaultInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import com.Badnng.moe.helper.BrandIconResolver
import com.Badnng.moe.ui.LocalAppUi
import com.Badnng.moe.ui.LocalIsMiuixUi
import com.Badnng.moe.ui.component.LocalBrandIconRevision
import com.Badnng.moe.ui.md3eAppUi
import com.Badnng.moe.ui.miuixAppUi
import com.Badnng.moe.ui.oobe.uiStyleSwitchTransform
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.ThemeController
import com.Badnng.moe.ui.miuix.ProvideNormalizedDisplayCutoutInsets
import top.yukonga.miuix.kmp.utils.MiuixIndication

private const val MIUIX_UI_STYLE = "miuix"
private const val MD3E_UI_STYLE = "md3e"
internal const val MD3E_MONET_ENABLED_KEY = "monet_enabled"
internal const val MIUIX_MONET_ENABLED_KEY = "miuix_monet_enabled"

val LocalReducedMotion = staticCompositionLocalOf { false }

enum class Md3eWindowWidthClass {
    Compact,
    Medium,
    Expanded,
}

@Composable
fun rememberMd3eWindowWidthClass(): Md3eWindowWidthClass {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return when {
        widthDp >= 840 -> Md3eWindowWidthClass.Expanded
        widthDp >= 600 -> Md3eWindowWidthClass.Medium
        else -> Md3eWindowWidthClass.Compact
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> rememberExpressiveSpatialSpec(fast: Boolean = false): FiniteAnimationSpec<T> {
    if (LocalReducedMotion.current) return snap()
    val scheme = MaterialTheme.motionScheme
    return if (fast) scheme.fastSpatialSpec() else scheme.defaultSpatialSpec()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> rememberExpressiveEffectsSpec(fast: Boolean = false): FiniteAnimationSpec<T> {
    if (LocalReducedMotion.current) return snap()
    val scheme = MaterialTheme.motionScheme
    return if (fast) scheme.fastEffectsSpec() else scheme.defaultEffectsSpec()
}

private data class UiStyleScene(
    val style: String,
    val generation: Int,
) {
    val isMiuix: Boolean get() = style == MIUIX_UI_STYLE
}

private fun normalizedUiStyle(value: String?): String =
    if (value == MD3E_UI_STYLE) MD3E_UI_STYLE else MIUIX_UI_STYLE

@Composable
fun 澎湃记Theme(
    transparentBackground: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val brandIconRevision by BrandIconResolver.iconRevision.collectAsStateWithLifecycle()
    val reducedMotion = remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }

    var themeMode by remember { mutableStateOf(prefs.getString("theme_mode", "system")) }
    var md3eMonetEnabled by remember {
        mutableStateOf(prefs.getBoolean(MD3E_MONET_ENABLED_KEY, true))
    }
    var miuixMonetEnabled by remember {
        mutableStateOf(prefs.getBoolean(MIUIX_MONET_ENABLED_KEY, false))
    }
    var amoledPureBlack by remember { mutableStateOf(prefs.getBoolean("amoled_pure_black", false)) }
    var seedColorInt by remember { mutableIntStateOf(prefs.getInt("theme_color", Color(0xFF6750A4).toArgb())) }
    val uiStyleState = remember {
        mutableStateOf(normalizedUiStyle(prefs.getString("ui_style", MIUIX_UI_STYLE)))
    }
    val uiStyleGeneration = remember { mutableIntStateOf(0) }
    var keyColorIndex by remember { mutableIntStateOf(prefs.getInt("key_color_index", 0)) }
    var predictiveBackEnabled by remember {
        mutableStateOf(prefs.getBoolean("predictive_back_enabled", true))
    }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
            when (key) {
                "theme_mode" -> themeMode = p.getString(key, "system")
                MD3E_MONET_ENABLED_KEY -> {
                    md3eMonetEnabled = p.getBoolean(key, true)
                }
                MIUIX_MONET_ENABLED_KEY -> {
                    miuixMonetEnabled = p.getBoolean(key, false)
                }
                "amoled_pure_black" -> amoledPureBlack = p.getBoolean(key, false)
                "theme_color" -> seedColorInt = p.getInt(key, Color(0xFF6750A4).toArgb())
                "ui_style" -> {
                    val nextStyle = normalizedUiStyle(p.getString(key, MIUIX_UI_STYLE))
                    if (nextStyle != uiStyleState.value) {
                        uiStyleState.value = nextStyle
                        uiStyleGeneration.intValue++
                    }
                }
                "key_color_index" -> keyColorIndex = p.getInt(key, 0)
                "predictive_back_enabled" -> predictiveBackEnabled = p.getBoolean(key, true)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    val darkTheme = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> isSystemInDarkTheme()
    }

    // ─── Miuix Key Color 预设（提前定义，供 Material3 和 Miuix 共用）───
    val selectedMiuixKeyColor = MiuixKeyColorPresets.getOrNull(keyColorIndex)
    val miuixKeyColor = if (miuixMonetEnabled) selectedMiuixKeyColor else null

    // ─── 双套 ColorScheme：MD3E 与 Miuix 共享同一次 Monet 取色 ───
    // 冷启动路径上 dynamic*ColorScheme() 与 seedToColorScheme() 都不便宜，而这两套主题原先会
    // 各自调用一次 Monet（两套都开时算两遍）。这里按真正影响结果的输入 remember：
    // 共享的 dynamic scheme 只算一次，两套 ColorScheme 各自从它派生，不再随任意重组重算。
    val monetSchemeInUse = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        (md3eMonetEnabled || (miuixMonetEnabled && selectedMiuixKeyColor == null))
    val sharedDynamicColorScheme = remember(context, darkTheme, monetSchemeInUse) {
        if (monetSchemeInUse) {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            null
        }
    }
    val md3eColorScheme = remember(
        sharedDynamicColorScheme,
        md3eMonetEnabled,
        seedColorInt,
        darkTheme,
        amoledPureBlack,
    ) {
        val dynamicColorScheme = if (md3eMonetEnabled) sharedDynamicColorScheme else null
        (dynamicColorScheme ?: ColorGenerator.seedToColorScheme(
            seedColor = seedColorInt,
            isDark = darkTheme,
        )).withAmoledPureBlack(darkTheme && amoledPureBlack)
    }
    val miuixMaterialSeed = if (miuixMonetEnabled && selectedMiuixKeyColor != null) {
        selectedMiuixKeyColor.toArgb()
    } else {
        MiuixThemePreviewColors.DefaultMiuixSeed.toArgb()
    }
    val miuixMaterialColorScheme = remember(
        sharedDynamicColorScheme,
        miuixMonetEnabled,
        selectedMiuixKeyColor,
        miuixMaterialSeed,
        darkTheme,
        amoledPureBlack,
    ) {
        val dynamicColorScheme = if (miuixMonetEnabled && selectedMiuixKeyColor == null) {
            sharedDynamicColorScheme
        } else {
            null
        }
        (dynamicColorScheme ?: ColorGenerator.seedToColorScheme(
            seedColor = miuixMaterialSeed,
            isDark = darkTheme,
        )).withAmoledPureBlack(darkTheme && amoledPureBlack)
    }

    // ─── Miuix ThemeController ───
    val miuixColorSchemeMode = when {
        miuixMonetEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            when (themeMode) {
                "light" -> ColorSchemeMode.MonetLight
                "dark" -> ColorSchemeMode.MonetDark
                else -> ColorSchemeMode.MonetSystem
            }
        }
        else -> when (themeMode) {
            "light" -> ColorSchemeMode.Light
            "dark" -> ColorSchemeMode.Dark
            else -> ColorSchemeMode.System
        }
    }

    // 使用 remember + keys 重建 ThemeController
    val miuixController = remember(miuixColorSchemeMode, miuixKeyColor, darkTheme) {
        ThemeController(
            colorSchemeMode = miuixColorSchemeMode,
            keyColor = miuixKeyColor,
            isDark = darkTheme
        )
    }

    val targetScene = remember(uiStyleState.value, uiStyleGeneration.intValue) {
        UiStyleScene(
            style = uiStyleState.value,
            generation = uiStyleGeneration.intValue,
        )
    }
    val styleTransition = updateTransition(
        targetState = targetScene,
        label = "ui_style_transition",
    )
    val transitionBackground = if (targetScene.isMiuix) {
        if (darkTheme) Color(0xFF101114) else Color(0xFFF7F7FA)
    } else {
        md3eColorScheme.background
    }

    CompositionLocalProvider(
        LocalReducedMotion provides reducedMotion,
        LocalBrandIconRevision provides brandIconRevision,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (transparentBackground) {
                        Modifier
                    } else {
                        Modifier.background(transitionBackground)
                    },
                ),
        ) {
            styleTransition.AnimatedContent(
                modifier = Modifier
                    .fillMaxSize(),
                transitionSpec = {
                    uiStyleSwitchTransform() using SizeTransform(clip = false)
                },
            ) { scene ->
                key(scene.generation) {
                    AppUiStyleTheme(
                        isMiuix = scene.isMiuix,
                        materialColorScheme = if (scene.isMiuix) {
                            miuixMaterialColorScheme
                        } else {
                            md3eColorScheme
                        },
                        miuixController = miuixController,
                        predictiveBackEnabled = predictiveBackEnabled,
                        content = content,
                    )
                }
            }
        }
    }
}

private fun ColorScheme.withAmoledPureBlack(enabled: Boolean): ColorScheme =
    if (enabled) {
        copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
        )
    } else {
        this
    }

@Composable
private fun AppUiStyleTheme(
    isMiuix: Boolean,
    materialColorScheme: ColorScheme,
    miuixController: ThemeController,
    predictiveBackEnabled: Boolean,
    content: @Composable () -> Unit,
) {
    val appUi = if (isMiuix) miuixAppUi else md3eAppUi

    CompositionLocalProvider(
        LocalAppUi provides appUi,
        LocalIsMiuixUi provides isMiuix,
    ) {
        if (isMiuix) {
            ProvideNormalizedDisplayCutoutInsets {
                MiuixTheme(controller = miuixController) {
                    MaterialExpressiveTheme(
                        colorScheme = materialColorScheme,
                        typography = Typography,
                    ) {
                        val indicationColor = MiuixTheme.colorScheme.onBackground
                        val miuixIndication = remember(indicationColor) {
                            MiuixIndication(color = indicationColor)
                        }
                        CompositionLocalProvider(LocalIndication provides miuixIndication) {
                            AppBackGestureHost(
                                predictiveBackEnabled = predictiveBackEnabled,
                                content = content,
                            )
                        }
                    }
                }
            }
        } else {
            MaterialExpressiveTheme(
                colorScheme = materialColorScheme,
            ) {
                AppBackGestureHost(
                    predictiveBackEnabled = predictiveBackEnabled,
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun AppBackGestureHost(
    predictiveBackEnabled: Boolean,
    content: @Composable () -> Unit,
) {
    MiuixNavigationEventHost(predictiveBackEnabled = predictiveBackEnabled) {
        content()
    }
}

private class NonPredictiveOnBackInvokedInput(
    private val onBackInvokedDispatcher: OnBackInvokedDispatcher,
) : NavigationEventInput() {
    private val callback = OnBackInvokedCallback {
        dispatchOnBackCompleted()
    }

    override fun onAdded(dispatcher: NavigationEventDispatcher) {
        super.onAdded(dispatcher)
        onBackInvokedDispatcher.registerOnBackInvokedCallback(
            OnBackInvokedDispatcher.PRIORITY_DEFAULT,
            callback,
        )
    }

    override fun onRemoved() {
        onBackInvokedDispatcher.unregisterOnBackInvokedCallback(callback)
        super.onRemoved()
    }
}

/**
 * 为所有 Miuix 内容提供 0.9.5-rc01 所需的导航事件 owner 和 Android 返回输入。
 * 独立 Activity（例如 OOBE）也必须使用该宿主，否则 Miuix Popup/Dialog 在打开时
 * 无法找到 NavigationEventDispatcher。
 */
@Composable
internal fun MiuixNavigationEventHost(
    predictiveBackEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val activity = LocalContext.current as? Activity
    val navigationEventOwner = rememberNavigationEventDispatcherOwner(
        enabled = true,
        parent = null,
    )
    val onBackInvokedDispatcher = activity?.onBackInvokedDispatcher
    val navigationEventInput = remember(onBackInvokedDispatcher, predictiveBackEnabled) {
        when {
            onBackInvokedDispatcher == null -> null
            predictiveBackEnabled -> OnBackInvokedDefaultInput(onBackInvokedDispatcher)
            else -> NonPredictiveOnBackInvokedInput(onBackInvokedDispatcher)
        }
    }

    // miuix-nav 0.9.5 and Miuix popup components use NavigationEventDispatcher
    // for both hardware back and predictive back. The root owner must also own
    // an Android input, otherwise NavDisplay entries and popup handlers have no
    // event source and MiuixPopupHost throws when a dropdown is opened.
    DisposableEffect(navigationEventOwner, navigationEventInput) {
        val input = navigationEventInput
        if (input != null) {
            navigationEventOwner.navigationEventDispatcher.addInput(input)
        }
        onDispose {
            if (input != null) {
                navigationEventOwner.navigationEventDispatcher.removeInput(input)
            }
        }
    }

    CompositionLocalProvider(
        LocalNavigationEventDispatcherOwner provides navigationEventOwner,
    ) {
        content()
    }
}

@Composable
fun NonPredictiveBackInterceptor() {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    }
    var predictiveBackEnabled by remember {
        mutableStateOf(prefs.getBoolean("predictive_back_enabled", true))
    }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
            if (key == "predictive_back_enabled") {
                predictiveBackEnabled = p.getBoolean(key, true)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    NonPredictiveBackInterceptor(
        enabled = !predictiveBackEnabled,
        dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher,
        view = LocalView.current,
    )
}

@Composable
private fun NonPredictiveBackInterceptor(
    enabled: Boolean,
    dispatcher: androidx.activity.OnBackPressedDispatcher?,
    view: android.view.View,
) {
    DisposableEffect(dispatcher, view, enabled) {
        if (dispatcher == null || !enabled) {
            return@DisposableEffect onDispose { }
        }

        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Forward only the completed event so lower callbacks do not receive gesture progress.
                isEnabled = false
                dispatcher.onBackPressed()
                view.post { isEnabled = true }
            }
        }
        dispatcher.addCallback(callback)
        onDispose { callback.remove() }
    }
}
