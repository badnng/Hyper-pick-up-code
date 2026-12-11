package com.Badnng.moe.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.Badnng.moe.ui.miuix.LocalPageBackdrop
import com.Badnng.moe.ui.miuix.MiuixCaptureModeItem
import com.Badnng.moe.ui.miuix.MiuixChoiceChip
import com.Badnng.moe.ui.miuix.MiuixPermissionItem
import com.Badnng.moe.ui.miuix.MiuixPreferenceSection
import com.Badnng.moe.ui.miuix.MiuixPreferenceSwitchItem
import com.Badnng.moe.ui.miuix.MiuixSettingsGroup
import com.Badnng.moe.ui.miuix.MiuixSettingsGroupItem
import com.Badnng.moe.ui.miuix.MiuixSettingsGroupSwitchItem
import com.Badnng.moe.ui.miuix.MiuixSettingsListItem
import com.Badnng.moe.ui.miuix.MiuixTopBarBackButton
import com.Badnng.moe.ui.miuix.MiuixTopBarGlassIconButton
import com.Badnng.moe.ui.component.MiuixBlockedWordsEditor
import com.Badnng.moe.ui.component.MiuixPromptEditor
import com.Badnng.moe.ui.component.MiuixOrderDetailContent
import com.Badnng.moe.ui.component.MiuixOcrTracePage
import com.Badnng.moe.ui.component.MiuixUpdateDownloadButton
import com.Badnng.moe.ui.screen.settings.MiuixMessageBlock
import com.Badnng.moe.ui.screen.settings.MiuixPrimaryActionButton
import com.Badnng.moe.ui.screen.settings.MiuixSecurePasswordDialog
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Search
import com.Badnng.moe.ui.miuix.vector
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

val miuixAppUi = AppUi(
    settingsGroup = { modifier, content ->
        MiuixSettingsGroup(modifier, content)
    },
    settingsGroupItem = { title, description, position, onClick, trailing ->
        MiuixSettingsGroupItem(title, description, position, onClick, trailing)
    },
    settingsGroupValueItem = { title, value, _, onClick ->
        ArrowPreference(
            title = title,
            endActions = {
                Text(value, fontSize = MiuixTheme.textStyles.body2.fontSize,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            },
            onClick = onClick,
        )
    },
    settingsGroupSwitchItem = { title, description, position, checked, onCheckedChange ->
        MiuixSettingsGroupSwitchItem(title, description, position, checked, onCheckedChange)
    },
    settingsListItem = { title, description, onClick ->
        MiuixSettingsListItem(title, description, onClick)
    },
    preferenceSection = { title, content ->
        MiuixPreferenceSection(title, content)
    },
    permissionItem = { title, description, isGranted, actionButton ->
        MiuixPermissionItem(title, description, isGranted, actionButton)
    },
    captureModeItem = { title, description, selected, enabled, onClick ->
        MiuixCaptureModeItem(title, description, selected, enabled, onClick)
    },
    choiceChip = { label, selected, onClick, modifier ->
        MiuixChoiceChip(label, selected, onClick, modifier)
    },
    preferenceSwitchItem = { title, description, checked, onCheckedChange ->
        MiuixPreferenceSwitchItem(title, description, checked, onCheckedChange)
    },
    notificationAppsTopBarAction = { showSystemApps, onShowSystemAppsChange, onSearchClick, performHaptic ->
        MiuixNotificationAppsTopBarAction(showSystemApps, onShowSystemAppsChange, onSearchClick, performHaptic)
    },
    topBarBackButton = { onClick, supportingPane ->
        MiuixTopBarBackButton(rememberTopBarBackClick(onClick), supportingPane)
    },
    promptEditor = { lineCount, onRestoreDefault, modifier, editor ->
        MiuixPromptEditor(lineCount, onRestoreDefault, modifier, editor)
    },
    blockedWordsEditor = { state, performHaptic ->
        MiuixBlockedWordsEditor(state, performHaptic)
    },
    orderDetailContent = { state, actions, modifier ->
        MiuixOrderDetailContent(state, actions, modifier)
    },
    ocrTracePage = { state, onDismiss ->
        MiuixOcrTracePage(state, onDismiss)
    },
    fullScreenImageCloseButton = { onClick ->
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(Color.Black.copy(alpha = 0.52f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            top.yukonga.miuix.kmp.basic.IconButton(
                onClick = onClick,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    MiuixIcons.Symbol.Close1.vector(),
                    contentDescription = "关闭大图",
                    tint = Color.White,
                )
            }
        }
    },
    primaryActionButton = { text, enabled, onClick ->
        MiuixPrimaryActionButton(text, enabled, onClick)
    },
    updateDownloadButton = { text, enabled, onClick ->
        MiuixUpdateDownloadButton(text, enabled, onClick)
    },
    messageBlock = { text, isError ->
        MiuixMessageBlock(text, isError)
    },
    ruleTextInput = { label, value, singleLine, modifier, onValueChange ->
        top.yukonga.miuix.kmp.basic.TextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            singleLine = singleLine,
            modifier = modifier,
        )
    },
    brandFeatureWordsEditor = { words, input, enabled, onInputChange, onAdd, onRemove ->
        com.Badnng.moe.ui.component.BrandFeatureWordsEditor(
            words, input, enabled, onInputChange, onAdd, onRemove, isMiuix = true,
        )
    },
    securePasswordDialog = { requireConfirmation, performHaptic, onDismiss, onConfirm ->
        MiuixSecurePasswordDialog(requireConfirmation, performHaptic, onDismiss, onConfirm)
    },
)

