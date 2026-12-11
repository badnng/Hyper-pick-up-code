package com.Badnng.moe.ui.screen.settings

import android.content.Context
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch as Md3eSwitch
import androidx.compose.material3.Text as Md3eText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.Badnng.moe.service.NotificationListenerRecognitionService
import com.Badnng.moe.ui.miuix.MiuixLoadingIndicator
import com.Badnng.moe.ui.miuix.rememberMiuixStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.Badnng.moe.ui.miuix.MiuixReadableCard as MiuixCard
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.glass.GlassSearchOverlayDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Info
import com.Badnng.moe.ui.miuix.vector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Stable
class NotificationAppsUiState(
    private val onToggleApp: (String, Boolean) -> Unit,
) {
    var appList by mutableStateOf<List<Pair<String, String>>>(emptyList())
    var enabledApps by mutableStateOf<Map<String, Boolean>>(emptyMap())
    var isLoading by mutableStateOf(true)

    val onToggle: (String, Boolean) -> Unit = { packageName, enabled ->
        onToggleApp(packageName, enabled)
    }
}

@Composable
fun rememberNotificationAppsState(
    showSystemApps: Boolean,
    performHaptic: () -> Unit,
): NotificationAppsUiState {
    val context = LocalContext.current
    val currentPerformHaptic by rememberUpdatedState(performHaptic)
    val state = remember(context) {
        lateinit var holder: NotificationAppsUiState
        holder = NotificationAppsUiState { packageName, enabled ->
            currentPerformHaptic()
            NotificationListenerRecognitionService.setAppEnabled(context, packageName, enabled)
            holder.enabledApps = NotificationListenerRecognitionService.getEnabledApps(context)
        }
        holder
    }
    LaunchedEffect(showSystemApps) {
        state.isLoading = true
        val (apps, enabled) = withContext(Dispatchers.IO) {
            val apps = NotificationListenerRecognitionService.getAllInstalledApps(
                context = context,
                includeSystemApps = showSystemApps
            ).map { it.packageName to it.label }
            apps to NotificationListenerRecognitionService.getEnabledApps(context)
        }
        state.appList = apps
        state.enabledApps = enabled
        state.isLoading = false
    }
    return state
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NotificationAppsSettingsContent(
    performHaptic: () -> Unit,
    topPadding: Dp = 0.dp,
    showSystemApps: Boolean = false,
    searchExpanded: Boolean = false,
    onSearchExpandedChange: (Boolean) -> Unit = {},
    state: NotificationAppsUiState? = null,
) {
    val resolvedState = state ?: rememberNotificationAppsState(showSystemApps, performHaptic)
    val isMiuix = rememberMiuixStyle()
    var md3eSearchText by remember { mutableStateOf("") }

    SideEffect(searchExpanded) {
        if (!searchExpanded && md3eSearchText.isNotEmpty()) {
            md3eSearchText = ""
        }
    }

    val filteredApps = remember(resolvedState.appList, md3eSearchText, isMiuix) {
        if (isMiuix || md3eSearchText.isBlank()) {
            resolvedState.appList
        } else {
            resolvedState.appList.filter { (packageName, label) ->
                label.contains(md3eSearchText, ignoreCase = true) ||
                    packageName.contains(md3eSearchText, ignoreCase = true)
            }
        }
    }
    val (activeApps, inactiveApps) = remember(filteredApps, resolvedState.enabledApps) {
        partitionNotificationApps(filteredApps, resolvedState.enabledApps)
    }

    if (resolvedState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (isMiuix) {
                MiuixLoadingIndicator(size = 36.dp)
            } else {
                ContainedLoadingIndicator(
                    modifier = Modifier.size(48.dp),
                    indicatorColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    containerShape = MaterialTheme.shapes.large,
                    polygons = LoadingIndicatorDefaults.IndeterminateIndicatorPolygons
                )
            }
        }
    } else if (isMiuix) {
        MiuixNotificationAppsList(
            activeApps = activeApps,
            inactiveApps = inactiveApps,
            topPadding = topPadding,
            onToggle = resolvedState.onToggle
        )
    } else {
        BackHandler(enabled = searchExpanded) {
            onSearchExpandedChange(false)
        }
        Md3eNotificationAppsList(
            activeApps = activeApps,
            inactiveApps = inactiveApps,
            searchText = md3eSearchText,
            searchExpanded = searchExpanded,
            topPadding = topPadding,
            onSearchTextChange = { md3eSearchText = it },
            onCloseSearch = { onSearchExpandedChange(false) },
            onToggle = resolvedState.onToggle
        )
    }
}

