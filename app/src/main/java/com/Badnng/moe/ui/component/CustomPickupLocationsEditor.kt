@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.Badnng.moe.ui.component

import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add as Md3eAdd
import androidx.compose.material.icons.filled.CallSplit as Md3eSplit
import androidx.compose.material.icons.filled.Close as Md3eClose
import androidx.compose.material.icons.filled.Delete as Md3eDelete
import androidx.compose.material.icons.filled.Edit as Md3eEdit
import androidx.compose.material.icons.filled.MergeType as Md3eMerge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.Badnng.moe.data.db.OrderEntity
import com.Badnng.moe.recognition.LocationMergeSuggestion
import com.Badnng.moe.recognition.LocationUndoSnapshot
import com.Badnng.moe.recognition.PickupLocationGroup
import com.Badnng.moe.recognition.PickupLocationGroupStore
import com.Badnng.moe.recognition.PickupLocationSuggestionEngine
import com.Badnng.moe.recognition.RecognitionPickupLocationPolicy
import com.Badnng.moe.ui.miuix.MiuixReadableCard
import com.Badnng.moe.ui.miuix.ShadowSafeAnimatedVisibility
import com.Badnng.moe.ui.theme.rememberExpressiveEffectsSpec
import com.Badnng.moe.ui.theme.rememberExpressiveSpatialSpec
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import com.Badnng.moe.ui.miuix.vector
import java.util.concurrent.atomic.AtomicInteger
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixIndication
import top.yukonga.miuix.kmp.window.WindowDialog