@Composable
private fun MiuixNotificationAppsTopBarAction(
    showSystemApps: Boolean,
    onShowSystemAppsChange: (Boolean) -> Unit,
    onSearchClick: () -> Unit,
    performHaptic: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    val anchor = rememberGlassPopupAnchor()
    val pageBackdrop = LocalPageBackdrop.current

    LaunchedEffect(expanded) {
        if (expanded) {
            mounted.value = true
        } else if (mounted.value) {
            delay(360)
            mounted.value = false
        }
    }

    MiuixTopBarGlassIconButton(
        onClick = {
            performHaptic()
            onSearchClick()
        },
        useOverlay = false,
    ) {
        Icon(
            imageVector = MiuixIcons.Symbol.Search.vector(size = 28.dp),
            contentDescription = "搜索应用",
            tint = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier.size(28.dp),
        )
    }
    Spacer(modifier = Modifier.width(4.dp))

    MiuixTopBarGlassIconButton(
        onClick = {
            performHaptic()
            expanded = !expanded
        },
        modifier = Modifier.glassPopupAnchor(anchor, cornerRadius = 22.dp),
        useOverlay = false,
    ) {
        Icon(
            imageVector = MiuixIcons.Symbol.More.vector(size = 28.dp),
            contentDescription = "更多选项",
            tint = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier
                .size(28.dp)
                .glassPopupAnchorContent(anchor),
        )
    }

    if (!mounted.value) return

    PopupLayout(
        visible = mounted,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        renderInRootScaffold = true,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            GlassIconDropdownMenu(
                show = expanded,
                onDismissRequest = { expanded = false },
                anchor = anchor,
                anchorContent = {
                    Icon(
                        imageVector = MiuixIcons.Symbol.More.vector(size = 28.dp),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                    )
                },
                entries = listOf(
                    DropdownEntry(
                        items = listOf(
                            DropdownItem(
                                text = "显示系统应用",
                                selected = showSystemApps,
                                onClick = {
                                    performHaptic()
                                    onShowSystemAppsChange(!showSystemApps)
                                    expanded = false
                                },
                            ),
                        ),
                    ),
                ),
                backdrop = pageBackdrop,
                collapseOnSelection = true,
            )
        }
    }
}
