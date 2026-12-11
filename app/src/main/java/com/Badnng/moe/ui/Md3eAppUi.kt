package com.Badnng.moe.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.Badnng.moe.ui.component.GroupPosition
import com.Badnng.moe.ui.component.Md3eCaptureModeItem
import com.Badnng.moe.ui.component.Md3eChoiceChip
import com.Badnng.moe.ui.component.Md3ePermissionItem
import com.Badnng.moe.ui.component.Md3ePreferenceSection
import com.Badnng.moe.ui.component.Md3ePreferenceSwitchItem
import com.Badnng.moe.ui.component.Md3eSettingsGroup
import com.Badnng.moe.ui.component.Md3eSettingsGroupItem
import com.Badnng.moe.ui.component.Md3eSettingsGroupSwitchItem
import com.Badnng.moe.ui.component.Md3eSettingsListItem
import com.Badnng.moe.ui.component.Md3eBlockedWordsEditor
import com.Badnng.moe.ui.component.Md3ePromptEditor
import com.Badnng.moe.ui.component.Md3eOrderDetailContent
import com.Badnng.moe.ui.component.Md3eOcrTracePage
import com.Badnng.moe.ui.component.Md3eUpdateDownloadButton
import com.Badnng.moe.ui.screen.settings.Md3eMessageBlock
import com.Badnng.moe.ui.screen.settings.Md3ePrimaryActionButton
import com.Badnng.moe.ui.screen.settings.Md3eSecurePasswordDialog

val md3eAppUi = AppUi(
    settingsGroup = { modifier, content -> Md3eSettingsGroup(modifier, content) },
    settingsGroupItem = { title, description, position, onClick, trailing ->
        Md3eSettingsGroupItem(title, description, position, onClick, trailing)
    },
    settingsGroupValueItem = { title, value, position, onClick ->
        Md3eSettingsGroupItem(title = title, position = position, onClick = onClick) {
            Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    },
    settingsGroupSwitchItem = { title, description, position, checked, onCheckedChange ->
        Md3eSettingsGroupSwitchItem(title, description, position, checked, onCheckedChange)
    },
    settingsListItem = { title, description, onClick ->
        Md3eSettingsListItem(title, description, onClick)
    },
    preferenceSection = { title, content ->
        Md3ePreferenceSection(title, content)
    },
    permissionItem = { title, description, isGranted, actionButton ->
        Md3ePermissionItem(title, description, isGranted, actionButton)
    },
    captureModeItem = { title, description, selected, enabled, onClick ->
        Md3eCaptureModeItem(title, description, selected, enabled, onClick)
    },
    choiceChip = { label, selected, onClick, modifier ->
        Md3eChoiceChip(label, selected, onClick, modifier)
    },
    preferenceSwitchItem = { title, description, checked, onCheckedChange ->
        Md3ePreferenceSwitchItem(title, description, checked, onCheckedChange)
    },
    notificationAppsTopBarAction = { showSystemApps, onShowSystemAppsChange, onSearchClick, performHaptic ->
        Md3eNotificationAppsTopBarAction(showSystemApps, onShowSystemAppsChange, onSearchClick, performHaptic)
    },
    topBarBackButton = { onClick, supportingPane ->
        IconButton(onClick = rememberTopBarBackClick(onClick)) {
            Icon(
                imageVector = if (supportingPane) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = if (supportingPane) "关闭" else "返回",
            )
        }
    },
    promptEditor = { lineCount, onRestoreDefault, modifier, editor ->
        Md3ePromptEditor(lineCount, onRestoreDefault, modifier, editor)
    },
    blockedWordsEditor = { state, performHaptic ->
        Md3eBlockedWordsEditor(state, performHaptic)
    },
    orderDetailContent = { state, actions, modifier ->
        Md3eOrderDetailContent(state, actions, modifier)
    },
    ocrTracePage = { state, onDismiss ->
        Md3eOcrTracePage(state, onDismiss)
    },
    fullScreenImageCloseButton = { onClick ->
        androidx.compose.material3.Surface(
            shape = androidx.compose.foundation.shape.CircleShape,
            color = androidx.compose.material3.MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
        ) {
            IconButton(onClick = onClick) {
                Icon(Icons.Default.Close, contentDescription = "关闭大图")
            }
        }
    },
    primaryActionButton = { text, enabled, onClick ->
        Md3ePrimaryActionButton(text, enabled, onClick)
    },
    updateDownloadButton = { text, enabled, onClick ->
        Md3eUpdateDownloadButton(text, enabled, onClick)
    },
    messageBlock = { text, isError ->
        Md3eMessageBlock(text, isError)
    },
    ruleTextInput = { label, value, singleLine, modifier, onValueChange ->
        androidx.compose.material3.OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = singleLine,
            modifier = modifier,
            shape = MaterialTheme.shapes.large,
        )
    },
    brandFeatureWordsEditor = { words, input, enabled, onInputChange, onAdd, onRemove ->
        com.Badnng.moe.ui.component.BrandFeatureWordsEditor(
            words, input, enabled, onInputChange, onAdd, onRemove, isMiuix = false,
        )
    },
    securePasswordDialog = { requireConfirmation, performHaptic, onDismiss, onConfirm ->
        Md3eSecurePasswordDialog(requireConfirmation, performHaptic, onDismiss, onConfirm)
    },
)

@Composable
private fun Md3eNotificationAppsTopBarAction(
    showSystemApps: Boolean,
    onShowSystemAppsChange: (Boolean) -> Unit,
    onSearchClick: () -> Unit,
    performHaptic: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    IconButton(
        onClick = {
            performHaptic()
            onSearchClick()
        }
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = "搜索应用"
        )
    }
    Box {
        IconButton(
            onClick = {
                performHaptic()
                expanded = true
            }
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "更多选项"
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("显示系统应用") },
                leadingIcon = {
                    Checkbox(
                        checked = showSystemApps,
                        onCheckedChange = null
                    )
                },
                onClick = {
                    performHaptic()
                    onShowSystemAppsChange(!showSystemApps)
                    expanded = false
                }
            )
        }
    }
}