@Composable
fun MiuixNotificationAppsSearchOverlay(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    state: NotificationAppsUiState,
    blurEnabled: Boolean,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val statusBars = WindowInsets.statusBars
    val safeDrawing = WindowInsets.safeDrawing
    val overlayListState = rememberLazyListState()
    val scrollOffset by remember(overlayListState) {
        computedStateOf {
            (overlayListState.firstVisibleItemIndex * 300 +
                overlayListState.firstVisibleItemScrollOffset).toFloat()
        }
    }
    val searchBarSpace = GlassSearchOverlayDefaults.BarHeight +
        GlassSearchOverlayDefaults.VerticalPadding * 2 +
        8.dp
    val resultContentPadding = remember(density, statusBars, safeDrawing, searchBarSpace) {
        object : PaddingValues {
            override fun calculateLeftPadding(layoutDirection: LayoutDirection) = 0.dp
            override fun calculateTopPadding() =
                with(density) { statusBars.getTop(this).toDp() } + searchBarSpace
            override fun calculateRightPadding(layoutDirection: LayoutDirection) = 0.dp
            override fun calculateBottomPadding() =
                16.dp + with(density) { safeDrawing.getBottom(this).toDp() }
        }
    }

    GlassSearchOverlay(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        label = "搜索应用名称或包名",
        scrollOffset = { scrollOffset },
        blurEnabled = blurEnabled,
    ) { query ->
        LaunchedEffect(query) {
            overlayListState.scrollToItem(0)
        }
        if (query.isBlank()) {
            Box(modifier = Modifier.fillMaxSize())
        } else if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.Center) {
                MiuixLoadingIndicator(size = 36.dp)
            }
        } else {
            val filtered = remember(state.appList, query) {
                state.appList.filter { (packageName, label) ->
                    label.contains(query, ignoreCase = true) ||
                        packageName.contains(query, ignoreCase = true)
                }
            }
            val (activeApps, inactiveApps) = remember(filtered, state.enabledApps) {
                partitionNotificationApps(filtered, state.enabledApps)
            }
            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.Center) {
                    MiuixText(
                        text = "未找到匹配的应用",
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            } else {
                LazyColumn(
                    state = overlayListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = resultContentPadding,
                ) {
                    if (activeApps.isNotEmpty()) {
                        item { SmallTitle(text = "已启用 (${activeApps.size})") }
                        items(
                            activeApps,
                            key = { "search_on_${it.first}" },
                            contentType = { NOTIFICATION_APP_CONTENT_TYPE },
                        ) { (packageName, label) ->
                            MiuixAppToggleItem(
                                context = context,
                                packageName = packageName,
                                label = label,
                                enabled = true,
                                onToggle = { state.onToggle(packageName, it) }
                            )
                        }
                    }
                    if (inactiveApps.isNotEmpty()) {
                        item { SmallTitle(text = "未启用 (${inactiveApps.size})") }
                        items(
                            inactiveApps,
                            key = { "search_off_${it.first}" },
                            contentType = { NOTIFICATION_APP_CONTENT_TYPE },
                        ) { (packageName, label) ->
                            MiuixAppToggleItem(
                                context = context,
                                packageName = packageName,
                                label = label,
                                enabled = false,
                                onToggle = { state.onToggle(packageName, it) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiuixNotificationAppsList(
    activeApps: List<Pair<String, String>>,
    inactiveApps: List<Pair<String, String>>,
    topPadding: Dp,
    onToggle: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = topPadding,
            bottom = 16.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        )
    ) {
        item {
            MiuixCard(modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MiuixTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiuixIcon(
                        imageVector = MiuixIcons.Symbol.Info.vector(),
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    MiuixText(
                        text = "选择需要监听通知的应用，开启后将自动识别这些应用通知中的取件码和取餐码",
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onPrimaryContainer,
                        lineHeight = 18.sp
                    )
                }
            }
        }
        if (activeApps.isNotEmpty()) {
            item { SmallTitle(text = "已启用 (${activeApps.size})") }
            items(
                activeApps,
                key = { it.first },
                contentType = { NOTIFICATION_APP_CONTENT_TYPE },
            ) { (packageName, label) ->
                MiuixAppToggleItem(
                    context = context,
                    packageName = packageName,
                    label = label,
                    enabled = true,
                    onToggle = { onToggle(packageName, it) }
                )
            }
        }
        if (inactiveApps.isNotEmpty()) {
            item { SmallTitle(text = "未启用 (${inactiveApps.size})") }
            items(
                inactiveApps,
                key = { it.first },
                contentType = { NOTIFICATION_APP_CONTENT_TYPE },
            ) { (packageName, label) ->
                MiuixAppToggleItem(
                    context = context,
                    packageName = packageName,
                    label = label,
                    enabled = false,
                    onToggle = { onToggle(packageName, it) }
                )
            }
        }
    }
}

@Composable
private fun Md3eNotificationAppsList(
    activeApps: List<Pair<String, String>>,
    inactiveApps: List<Pair<String, String>>,
    searchText: String,
    searchExpanded: Boolean,
    topPadding: Dp,
    onSearchTextChange: (String) -> Unit,
    onCloseSearch: () -> Unit,
    onToggle: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(
                top = topPadding,
                bottom = 16.dp + WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()
            )
        ) {
            item {
                AnimatedVisibility(
                    visible = searchExpanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    OutlinedTextField(
                        value = searchText,
                        onValueChange = onSearchTextChange,
                        placeholder = { Md3eText("搜索应用名称或包名") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        shape = RoundedCornerShape(16.dp),
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    if (searchText.isNotEmpty()) onSearchTextChange("") else onCloseSearch()
                                },
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "关闭搜索")
                            }
                        },
                    )
                }
            }
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
                ) {
                    Md3eText(
                        text = "选择需要监听通知的应用，开启后将自动识别这些应用通知中的取件码和取餐码",
                        modifier = Modifier.padding(16.dp),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        lineHeight = 18.sp
                    )
                }
            }
            if (activeApps.isNotEmpty()) {
                item {
                    Md3eText(
                        text = "已启用 (${activeApps.size})",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(
                    activeApps,
                    key = { it.first },
                    contentType = { NOTIFICATION_APP_CONTENT_TYPE },
                ) { (packageName, label) ->
                    Md3eAppToggleItem(
                        context = context,
                        packageName = packageName,
                        label = label,
                        enabled = true,
                        onToggle = { onToggle(packageName, it) }
                    )
                }
            }
            if (inactiveApps.isNotEmpty()) {
                item {
                    Md3eText(
                        text = "未启用 (${inactiveApps.size})",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(
                    inactiveApps,
                    key = { it.first },
                    contentType = { NOTIFICATION_APP_CONTENT_TYPE },
                ) { (packageName, label) ->
                    Md3eAppToggleItem(
                        context = context,
                        packageName = packageName,
                        label = label,
                        enabled = false,
                        onToggle = { onToggle(packageName, it) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MiuixAppToggleItem(
    context: Context,
    packageName: String,
    label: String,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val iconSizePx = with(LocalDensity.current) { 40.dp.roundToPx() }
    val icon = rememberApplicationIcon(context, packageName, iconSizePx)
    MiuixCard(modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            icon?.let {
                Image(
                    bitmap = it,
                    contentDescription = label,
                    modifier = Modifier.size(40.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                MiuixText(
                    text = label,
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurface
                )
                MiuixText(
                    text = packageName,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
            MiuixSwitch(checked = enabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun Md3eAppToggleItem(
    context: Context,
    packageName: String,
    label: String,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val iconSizePx = with(LocalDensity.current) { 40.dp.roundToPx() }
    val icon = rememberApplicationIcon(context, packageName, iconSizePx)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            icon?.let {
                Image(
                    bitmap = it,
                    contentDescription = label,
                    modifier = Modifier.size(40.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Md3eText(text = label, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Md3eText(
                    text = packageName,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
            Md3eSwitch(checked = enabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun rememberApplicationIcon(
    context: Context,
    packageName: String,
    sizePx: Int,
): ImageBitmap? {
    var icon by remember(packageName, sizePx) {
        mutableStateOf(NotificationAppIconCache.peek(packageName, sizePx))
    }
    LaunchedEffect(packageName, sizePx) {
        if (icon == null) {
            icon = withContext(Dispatchers.IO) {
                NotificationAppIconCache.getOrLoad(context, packageName, sizePx)
            }
        }
    }
    return icon
}

/** 通知应用图标独立缓存：按包名 + 显示尺寸缓存已降采样的缩略图。 */
private object NotificationAppIconCache {
    private val cache = LruCache<String, ImageBitmap>(96)

    private fun key(packageName: String, sizePx: Int) = "$packageName@$sizePx"

    fun peek(packageName: String, sizePx: Int): ImageBitmap? = cache.get(key(packageName, sizePx))

    fun getOrLoad(context: Context, packageName: String, sizePx: Int): ImageBitmap? {
        val cacheKey = key(packageName, sizePx)
        cache.get(cacheKey)?.let { return it }
        val drawable: Drawable = runCatching {
            context.packageManager.getApplicationIcon(packageName)
        }.getOrNull() ?: return null
        val bitmap = runCatching { drawable.toBitmap(sizePx, sizePx) }.getOrNull() ?: return null
        return bitmap.asImageBitmap().also { cache.put(cacheKey, it) }
    }
}

internal fun partitionNotificationApps(
    apps: List<Pair<String, String>>,
    enabledApps: Map<String, Boolean>,
): Pair<List<Pair<String, String>>, List<Pair<String, String>>> =
    apps.partition { (packageName, _) -> enabledApps[packageName] == true }

private const val NOTIFICATION_APP_CONTENT_TYPE = "notification_app"