@Stable
class CustomPickupLocationsEditorState internal constructor(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var groups by mutableStateOf(loadGroups())
        private set

    val locations: List<String>
        get() = groups.map { it.name }

    var input by mutableStateOf("")
    var undoSnapshot by mutableStateOf<LocationUndoSnapshot?>(null)
        private set

    private val undoOperationSequence = AtomicInteger(0)

    val canUndo: Boolean
        get() = undoSnapshot != null

    fun addInput(): AddCustomLocationResult = addGroup(input)

    fun addGroup(name: String, aliases: List<String> = emptyList()): AddCustomLocationResult {
        val candidate = name.trim()
        if (candidate.isEmpty()) {
            if (name == input) input = ""
            return AddCustomLocationResult.Empty
        }
        if (groups.any { it.name.equals(candidate, ignoreCase = true) }) {
            return AddCustomLocationResult.Duplicate
        }
        if (groups.size >= MAX_LOCATIONS) {
            return AddCustomLocationResult.LimitReached
        }
        groups = saveGroups(PickupLocationGroupStore.addGroup(groups, candidate, aliases))
        if (name == input) input = ""
        return AddCustomLocationResult.Added
    }

    fun remove(location: String) {
        val target = groups.firstOrNull { it.name == location } ?: return
        deleteGroup(target.id)
    }

    internal fun reload() {
        groups = loadGroups()
    }

    fun deleteGroup(groupId: String) {
        groups = saveGroups(PickupLocationGroupStore.deleteGroup(groups, groupId))
    }

    fun renameGroup(groupId: String, newName: String, keepOldNameAsAlias: Boolean = false): Boolean {
        val clean = newName.trim()
        if (clean.isEmpty()) return false
        if (groups.any { it.id != groupId && it.name.equals(clean, ignoreCase = true) }) return false
        groups = saveGroups(PickupLocationGroupStore.renameGroup(groups, groupId, clean, keepOldNameAsAlias))
        return true
    }

    fun addAlias(groupId: String, alias: String): Boolean {
        val clean = alias.trim()
        if (clean.isEmpty()) return false
        val target = groups.firstOrNull { it.id == groupId } ?: return false
        if (target.name.equals(clean, ignoreCase = true) ||
            target.aliases.any { it.equals(clean, ignoreCase = true) }
        ) {
            return false
        }
        groups = saveGroups(PickupLocationGroupStore.addAlias(groups, groupId, clean))
        return true
    }

    fun removeAlias(groupId: String, alias: String) {
        groups = saveGroups(PickupLocationGroupStore.removeAlias(groups, groupId, alias))
    }

    fun splitAliasToNewGroup(sourceGroupId: String, alias: String): Boolean {
        if (groups.size >= MAX_LOCATIONS) return false
        if (groups.any { it.name.equals(alias.trim(), ignoreCase = true) }) return false
        groups = saveGroups(PickupLocationGroupStore.splitAliasToNewGroup(groups, sourceGroupId, alias))
        return true
    }

    fun mergeGroups(
        sourceGroupId: String,
        targetGroupId: String,
        applyToOrders: (List<PickupLocationGroup>, (Map<String, String?>) -> Unit) -> Unit =
            { _, done -> done(emptyMap()) },
    ) {
        // 合并与应用到已有订单是同一次操作：只在合并前保存一次快照，异步回调回填订单旧地点时沿用该快照，不再以合并后状态重新快照。
        val operation = beginUndoOperation()
        val snap = PickupLocationGroupStore.snapshot(prefs)
        groups = saveGroups(PickupLocationGroupStore.mergeGroups(groups, sourceGroupId, targetGroupId))
        applyToOrders(groups) { prevLocations ->
            finishUndoOperation(operation, snap, prevLocations)
        }
    }

    fun acceptSuggestion(
        suggestion: LocationMergeSuggestion,
        applyToOrders: (List<PickupLocationGroup>, (Map<String, String?>) -> Unit) -> Unit,
    ) {
        val operation = beginUndoOperation()
        val snap = PickupLocationGroupStore.snapshot(prefs)
        val existing = groups.firstOrNull { it.name.equals(suggestion.suggestedName, ignoreCase = true) }
        var updated = groups
        if (existing != null) {
            suggestion.candidateAddresses.forEach { addr ->
                updated = PickupLocationGroupStore.addAlias(updated, existing.id, addr)
            }
        } else {
            updated = PickupLocationGroupStore.addGroup(
                updated,
                name = suggestion.suggestedName,
                aliases = suggestion.candidateAddresses,
            )
        }
        groups = saveGroups(updated)
        applyToOrders(groups) { prevLocations ->
            finishUndoOperation(operation, snap, prevLocations)
        }
    }

    fun assignAddressToGroup(
        address: String,
        targetGroupId: String?,
        newGroupName: String?,
        applyToOrders: (List<PickupLocationGroup>, (Map<String, String?>) -> Unit) -> Unit,
    ) {
        val operation = beginUndoOperation()
        val snap = PickupLocationGroupStore.snapshot(prefs)
        val updated = if (targetGroupId != null) {
            PickupLocationGroupStore.addAlias(groups, targetGroupId, address)
        } else {
            val cleanName = newGroupName?.trim()?.takeIf { it.isNotBlank() } ?: address.trim()
            val aliases = if (cleanName.equals(address.trim(), ignoreCase = true)) emptyList() else listOf(address.trim())
            PickupLocationGroupStore.addGroup(groups, name = cleanName, aliases = aliases)
        }
        groups = saveGroups(updated)
        applyToOrders(groups) { prevLocations ->
            finishUndoOperation(operation, snap, prevLocations)
        }
    }

    fun applyRulesNow(
        applyToOrders: (List<PickupLocationGroup>, (Map<String, String?>) -> Unit) -> Unit,
    ) {
        val operation = beginUndoOperation()
        val snap = PickupLocationGroupStore.snapshot(prefs)
        applyToOrders(groups) { prevLocations ->
            finishUndoOperation(operation, snap, prevLocations)
        }
    }

    fun undo(restoreOrders: (Map<String, String?>) -> Unit) {
        val snap = undoSnapshot ?: return
        // 撤销时递增序号，使该操作尚未到达的回调失效，避免迟到回调重新暴露快照。
        undoOperationSequence.incrementAndGet()
        undoSnapshot = null
        groups = PickupLocationGroupStore.restoreSnapshot(prefs, snap)
        restoreOrders(snap.previousOrderLocations)
    }

    // 新操作开始即失效旧回调并清掉旧快照；快照只在订单应用完成回调时才通过 finishUndoOperation 暴露。
    private fun beginUndoOperation(): Int {
        val operation = undoOperationSequence.incrementAndGet()
        undoSnapshot = null
        return operation
    }

    private fun finishUndoOperation(
        operation: Int,
        snap: LocationUndoSnapshot,
        previousOrderLocations: Map<String, String?>,
    ) {
        if (undoOperationSequence.get() == operation) {
            undoSnapshot = snap.copy(previousOrderLocations = previousOrderLocations)
        }
    }

    private fun loadGroups(): List<PickupLocationGroup> = PickupLocationGroupStore.load(prefs)

    private fun saveGroups(newList: List<PickupLocationGroup>): List<PickupLocationGroup> =
        PickupLocationGroupStore.save(prefs, newList)

    companion object {
        const val MAX_LOCATIONS = PickupLocationGroupStore.MAX_GROUPS
    }
}

