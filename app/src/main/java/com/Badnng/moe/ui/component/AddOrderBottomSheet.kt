package com.Badnng.moe.ui.component

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon as Md3eIcon
import androidx.compose.material3.IconButton as Md3eIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text as Md3eText
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Badnng.moe.ocr.RecognitionResult
import com.Badnng.moe.recognition.RecognitionExecutionMetadata
import com.Badnng.moe.recognition.RecognizedOrderFactory
import com.Badnng.moe.ui.miuix.LocalPageBackdrop
import com.Badnng.moe.viewmodel.OrderViewModel
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.icon.symbol.Scan
import com.Badnng.moe.ui.miuix.vector
import top.yukonga.miuix.kmp.theme.LocalDismissState
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AddOrderBottomSheet(
    show: Boolean,
    viewModel: OrderViewModel,
    onDismiss: () -> Unit,
    isMiuix: Boolean = true,
) {
    if (!isMiuix) {
        if (show) {
            Md3eAddOrderBottomSheet(
                viewModel = viewModel,
                onDismiss = onDismiss,
            )
        }
        return
    }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val performHaptic = {
        if (prefs.getBoolean("haptic_enabled", true)) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    var showSheet by remember { mutableStateOf(show) }
    // 纯同步状态同步，无挂起/IO：用 SideEffect(show) 代替每次重组都起协程的 LaunchedEffect。
    SideEffect(show) {
        showSheet = show
    }
    val scrollState = rememberScrollState()
    val pageBackdrop = LocalPageBackdrop.current

    GlassBottomSheet(
        show = showSheet,
        backdrop = pageBackdrop,
        modifier = Modifier.miuixBottomSheetBlurTracker(),
        dimColor = androidx.compose.ui.graphics.Color.Transparent,
        progressiveBlur = true,
        title = "添加记录",
        allowDismiss = true,
        enableNestedScroll = true,
        onDismissRequest = { showSheet = false },
        onDismissFinished = {
            onDismiss()
        },
        scrollOffset = { scrollState.value.toFloat() },
    ) { contentPadding ->
        val dismiss = LocalDismissState.current

        var text by remember { mutableStateOf("") }
        var detectedQrData by remember { mutableStateOf<String?>(null) }
        var orderType by remember { mutableStateOf("餐食") }
        var brandName by remember { mutableStateOf<String?>(null) }
        var pickupLocation by remember { mutableStateOf<String?>(null) }
        var recognizedFullText by remember { mutableStateOf<String?>(null) }
        var imageSourceApp by remember { mutableStateOf<String?>(null) }
        var imageSourcePackage by remember { mutableStateOf<String?>(null) }
        var recognitionMetadata by remember { mutableStateOf<RecognitionExecutionMetadata?>(null) }
        var additionalRecognizedResults by remember { mutableStateOf(emptyList<RecognitionResult>()) }
        val options = listOf("餐食", "饮品", "快递")
        var screenshotPath by remember { mutableStateOf<String?>(null) }

        val photoPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                coroutineScope.launch {
                    // 保持改前可见时序：先在 IO 解析来源，回 Main 更新来源并立即清空上一次识别
                    // 状态，最后才进入解码/识别/落盘（见 recognizeImportedImage）。
                    val source = resolveImportedImageSource(context, uri)
                    imageSourceApp = source.appName
                    imageSourcePackage = source.packageName
                    recognizedFullText = null
                    recognitionMetadata = null
                    additionalRecognizedResults = emptyList()
                    screenshotPath = null
                    val outcome = recognizeImportedImage(context, uri, source)
                    recognitionMetadata = outcome.metadata
                    additionalRecognizedResults = outcome.additionalResults
                    screenshotPath = outcome.screenshotPath
                    recognizedFullText = outcome.primary?.fullText?.takeIf { it.isNotBlank() }
                    text = outcome.primary?.code ?: ""
                    detectedQrData = outcome.primary?.qr
                    outcome.primary?.let { primary ->
                        orderType = primary.type
                        brandName = primary.brand
                        pickupLocation = primary.pickupLocation
                    }
                    if (outcome.successfulCodeCount > 1) {
                        Toast.makeText(
                            context,
                            "识别到 ${outcome.successfulCodeCount} 个取件码，添加时将一并保存",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(contentPadding)
                .windowInsetsPadding(
                    WindowInsets.systemBars
                        .union(WindowInsets.displayCutout)
                        .exclude(WindowInsets.ime)
                        .only(WindowInsetsSides.Bottom),
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                GlassTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = "输入取餐码/取件码",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        IconButton(onClick = {
                            performHaptic()
                            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(
                                if (detectedQrData != null) MiuixIcons.Symbol.Scan.vector(size = 28.dp) else MiuixIcons.Symbol.Photos.vector(size = 28.dp),
                                contentDescription = "选择图片识别",
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                )
                GlassCard {
                    GlassDropdownPreference(
                        title = "类别",
                        items = options,
                        selectedIndex = options.indexOf(orderType).coerceAtLeast(0),
                        backdrop = pageBackdrop,
                        onSelectedIndexChange = { index ->
                            performHaptic()
                            orderType = options[index]
                        }
                    )
                }
                if (detectedQrData != null) {
                    Text("已识别到二维码信息", fontSize = 12.sp, color = MiuixTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp))
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassDialogButton(
                        onClick = {
                            performHaptic()
                            dismiss?.invoke()
                        },
                        role = GlassDialogButtonRole.Normal,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("取消", style = MiuixTheme.textStyles.button)
                    }
                    GlassDialogButton(
                        onClick = {
                            performHaptic()
                            val hasImportedImage = screenshotPath != null
                            val order = if (hasImportedImage && recognitionMetadata != null) {
                                RecognizedOrderFactory.fromValues(
                                    takeoutCode = text,
                                    metadata = recognitionMetadata!!,
                                    qrCodeData = detectedQrData,
                                    screenshotPath = screenshotPath.orEmpty(),
                                    recognizedText = "图片识别",
                                    orderType = orderType,
                                    brandName = brandName,
                                    sourceApp = imageSourceApp ?: "图片识别",
                                    sourcePackage = imageSourcePackage,
                                    fullText = recognizedFullText,
                                    pickupLocation = pickupLocation,
                                )
                            } else {
                                RecognizedOrderFactory.manual(
                                    takeoutCode = text,
                                    qrCodeData = detectedQrData,
                                    orderType = orderType,
                                    brandName = brandName,
                                    fullText = recognizedFullText,
                                    pickupLocation = pickupLocation,
                                )
                            }
                            viewModel.addOrder(order)
                            val metadata = recognitionMetadata
                            val sharedScreenshotPath = screenshotPath
                            if (metadata != null && sharedScreenshotPath != null) {
                                additionalRecognizedResults
                                    .filterNot { it.code == text }
                                    .mapNotNull { result ->
                                        RecognizedOrderFactory.fromRecognition(
                                            result = result,
                                            metadata = metadata,
                                            screenshotPath = sharedScreenshotPath,
                                            recognizedText = "图片识别",
                                            sourceApp = imageSourceApp ?: "图片识别",
                                            sourcePackage = imageSourcePackage,
                                        )
                                    }
                                    .forEach(viewModel::addOrder)
                            }
                            dismiss?.invoke()
                        },
                        role = GlassDialogButtonRole.Primary,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("添加", style = MiuixTheme.textStyles.button)
                    }
                }
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Md3eAddOrderBottomSheet(
    viewModel: OrderViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val performHaptic = {
        if (prefs.getBoolean("haptic_enabled", true)) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = BottomSheetDefaults.ExpandedShape,
        sheetMaxWidth = 640.dp,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        var text by remember { mutableStateOf("") }
        var detectedQrData by remember { mutableStateOf<String?>(null) }
        var orderType by remember { mutableStateOf("餐食") }
        var brandName by remember { mutableStateOf<String?>(null) }
        var pickupLocation by remember { mutableStateOf<String?>(null) }
        var recognizedFullText by remember { mutableStateOf<String?>(null) }
        var imageSourceApp by remember { mutableStateOf<String?>(null) }
        var imageSourcePackage by remember { mutableStateOf<String?>(null) }
        var recognitionMetadata by remember { mutableStateOf<RecognitionExecutionMetadata?>(null) }
        var additionalRecognizedResults by remember { mutableStateOf(emptyList<RecognitionResult>()) }
        var expanded by remember { mutableStateOf(false) }
        val options = listOf("餐食", "饮品", "快递")
        var screenshotPath by remember { mutableStateOf<String?>(null) }

        val photoPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                coroutineScope.launch {
                    // 保持改前可见时序：先在 IO 解析来源，回 Main 更新来源并立即清空上一次识别
                    // 状态，最后才进入解码/识别/落盘（见 recognizeImportedImage）。
                    val source = resolveImportedImageSource(context, uri)
                    imageSourceApp = source.appName
                    imageSourcePackage = source.packageName
                    recognizedFullText = null
                    recognitionMetadata = null
                    additionalRecognizedResults = emptyList()
                    screenshotPath = null
                    val outcome = recognizeImportedImage(context, uri, source)
                    recognitionMetadata = outcome.metadata
                    additionalRecognizedResults = outcome.additionalResults
                    screenshotPath = outcome.screenshotPath
                    recognizedFullText = outcome.primary?.fullText?.takeIf { it.isNotBlank() }
                    text = outcome.primary?.code ?: ""
                    detectedQrData = outcome.primary?.qr
                    outcome.primary?.let { primary ->
                        orderType = primary.type
                        brandName = primary.brand
                        pickupLocation = primary.pickupLocation
                    }
                    if (outcome.successfulCodeCount > 1) {
                        Toast.makeText(
                            context,
                            "识别到 ${outcome.successfulCodeCount} 个取件码，添加时将一并保存",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Md3eText(
                text = "添加记录",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 20.dp),
            )

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Md3eText("输入取餐码/取件码") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        Md3eIconButton(
                            onClick = {
                                performHaptic()
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        ) {
                            Md3eIcon(
                                imageVector = if (detectedQrData != null) {
                                    Icons.Default.QrCodeScanner
                                } else {
                                    Icons.Default.PhotoLibrary
                                },
                                contentDescription = "选择图片识别",
                                tint = if (detectedQrData != null) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    },
                )

                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                ) {
                    OutlinedTextField(
                        value = orderType,
                        onValueChange = {},
                        readOnly = true,
                        label = { Md3eText("类别") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        options.forEach { selectionOption ->
                            DropdownMenuItem(
                                text = { Md3eText(selectionOption) },
                                onClick = {
                                    performHaptic()
                                    orderType = selectionOption
                                    expanded = false
                                },
                            )
                        }
                    }
                }

                if (detectedQrData != null) {
                    Md3eText(
                        text = "已识别到二维码信息",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            performHaptic()
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Md3eText("取消")
                    }
                    Button(
                        onClick = {
                            performHaptic()
                            val hasImportedImage = screenshotPath != null
                            val order = if (hasImportedImage && recognitionMetadata != null) {
                                RecognizedOrderFactory.fromValues(
                                    takeoutCode = text,
                                    metadata = recognitionMetadata!!,
                                    qrCodeData = detectedQrData,
                                    screenshotPath = screenshotPath.orEmpty(),
                                    recognizedText = "图片识别",
                                    orderType = orderType,
                                    brandName = brandName,
                                    sourceApp = imageSourceApp ?: "图片识别",
                                    sourcePackage = imageSourcePackage,
                                    fullText = recognizedFullText,
                                    pickupLocation = pickupLocation,
                                )
                            } else {
                                RecognizedOrderFactory.manual(
                                    takeoutCode = text,
                                    qrCodeData = detectedQrData,
                                    orderType = orderType,
                                    brandName = brandName,
                                    fullText = recognizedFullText,
                                    pickupLocation = pickupLocation,
                                )
                            }
                            viewModel.addOrder(order)
                            val metadata = recognitionMetadata
                            val sharedScreenshotPath = screenshotPath
                            if (metadata != null && sharedScreenshotPath != null) {
                                additionalRecognizedResults
                                    .filterNot { it.code == text }
                                    .mapNotNull { result ->
                                        RecognizedOrderFactory.fromRecognition(
                                            result = result,
                                            metadata = metadata,
                                            screenshotPath = sharedScreenshotPath,
                                            recognizedText = "图片识别",
                                            sourceApp = imageSourceApp ?: "图片识别",
                                            sourcePackage = imageSourcePackage,
                                        )
                                    }
                                    .forEach(viewModel::addOrder)
                            }
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Md3eText("添加")
                    }
                }
            }
        }
    }
}
