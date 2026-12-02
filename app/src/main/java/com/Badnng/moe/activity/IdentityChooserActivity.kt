package com.Badnng.moe.activity

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.EaseOutBack
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.Badnng.moe.helper.EdgeToEdgeHelper
import com.Badnng.moe.ui.miuix.rememberMiuixStyle
import com.Badnng.moe.ui.theme.rememberExpressiveEffectsSpec
import com.Badnng.moe.ui.theme.rememberExpressiveSpatialSpec
import com.Badnng.moe.ui.theme.澎湃记Theme
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

class IdentityChooserActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetPlatform = intent.getStringExtra(com.Badnng.moe.widget.OrderWidgetNavigation.IDENTITY_PLATFORM)
        if (widgetPlatform == "taobao" || widgetPlatform == "pdd") {
            com.Badnng.moe.widget.OrderWidgetNavigation.haptic(this)
            if (widgetPlatform == "taobao") openTaobaoIdentityEntry() else openPddIdentityEntry()
            finish()
            return
        }
        EdgeToEdgeHelper.applyQuickViewEdgeToEdge(this)
        setContent {
            澎湃记Theme(transparentBackground = true) {
                IdentityChooserScreen(
                    onTaobao = { openTaobaoIdentityEntry(); finish() },
                    onPdd = { openPddIdentityEntry(); finish() },
                    onClose = { finish() }
                )
            }
        }
    }

    private fun openTaobaoIdentityEntry() {
        val pkg = "com.taobao.taobao"
        val lastmile = "https://pages-fast.m.taobao.com/wow/z/uniapp/1100333/last-mile-fe/m-end-school-tab/home"
        val candidates = listOf(
            "tbopen://m.taobao.com/tbopen/index.html?h5Url=" + Uri.encode(lastmile)
        )
        for (u in candidates) {
            try {
                val i = Intent(Intent.ACTION_VIEW, u.toUri())
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
                return
            } catch (_: Exception) {
            }
        }
        try {
            val i = Intent(Intent.ACTION_VIEW, lastmile.toUri())
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            i.setClassName(pkg, "com.taobao.browser.BrowserActivity")
            startActivity(i)
        } catch (_: Exception) {
            showIdentityUnavailable("淘宝")
        }
    }

    private fun openPddIdentityEntry() {
        val pkg = "com.xunmeng.pinduoduo"
        val schemes = listOf(
            "pinduoduo://com.xunmeng.pinduoduo/mdkd/package",
            "pinduoduo://com.xunmeng.pinduoduo/",
            "pinduoduo://"
        )
        for (u in schemes) {
            try {
                val i = Intent(Intent.ACTION_VIEW, u.toUri())
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
                return
            } catch (_: Exception) {
            }
        }
        try {
            val i = packageManager.getLaunchIntentForPackage(pkg)
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
            } else {
                showIdentityUnavailable("拼多多")
            }
        } catch (_: Exception) {
            showIdentityUnavailable("拼多多")
        }
    }

    private fun showIdentityUnavailable(platform: String) {
        android.widget.Toast.makeText(this, "无法打开${platform}身份码，请确认已安装对应应用", android.widget.Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun IdentityChooserScreen(
    onTaobao: () -> Unit,
    onPdd: () -> Unit,
    onClose: () -> Unit
) {
    val isMiuix = rememberMiuixStyle()
    var animationPlayed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animationPlayed = true }
    val scaleSpec = if (isMiuix) {
        tween<Float>(durationMillis = 260, easing = EaseOutBack)
    } else {
        rememberExpressiveSpatialSpec<Float>()
    }
    val alphaSpec = if (isMiuix) {
        tween<Float>(durationMillis = 220, easing = EaseOut)
    } else {
        rememberExpressiveEffectsSpec<Float>()
    }
    // 不在这里解包：动画值只在 graphicsLayer 的 lambda 里读取，避免逐帧重组。
    val scale = animateFloatAsState(
        targetValue = if (animationPlayed) 1f else 0.88f,
        animationSpec = scaleSpec,
        label = "chooser_scale"
    )
    val alpha = animateFloatAsState(
        targetValue = if (animationPlayed) 1f else 0f,
        animationSpec = alphaSpec,
        label = "chooser_alpha"
    )

    val scrimColor = if (isMiuix) {
        Color.Black.copy(alpha = 0.5f)
    } else {
        MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scrimColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClose() },
        contentAlignment = Alignment.Center
    ) {
        val cardModifier = Modifier
            .fillMaxWidth(0.82f)
            .widthIn(max = 360.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}

        if (isMiuix) {
            MiuixCard(modifier = cardModifier) {
                IdentityChooserContent(
                    isMiuix = true,
                    onTaobao = onTaobao,
                    onPdd = onPdd,
                    onClose = onClose,
                )
            }
        } else {
            Card(
                modifier = cardModifier,
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                IdentityChooserContent(
                    isMiuix = false,
                    onTaobao = onTaobao,
                    onPdd = onPdd,
                    onClose = onClose,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun IdentityChooserContent(
    isMiuix: Boolean,
    onTaobao: () -> Unit,
    onPdd: () -> Unit,
    onClose: () -> Unit,
) {
    if (isMiuix) {
        Column {
            MiuixText(
                text = "选择要打开的身份码",
                modifier = Modifier.padding(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 8.dp),
                style = MiuixTheme.textStyles.headline1,
                color = MiuixTheme.colorScheme.onSurface,
            )
            ArrowPreference(
                title = "淘宝身份码",
                summary = "打开菜鸟身份码",
                onClick = onTaobao,
            )
            ArrowPreference(
                title = "拼多多身份码",
                summary = "打开拼多多身份码",
                onClick = onPdd,
            )
            MiuixTextButton(
                text = "关闭",
                onClick = onClose,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 14.dp),
            )
        }
    } else {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("选择要打开的身份码", style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(4.dp))
            FilledTonalButton(
                onClick = onTaobao,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            ) {
                Text("淘宝身份码")
            }
            FilledTonalButton(
                onClick = onPdd,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            ) {
                Text("拼多多身份码")
            }
            Spacer(modifier = Modifier.height(4.dp))
            TextButton(
                onClick = onClose,
                modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp),
                shapes = ButtonDefaults.shapes()
            ) {
                Text("关闭")
            }
        }
    }
}