enum class AddCustomLocationResult {
    Added,
    Empty,
    Duplicate,
    LimitReached,
}

@Composable
fun rememberCustomPickupLocationsEditorState(): CustomPickupLocationsEditorState {
    val context = LocalContext.current.applicationContext
    val state = remember(context) { CustomPickupLocationsEditorState(context) }
    DisposableEffect(state) {
        val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null ||
                key == RecognitionPickupLocationPolicy.SETTINGS_KEY ||
                key == PickupLocationGroupStore.GROUPS_KEY
            ) {
                state.reload()
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        state.reload()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return state
}

@Composable
fun Md3eCustomPickupLocationsEditor(
    state: CustomPickupLocationsEditorState,
    performHaptic: () -> Unit,
    existingOrders: List<OrderEntity> = emptyList(),
    onApplyRulesToOrders: (List<PickupLocationGroup>, (Map<String, String?>) -> Unit) -> Unit = { _, done -> done(emptyMap()) },
    onRestoreOrderLocations: (Map<String, String?>) -> Unit = {},
) {
    val context = LocalContext.current
    val effectsSpec = rememberExpressiveEffectsSpec<Float>()
    val spatialSpec = rememberExpressiveSpatialSpec<IntSize>()
    val enterTransition = fadeIn(effectsSpec) + expandVertically(spatialSpec)
    val exitTransition = fadeOut(effectsSpec) + shrinkVertically(spatialSpec)
    val addLocation = {
        performHaptic()
        showAddResult(context, state.addInput())
    }
    val ungroupedAddresses = remember(existingOrders, state.groups) {
        PickupLocationSuggestionEngine.collectUngroupedAddresses(
            existingOrders.flatMap { listOfNotNull(it.rawPickupLocation, it.pickupLocation) },
            state.groups,
        )
    }
    val suggestions = remember(ungroupedAddresses, state.groups) {
        PickupLocationSuggestionEngine.suggestMerges(ungroupedAddresses, state.groups)
    }

    var renamingGroup by remember { mutableStateOf<PickupLocationGroup?>(null) }
    var mergingSourceGroup by remember { mutableStateOf<PickupLocationGroup?>(null) }
    var assigningAddress by remember { mutableStateOf<String?>(null) }

    Column {
        AnimatedVisibility(
            visible = state.canUndo,
            enter = enterTransition,
            exit = exitTransition,
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                shape = RoundedCornerShape(15.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "已应用地点归并并更新现有记录",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        performHaptic()
                        state.undo(onRestoreOrderLocations)
                        Toast.makeText(context, "已撤销归并", Toast.LENGTH_SHORT).show()
                    }) {
                        Text("撤销")
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = suggestions.isNotEmpty(),
            enter = enterTransition,
            exit = exitTransition,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            Text(
                text = "推荐归并相近地址",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            suggestions.forEach { suggestion ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(15.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = suggestion.suggestedName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = suggestion.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = {
                                    performHaptic()
                                    state.acceptSuggestion(suggestion, onApplyRulesToOrders)
                                    Toast.makeText(context, "已归并到「${suggestion.suggestedName}」", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(15.dp),
                            ) {
                                Text("确认归并")
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            suggestion.candidateAddresses.forEach { addr ->
                                InputChip(
                                    selected = false,
                                    onClick = {},
                                    label = {
                                        Text(
                                            text = addr,
                                            modifier = Modifier.widthIn(max = 220.dp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    shape = RoundedCornerShape(15.dp),
                                )
                            }
                        }
                    }
                }
            }
            }
        }

        state.groups.forEach { group ->
            key(group.id) {
                var aliasInput by remember(group.id) { mutableStateOf("") }
                Surface(
                    modifier = Modifier.fillMaxWidth().animateContentSize(spatialSpec).padding(bottom = 12.dp),
                    shape = RoundedCornerShape(15.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = group.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (group.aliases.isEmpty()) {
                                        "暂无地址别名，可下方补充同地点不同写法"
                                    } else {
                                        "${group.aliases.size} 个地址别名"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { performHaptic(); renamingGroup = group }) {
                                Icon(Icons.Default.Md3eEdit, contentDescription = "重命名地点 ${group.name}")
                            }
                            if (state.groups.size > 1) {
                                IconButton(onClick = { performHaptic(); mergingSourceGroup = group }) {
                                    Icon(Icons.Default.Md3eMerge, contentDescription = "合并地点 ${group.name}")
                                }
                            }
                            IconButton(onClick = { performHaptic(); state.deleteGroup(group.id) }) {
                                Icon(Icons.Default.Md3eDelete, contentDescription = "删除地点 ${group.name}")
                            }
                        }
                        if (group.aliases.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                group.aliases.forEach { alias ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        InputChip(
                                            selected = false,
                                            onClick = {
                                                performHaptic()
                                                state.removeAlias(group.id, alias)
                                            },
                                            label = {
                                                Text(
                                                    text = alias,
                                                    modifier = Modifier.widthIn(max = 200.dp),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Md3eClose,
                                                    contentDescription = "移除别名 $alias",
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            },
                                            shape = RoundedCornerShape(15.dp),
                                        )
                                        IconButton(
                                            onClick = {
                                                performHaptic()
                                                if (state.splitAliasToNewGroup(group.id, alias)) {
                                                    Toast.makeText(context, "已拆分为独立地点「$alias」", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    Toast.makeText(context, "无法拆分（可能已存在同名地点或达到上限）", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Md3eSplit,
                                                contentDescription = "拆分别名 $alias 为独立地点",
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        val addAliasAction = {
                            performHaptic()
                            val added = state.addAlias(group.id, aliasInput)
                            if (added) {
                                aliasInput = ""
                            } else {
                                Toast.makeText(context, "别名无效或已存在", Toast.LENGTH_SHORT).show()
                            }
                        }
                        OutlinedTextField(
                            value = aliasInput,
                            onValueChange = { aliasInput = it.replace("\n", "") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyUp && event.key == Key.Enter) {
                                        addAliasAction()
                                        true
                                    } else {
                                        false
                                    }
                                },
                            label = { Text("为「${group.name}」添加地址别名") },
                            trailingIcon = {
                                IconButton(onClick = addAliasAction) {
                                    Icon(Icons.Default.Md3eAdd, contentDescription = "添加别名")
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { addAliasAction() }),
                            shape = RoundedCornerShape(15.dp),
                        )
                    }
                }
            }
        }

        Column(modifier = Modifier.padding(bottom = 12.dp)) {
            OutlinedTextField(
                value = state.input,
                onValueChange = { state.input = it.replace("\n", "") },
                modifier = Modifier
                    .fillMaxWidth()
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyUp && event.key == Key.Enter) {
                            addLocation()
                            true
                        } else {
                            false
                        }
                    },
                label = { Text("添加自定义地点") },
                supportingText = {
                    Text("${state.locations.size}/${CustomPickupLocationsEditorState.MAX_LOCATIONS}")
                },
                trailingIcon = {
                    IconButton(onClick = addLocation) {
                        Icon(Icons.Default.Md3eAdd, contentDescription = "添加取件地点")
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addLocation() }),
                shape = MaterialTheme.shapes.medium,
            )
            Text(
                text = "添加地点及关联别名后，不同写法的同区域地址会统一归并到此地点，同时保留原始识别地址；不会仅因品牌相同跨区域合并。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        AnimatedVisibility(
            visible = ungroupedAddresses.isNotEmpty(),
            enter = enterTransition,
            exit = exitTransition,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            Text(
                text = "待整理的已有地址（点击手动归组）",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth().animateContentSize(spatialSpec),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ungroupedAddresses.forEach { addr ->
                    InputChip(
                        selected = false,
                        onClick = { performHaptic(); assigningAddress = addr },
                        label = {
                            Text(
                                text = addr,
                                modifier = Modifier.widthIn(max = 220.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        shape = RoundedCornerShape(15.dp),
                    )
                }
            }
            }
        }

        AnimatedVisibility(
            visible = existingOrders.isNotEmpty() && state.groups.isNotEmpty(),
            enter = enterTransition,
            exit = exitTransition,
        ) {
            OutlinedButton(
                onClick = {
                    performHaptic()
                    state.applyRulesNow(onApplyRulesToOrders)
                    Toast.makeText(context, "已按当前地点规则整理并重算分组", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(15.dp),
            ) {
                Text("将地点规则应用到已有未完成订单")
            }
        }
    }

    renamingGroup?.let { group ->
        var draftName by remember(group.id) { mutableStateOf(group.name) }
        var keepAlias by remember(group.id) { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { renamingGroup = null },
            title = { Text("重命名地点") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it.replace("\n", "") },
                        label = { Text("地点名称") },
                        singleLine = true,
                        shape = RoundedCornerShape(15.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(onClick = { keepAlias = !keepAlias }) {
                        Text(if (keepAlias) "✓ 保留旧名称「${group.name}」为别名" else "○ 不保留旧名称为别名")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        performHaptic()
                        if (state.renameGroup(group.id, draftName, keepAlias)) {
                            renamingGroup = null
                        } else {
                            Toast.makeText(context, "名称无效或已存在", Toast.LENGTH_SHORT).show()
                        }
                    },
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingGroup = null }) { Text("取消") }
            },
        )
    }

    mergingSourceGroup?.let { source ->
        val targets = state.groups.filterNot { it.id == source.id }
        AlertDialog(
            onDismissRequest = { mergingSourceGroup = null },
            title = { Text("将「${source.name}」合并到") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    targets.forEach { target ->
                        OutlinedButton(
                            onClick = {
                                performHaptic()
                                state.mergeGroups(source.id, target.id, onApplyRulesToOrders)
                                mergingSourceGroup = null
                                Toast.makeText(context, "已合并到「${target.name}」", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(15.dp),
                        ) {
                            Text(target.name)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { mergingSourceGroup = null }) { Text("取消") }
            },
        )
    }

    assigningAddress?.let { address ->
        var newName by remember(address) { mutableStateOf(address) }
        AlertDialog(
            onDismissRequest = { assigningAddress = null },
            title = { Text("归组地址") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("原地址：$address", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it.replace("\n", "") },
                        label = { Text("新建地点名称") },
                        singleLine = true,
                        shape = RoundedCornerShape(15.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            performHaptic()
                            state.assignAddressToGroup(address, null, newName, onApplyRulesToOrders)
                            assigningAddress = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(15.dp),
                    ) {
                        Text("创建并归组为新地点")
                    }
                    if (state.groups.isNotEmpty()) {
                        Text("或归并到已有地点：", style = MaterialTheme.typography.labelMedium)
                        state.groups.forEach { target ->
                            OutlinedButton(
                                onClick = {
                                    performHaptic()
                                    state.assignAddressToGroup(address, target.id, null, onApplyRulesToOrders)
                                    assigningAddress = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(15.dp),
                            ) {
                                Text(target.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { assigningAddress = null }) { Text("取消") }
            },
        )
    }
}

@Composable
fun MiuixCustomPickupLocationsEditor(
    state: CustomPickupLocationsEditorState,
    performHaptic: () -> Unit,
    existingOrders: List<OrderEntity> = emptyList(),
    onApplyRulesToOrders: (List<PickupLocationGroup>, (Map<String, String?>) -> Unit) -> Unit = { _, done -> done(emptyMap()) },
    onRestoreOrderLocations: (Map<String, String?>) -> Unit = {},
) {
    val context = LocalContext.current
    val motionScheme = MaterialTheme.motionScheme
    val effectsSpec = motionScheme.defaultEffectsSpec<Float>()
    val spatialSpec = motionScheme.defaultSpatialSpec<IntSize>()
    val enterTransition = fadeIn(effectsSpec) + expandVertically(spatialSpec)
    val exitTransition = fadeOut(effectsSpec) + shrinkVertically(spatialSpec)
    val addLocation = {
        performHaptic()
        showAddResult(context, state.addInput())
    }
    val ungroupedAddresses = remember(existingOrders, state.groups) {
        PickupLocationSuggestionEngine.collectUngroupedAddresses(
            existingOrders.flatMap { listOfNotNull(it.rawPickupLocation, it.pickupLocation) },
            state.groups,
        )
    }
    val suggestions = remember(ungroupedAddresses, state.groups) {
        PickupLocationSuggestionEngine.suggestMerges(ungroupedAddresses, state.groups)
    }

    var renamingGroup by remember { mutableStateOf<PickupLocationGroup?>(null) }
    var mergingSourceGroup by remember { mutableStateOf<PickupLocationGroup?>(null) }
    var assigningAddress by remember { mutableStateOf<String?>(null) }

    Column {
        ShadowSafeAnimatedVisibility(
            visible = state.canUndo,
            enter = enterTransition,
            exit = exitTransition,
        ) {
            MiuixReadableCard(modifier = Modifier.padding(bottom = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiuixText(
                        text = "已应用地点归并并更新现有记录",
                        style = MiuixTheme.textStyles.body2,
                        modifier = Modifier.weight(1f),
                    )
                    MiuixTextButton(
                        text = "撤销",
                        onClick = {
                            performHaptic()
                            state.undo(onRestoreOrderLocations)
                            Toast.makeText(context, "已撤销归并", Toast.LENGTH_SHORT).show()
                        },
                        colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }

        ShadowSafeAnimatedVisibility(
            visible = suggestions.isNotEmpty(),
            enter = enterTransition,
            exit = exitTransition,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
            SmallTitle(
                text = "推荐归并相近地址",
                insideMargin = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
            )
            suggestions.forEach { suggestion ->
                MiuixReadableCard(modifier = Modifier.padding(bottom = 12.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                MiuixText(
                                    text = suggestion.suggestedName,
                                    style = MiuixTheme.textStyles.headline2,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                MiuixText(
                                    text = suggestion.reason,
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            MiuixTextButton(
                                text = "确认归并",
                                onClick = {
                                    performHaptic()
                                    state.acceptSuggestion(suggestion, onApplyRulesToOrders)
                                    Toast.makeText(context, "已归并到「${suggestion.suggestedName}」", Toast.LENGTH_SHORT).show()
                                },
                                colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            suggestion.candidateAddresses.forEach { addr ->
                                MiuixLocationTagChip(text = addr, onClick = {})
                            }
                        }
                    }
                }
            }
            }
        }

        state.groups.forEach { group ->
            key(group.id) {
                var aliasInput by remember(group.id) { mutableStateOf("") }
                MiuixReadableCard(modifier = Modifier.animateContentSize(spatialSpec).padding(bottom = 12.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                MiuixText(
                                    text = group.name,
                                    style = MiuixTheme.textStyles.headline2,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                MiuixText(
                                    text = if (group.aliases.isEmpty()) {
                                        "暂无地址别名，可下方补充同地点不同写法"
                                    } else {
                                        "${group.aliases.size} 个地址别名"
                                    },
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            MiuixIconButton(onClick = { performHaptic(); renamingGroup = group }) {
                                MiuixIcon(MiuixIcons.Symbol.Edit.vector(), contentDescription = "重命名地点 ${group.name}")
                            }
                            if (state.groups.size > 1) {
                                MiuixIconButton(onClick = { performHaptic(); mergingSourceGroup = group }) {
                                    MiuixIcon(MiuixIcons.Symbol.Refresh.vector(), contentDescription = "合并地点 ${group.name}")
                                }
                            }
                            MiuixIconButton(onClick = { performHaptic(); state.deleteGroup(group.id) }) {
                                MiuixIcon(MiuixIcons.Symbol.Delete.vector(), contentDescription = "删除地点 ${group.name}")
                            }
                        }
                        if (group.aliases.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                group.aliases.forEach { alias ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        MiuixCustomLocationChip(
                                            location = alias,
                                            onRemove = {
                                                performHaptic()
                                                state.removeAlias(group.id, alias)
                                            },
                                        )
                                        MiuixLocationTagChip(
                                            text = "拆分",
                                            onClick = {
                                                performHaptic()
                                                if (state.splitAliasToNewGroup(group.id, alias)) {
                                                    Toast.makeText(context, "已拆分为独立地点「$alias」", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    Toast.makeText(context, "无法拆分（可能已存在同名地点或达到上限）", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        val addAliasAction = {
                            performHaptic()
                            val added = state.addAlias(group.id, aliasInput)
                            if (added) {
                                aliasInput = ""
                            } else {
                                Toast.makeText(context, "别名无效或已存在", Toast.LENGTH_SHORT).show()
                            }
                        }
                        MiuixTextField(
                            value = aliasInput,
                            onValueChange = { aliasInput = it.replace("\n", "") },
                            label = "为「${group.name}」添加地址别名",
                            modifier = Modifier
                                .fillMaxWidth()
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyUp && event.key == Key.Enter) {
                                        addAliasAction()
                                        true
                                    } else {
                                        false
                                    }
                                },
                            trailingIcon = {
                                MiuixIconButton(onClick = addAliasAction) {
                                    MiuixIcon(MiuixIcons.Symbol.Add.vector(), contentDescription = "添加别名")
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { addAliasAction() }),
                        )
                    }
                }
            }
        }

        Column(modifier = Modifier.padding(bottom = 12.dp)) {
            MiuixTextField(
                value = state.input,
                onValueChange = { state.input = it.replace("\n", "") },
                label = "添加自定义地点（${state.locations.size}/${CustomPickupLocationsEditorState.MAX_LOCATIONS}）",
                modifier = Modifier
                    .fillMaxWidth()
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyUp && event.key == Key.Enter) {
                            addLocation()
                            true
                        } else {
                            false
                        }
                    },
                trailingIcon = {
                    MiuixIconButton(onClick = addLocation) {
                        MiuixIcon(MiuixIcons.Symbol.Add.vector(), contentDescription = "添加取件地点")
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { addLocation() }),
            )
            MiuixText(
                text = "添加地点及关联别名后，不同写法的同区域地址会统一归并到此地点，同时保留原始识别地址；不会仅因品牌相同跨区域合并。",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        ShadowSafeAnimatedVisibility(
            visible = ungroupedAddresses.isNotEmpty(),
            enter = enterTransition,
            exit = exitTransition,
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                SmallTitle(
                    text = "待整理的已有地址",
                    insideMargin = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
                )
                MiuixReadableCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MiuixText(
                            text = "选择要归组的地址",
                            style = MiuixTheme.textStyles.headline2,
                            fontWeight = FontWeight.SemiBold,
                        )
                        MiuixText(
                            text = "点击地址即可手动归组，可归入已有地点或创建为新地点，整理后会按对应地点规则更新订单。",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth().animateContentSize(spatialSpec),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ungroupedAddresses.forEach { addr ->
                                MiuixLocationTagChip(
                                    text = addr,
                                    onClick = { performHaptic(); assigningAddress = addr },
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = existingOrders.isNotEmpty() && state.groups.isNotEmpty(),
            enter = enterTransition,
            exit = exitTransition,
        ) {
            MiuixTextButton(
                text = "将地点规则应用到已有未完成订单",
                onClick = {
                    performHaptic()
                    state.applyRulesNow(onApplyRulesToOrders)
                    Toast.makeText(context, "已按当前地点规则整理并重算分组", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                colors = MiuixButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }

    renamingGroup?.let { group ->
        var showDialog by remember(group.id) { mutableStateOf(true) }
        var draftName by remember(group.id) { mutableStateOf(group.name) }
        var keepAlias by remember(group.id) { mutableStateOf(true) }
        WindowDialog(
            title = "重命名地点",
            show = showDialog,
            onDismissRequest = { performHaptic(); showDialog = false },
            onDismissFinished = { renamingGroup = null },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MiuixTextField(
                    value = draftName,
                    onValueChange = { draftName = it.replace("\n", "") },
                    label = "地点名称",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                MiuixTextButton(
                    text = if (keepAlias) "✓ 保留旧名称「${group.name}」为别名" else "○ 不保留旧名称为别名",
                    onClick = { performHaptic(); keepAlias = !keepAlias },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MiuixTextButton(
                        text = "取消",
                        onClick = { performHaptic(); showDialog = false },
                        modifier = Modifier.weight(1f),
                    )
                    MiuixTextButton(
                        text = "确定",
                        onClick = {
                            performHaptic()
                            if (state.renameGroup(group.id, draftName, keepAlias)) {
                                showDialog = false
                            } else {
                                Toast.makeText(context, "名称无效或已存在", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }

    mergingSourceGroup?.let { source ->
        var showDialog by remember(source.id) { mutableStateOf(true) }
        val targets = state.groups.filterNot { it.id == source.id }
        WindowDialog(
            title = "将「${source.name}」合并到",
            show = showDialog,
            onDismissRequest = { performHaptic(); showDialog = false },
            onDismissFinished = { mergingSourceGroup = null },
        ) {
            Column(modifier = Modifier.heightIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    targets.forEach { target ->
                        MiuixTextButton(
                            text = target.name,
                            onClick = {
                                performHaptic()
                                state.mergeGroups(source.id, target.id, onApplyRulesToOrders)
                                showDialog = false
                                Toast.makeText(context, "已合并到「${target.name}」", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
                MiuixTextButton(
                    text = "取消",
                    onClick = { performHaptic(); showDialog = false },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    assigningAddress?.let { address ->
        var showDialog by remember(address) { mutableStateOf(true) }
        var newName by remember(address) { mutableStateOf(address) }
        WindowDialog(
            title = "归组地址",
            show = showDialog,
            onDismissRequest = { performHaptic(); showDialog = false },
            onDismissFinished = { assigningAddress = null },
        ) {
            Column(modifier = Modifier.heightIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MiuixText(
                        text = "原地址：$address",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    MiuixTextField(
                        value = newName,
                        onValueChange = { newName = it.replace("\n", "") },
                        label = "新建地点名称",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MiuixTextButton(
                        text = "创建并归组为新地点",
                        onClick = {
                            performHaptic()
                            state.assignAddressToGroup(address, null, newName, onApplyRulesToOrders)
                            showDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                    )
                    if (state.groups.isNotEmpty()) {
                        MiuixText(
                            text = "或归并到已有地点：",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        state.groups.forEach { target ->
                            MiuixTextButton(
                                text = target.name,
                                onClick = {
                                    performHaptic()
                                    state.assignAddressToGroup(address, target.id, null, onApplyRulesToOrders)
                                    showDialog = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                MiuixTextButton(
                    text = "取消",
                    onClick = { performHaptic(); showDialog = false },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun MiuixLocationTagChip(
    text: String,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val indicationColor = MiuixTheme.colorScheme.onSurface
    val indication = remember(indicationColor) { MiuixIndication(color = indicationColor) }
    Row(
        modifier = Modifier
            .squircleSurface(MiuixTheme.colorScheme.surfaceContainerHigh, 15.dp)
            .squircleBorder(
                width = 1.dp,
                color = MiuixTheme.colorScheme.outline.copy(alpha = 0.8f),
                cornerRadius = 15.dp,
            )
            .squircleClip(15.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = indication,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixText(
            text = text,
            modifier = Modifier.widthIn(max = 220.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MiuixCustomLocationChip(
    location: String,
    onRemove: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val indicationColor = MiuixTheme.colorScheme.onSurface
    val indication = remember(indicationColor) { MiuixIndication(color = indicationColor) }

    Row(
        modifier = Modifier
            .squircleSurface(MiuixTheme.colorScheme.surfaceContainerHigh, 15.dp)
            .squircleBorder(
                width = 1.dp,
                color = MiuixTheme.colorScheme.outline.copy(alpha = 0.8f),
                cornerRadius = 15.dp,
            )
            .squircleClip(15.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = indication,
                role = Role.Button,
                onClick = onRemove,
            )
            .semantics {
                role = Role.Button
                contentDescription = "删除取件地点 $location"
            }
            .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixText(
            text = location,
            modifier = Modifier.widthIn(max = 240.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(6.dp))
        MiuixIcon(
            imageVector = MiuixIcons.Symbol.Close1.vector(),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
    }
}

private fun showAddResult(context: Context, result: AddCustomLocationResult) {
    val message = when (result) {
        AddCustomLocationResult.Added -> return
        AddCustomLocationResult.Empty -> "请输入取件地点关键词"
        AddCustomLocationResult.Duplicate -> "该取件地点已存在"
        AddCustomLocationResult.LimitReached -> "最多添加 ${CustomPickupLocationsEditorState.MAX_LOCATIONS} 个取件地点"
    }
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}
