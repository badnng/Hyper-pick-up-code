# 澎湃记 Jetpack Compose 性能优化方案 V2（核验修订版）

- 日期：2026-12-02
- 输入：Kimi K3.1 Pro《compose-performance-optimization-plan.md》（V1，761 行；本文件不修改 V1）
- 性质：V1 的勘误、重排与补齐。未在 V2 单列的 V1 条目视为维持原文，优先级按本文件 §3/§4 调整。
- 核验方式：只读源码 + 现有 debug/release APK 产物 + Gradle 依赖缓存/字节码；**未编译、未跑 Macrobenchmark**，所有收益仍需真机验证。
- 总体结论：V1 行号定位准确率高（抽查 ±1–2 行），约束意识强；但有 15 处判断/归因/修复方案需修正，并漏掉 4 个更高危项：**导入图片时 OCR 推理在主线程、存储圆柱手势被状态写取消、时间选择器分钟越界崩溃、自定义图标缓存不失效**。

## 0. 决策摘要

1. **立即修（P0）**：导入图片链路（含 OCR 推理/模型初始化）、存储圆柱拖动、时间选择器越界；这三项都能静态确认，不依赖 Profile。
2. **先修功能缺陷，再谈性能**：自定义图标缓存失效、存储圆柱跨段拖动断触、时间选择器崩溃。它们不是优化项，是用户可见的坏行为。
3. **维持 V1 方向但改细节**：Miuix 弹层进度、runBlocking、详情首帧、二维码首次生成、图片/图标同步解码、InnerShadow/InteractiveHighlight/Morph/OCR 覆盖层、Prompt 编辑器。
4. **降级或不要按 V1 原样执行**：8.1 归因、9.2 合并 Room Flow、9.3 单接收器、11.2 onSizeChanged、11.3 SideEffect、11.5 自定义 Layout、11.4 小组件缓存模型（见 §2 勘误表）。
5. **先 Profile 再排期**：V1 §12 的 Profile 项全部保留；另加组订单 Flow 合并、预测返回 provider 化、关于页自定义 Layout。

## 1. 已核验的版本与环境前提（覆盖 V1 的错误判断）

| 项目 | V1 说法 | 实测（2026-12-02） | 证据 |
|---|---|---|---|
| Compose 版本 | 当前版本不能直接用 computedStateOf / keyed SideEffect（§3.3、§11.3） | **1.13.0-rc01**；computedStateOf 与 1.12+ 的 SideEffect(keys) 均可用 | debug APK 的 META-INF/androidx.compose.*.version 均为 1.13.0-rc01；debug dex 可检出 computedStateOf/ComputedState |
| Material3 | 未声明 | **1.5.0-alpha22**（libs 字面值 1.5.0-alpha19 被抬升） | APK 的 META-INF/androidx.compose.material3_material3.version |
| 版本来源 | 按 libs.versions.toml 字面值理解 | BOM 2025.05.01 被 Miuix 0.9.5-rc01 的传递依赖覆盖，不能只看 toml | gradle/libs.versions.toml:10-11,29 + 依赖缓存 1.13.0-rc01 |
| Release 配置 | R8/shrink/proguard-android-optimize 已启用（§13） | 准确 | app/build.gradle.kts:97-106 |
| Baseline Profile | 源码未发现；旧 APK 的 Profile 不能替代 | 源码确无应用自有 profile；但 **release APK 已含库合并的 assets/dexopt/baseline.prof（12,840 B）+ baseline.profm（1,771 B）**；缺的是应用自有 baseline-prof.txt 与 benchmark 模块 | release APK 打包内容 |
| Benchmark 前置 | 只写"用 Release 等价变体" | 还缺：settings 仅 :app（settings.gradle.kts:36）、Manifest 无 <profileable>、release signingConfig 无密钥时为 null（app/build.gradle.kts:102）、ABI 仅 arm64、compileSdk 37 | 上述文件 |

**结论**：V1 §3.3、§11.3 的两处"当前版本不支持"作废；§13 的"无 Profile"应改为"无应用自有 Profile，库合并 Profile 已随包"。

## 2. V1 勘误表（必须改）

| # | V1 位置 | V1 说法 | 核验结果 | V2 处理 |
|---|---|---|---|---|
| E1 | §3.3 | 当前 Compose 版本不能直接使用 computedStateOf | 实际 1.13.0-rc01，可用 | 直接用 computedStateOf |
| E2 | §11.3 | 不能假定支持 Compose 1.12+ keyed SideEffect(keys) | 实际 1.13.0-rc01，可用（含 vararg 重载） | 直接用 SideEffect(keys)，不必 remember last-key 绕路 |
| E3 | §8.1 | 每次 filter 创建新列表，使 remember(currentSelectableOrders) 与 ID Set 派生"数据未变也重新执行" | remember 的 key 比较用 equals；List 结构相等时命中缓存，不会重算 | 降为 P2；真正浪费是 filter{} 在每次重组执行（MiuixCaptureScreen.kt:261/604），且 remember(key=list) 本身 O(N) 比较，收益需 benchmark |
| E4 | §9.2 | 三路 Room 观察会"进一步引起多路 StateFlow 更新和页面重组" | MutableStateFlow 对结构相等的 List 不发值，不会连锁重组；真正成本是 3+3 条查询重跑 + 6 次 O(N) equals | 先测；若合并必须保留 SharingStarted.Eagerly，不能改 WhileSubscribed（见 E4b） |
| E4b | §9.2 方案 | 在 Default 派生待取/已取列表 | 手表 WearableSyncManager 直接读 incompleteOrders.value / completedOrders.value（WearableSyncManager.kt:782、905-906），WhileSubscribed 会让它读到空/旧值 | 合并后这两个流必须 Eagerly，或提供同步快照接口 |
| E5 | §4.1 | "统一二维码生成器"（暗含三处各写一份） | 两处已共用 generateQrCode（CaptureScreen.kt:906、MiuixCaptureScreen.kt:1002）；只有 OrderQuickViewActivity.kt:552-566 独立实现，且已是 RGB_565 | 只把首次生成挪到后台；不预生成全量订单二维码 |
| E6 | §4.2 | 打开详情时 OCR JSON 解码立即支付成本（OrderDetailHost.kt:77-86） | 该段被 ocrDebugEnabled 门控（默认 false，OrderDetailHost.kt:74-79）；真正无门控的是 SecureApiKeyStore.exportApiKeys() 与 OrderDiagnosticReportFormatter.build（含 OrderDetailPresentation.kt:181 的 engine decode） | 位置清单改为"延迟密钥导出 + 报告构建"，不要改错目标 |
| E7 | §11.3 | SimpleRuleCenterContent.kt:247-253 是同步状态通知，可改 SideEffect | 实际是 repository.load() / wordRepo.load() 磁盘读取 + 状态回写（247-252） | 不可 SideEffect；保留 LaunchedEffect，必要时再 withContext(IO) |
| E8 | §11.2 | 只读尺寸的 onGloballyPositioned 改 onSizeChanged | 两者都在 Layout 阶段写状态，若该状态在 Composition 被读，仍是 Layout→Composition 反向写，只是回调节流 | 改为 Modifier.layout/自定义 Layout 或消除对测量值的依赖；onSizeChanged 不算修复 |
| E9 | §11.5 | 用自定义 Layout 同时测量 header、正文和 spacer，在 Layout 阶段算高度 | 正文在 LazyColumn 的 item 内（SettingsAbout.kt:650-674），外部 Layout 测不到未组合 item 高度 | 不可直接实现；降 P2，另设计固定 reserve 或 item 内 layout |
| E10 | §11.4 | 小组件图标"不回收共享缓存 Bitmap" | 实际 OrderWidgetBrandIcons.kt:12 用 useCache=false 独立解码，再缩到 64px 并回收（12-23）；风险不是回收，而是新增缓存不要写 BrandIconResolver 的 brand-key 缓存 | 新增独立缩略图缓存，key 带 path+mtime+size |
| E11 | §9.3 | 屏幕级单接收器"集中维护 requestCode → scheduled" | FIRED 广播不带 requestCode（ScheduledNotificationReceiver.kt:27 只 setPackage），接收器无法知道哪条触发 | 先给广播加 requestCode/is_group extra，再谈集中化 |
| E12 | §10.2 | pointerInput(items, geometry, ...) 随几何动画重启 | 正确；但还漏了 selectedItemId key（SettingsStorage.kt:699），拖动中写选中态会取消手势，跨段拖动断触（现存功能 bug） | 移除两个 key，改用 rememberUpdatedState/lambda provider |
| E13 | §13 | 当前"无 Baseline Profile / 旧 APK 不能替代" | 源码无应用自有 profile 属实；但 release APK 已有库合并 profile，表述需限定 | 修正为"已有库 profile，缺应用自有 profile 与生成链路"；补 benchmark 前置清单 |
| E14 | §2 总表 | 18 行覆盖全文 | 正文有 30+ 子项，§10.3、§11.3、§11.5、§12 均未进总表，无法按表核对覆盖率 | 总表应与正文条目一一对应或直接改用任务清单 |

## 3. P0：先修（可静态确认，不依赖 Profile）

### P0-1 导入图片链路：OCR 推理/模型初始化/解码/保存仍在主线程

**证据链**

- AddOrderBottomSheet.kt:156-205（MD3E）与 :372-427（Miuix）：rememberCoroutineScope().launch 后依次执行 ImageSourceMetadataResolver.resolve → ImageDecoder.decodeBitmap → RecognitionRouter.recognizeImage → ScreenshotStorage.saveBitmap，全程无 withContext。
- RecognitionRouter.kt:40-47 的 recognizeImage 是 suspend，但 offlineRecognizeImage（265-346）内直接 helper.initOcr()、helper.recognizeAll(...)，没有切线程（仅 ML Kit 条码扫描显式切 Main，402-407）。
- TextRecognitionHelper.kt:39 initOcr() → paddleOcr.initAsync()；:55 recognizeAll → paddleOcr.recognizeAsync(...)。
- PaddleOcrHelper.kt:178-267 的 initAsync 在调用线程上做 OpenCV/NPU 初始化；:271+ 的 recognizeAsync 在 recognitionMutex 内直接 currentOcr.recognize(bitmap)。

**影响**：一次导入 = 元数据 + 全尺寸解码 + 模型初始化 + OCR 推理 + PNG 编码保存全部跑在主线程；用户选任意分辨率图片时可能卡住数百毫秒到数秒，远超 V1 列出的"解码和保存"。

**改法**

1. 两个 UI 路径：元数据、解码、saveBitmap 放 Dispatchers.IO；Compose 状态赋值/Toast 回 Main。
2. RecognitionRouter.recognizeImage 内把 CPU 密集识别段放 Dispatchers.Default（withContext(Default) { offlineRecognizeImage(...) }），保留条码扫描的 Main 切换；在线识别路径的网络/解析同样不应占用 Main。
3. 这不改变识别语义、结果顺序、去重、字段映射；V1 的"不改变 RecognitionRouter 识别流程"应理解为不改结果与触发，不是不能加 dispatcher。

**验收**：导入 4000×3000 图片，Perfetto 主线程无 >50ms 长任务；识别结果与改前逐字段一致；在线/离线、MD3E/Miuix、四种触发方式全部回归。

### P0-2 存储圆柱：手势被状态写取消 + 逐帧组合

**证据**

- SettingsStorage.kt:625-662：fillProgress 由 animateFloatAsState 在 Composition 读取，并作为 remember(items, chartSize, density, fillProgress) 的 key，每个动画 tick 重算几何并重组。
- SettingsStorage.kt:699：pointerInput(items, geometry, selectedItemId, isLoading)。geometry 随填充动画逐帧变化 → 手势协程每帧重启；拖动中点击分类会写 selectedItemId（765/950）→ 手势在拖动中被取消，跨段拖动断触。

**改法**

- fillProgress 只保留在 Draw 阶段读取（Canvas/drawWithCache 内 animate 或用 Animatable + graphicsLayer），几何计算移到绘制/布局阶段。
- pointerInput 不再以 geometry/selectedItemId 为 key；用 rememberUpdatedState 或 provider 在事件发生时取最新几何与选中态。
- 保留圆柱升起、选中淡入淡出、引导线、拖动手势的时长与视觉语义。

**验收**：从第一段按住拖到第二段不中断；拖动全程无逐帧重组（trace 中该组件 recomposition 计数不随 fill 动画增长）。

### P0-3 时间选择器分钟越界崩溃

**证据**：CaptureScreen.kt:2158-2161：

```kotlin
val timePickerState = rememberTimePickerState(
    initialHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
    initialMinute = Calendar.getInstance().get(Calendar.MINUTE) + 5,
)
```

material3 1.5.0-alpha22 的 TimePickerStateImpl 构造函数对 minute 有 require(minute in 0..59)，越界抛 IllegalArgumentException: initialMinute should be in [0..59] range（已用字节码核验）。因此**每小时最后 5 分钟（55–59 分）点开自定义时间选择器必崩**。

**改法**：用 Calendar 先 add(MINUTE, 5) 再取 hour/minute（保留跨小时进位）；不要直接 +5。

**验收**：55、56、57、58、59 分以及 23:55–23:59 打开选择器均正常，默认值仍为当前时间 +5 分钟。

## 4. P1：按修正后的方案执行

### 4.1 Miuix 弹层进度（V1 §3.3，方向成立，补约束）

- 位置：MiuixPageUtils.kt:168-211、:389-447，OnboardingScreen.kt:1134-1145。
- 现状成立：父级读 BlurState.progress.floatValue 与 animatedProgress.value；LaunchedEffect(rawProgress) 以逐像素进度为 key 反复取消/重建。
- 修正后的改法：
  1. 拆出独立 Scrim 子组件，父页面不订阅逐帧进度；进度只经 CompositionLocal/lambda 下传。
  2. 单个长期 LaunchedEffect(Unit) { snapshotFlow { BlurState.progress.floatValue }.collectLatest { ... } }：拖拽 snapTo 保持 1:1，归零时执行原 120–200ms 退出动画。
  3. 先确认 Miuix effects 回调确实在 Draw 阶段执行，再在 effects 内读进度；不要在 Composition 读。
  4. 不要按 V1 的"0.003f 阈值量化重组"补充实现——现有 MiuixModalScrim 已有 0.003f 早退，量化可能改变退出观感。
- 验收：拖拽跟手无延迟；退出时序仍 120–200ms；页面 content 在拖拽期间不重组。

### 4.2 Miuix 详情 runBlocking（V1 §3.2，补取消保护）

- 位置：MiuixHomeScreen.kt:811-813、:1002-1004、:1019-1029。
- 成立部分：组合期同步查询、点击完成时同步 DAO。
- 修正：完成操作不要放页面协程——页面退出会取消 scope，两次 DAO 可能只执行一半，onMarkAllCompletedDone() 也可能在页面销毁后调用。放 ViewModel scope（或 NonCancellable），成功后再发关闭事件；cache miss 用异步查询，保留 null 不渲染分支。
- 验收：完成按钮点击后 DB 写入完整；快速返回不丢写；详情关闭时序不变。

### 4.3 详情首帧（V1 §4.2，改目标）

- 真正可延迟的是 SecureApiKeyStore.exportApiKeys()（OrderDetailHost.kt:108-110）与 OrderDiagnosticReportFormatter.build（111-120，含 OrderDetailPresentation.kt:181 的 engine decode）；证据截图存在性/宽高比保留首帧。
- OCR 明细解码（77-86）已受 debug 开关门控，不要重复包装。
- 应用版本、进程级不变信息只解析一次。

### 4.4 二维码（V1 §4.1，缩范围）

- 只处理首次生成在主线程：CaptureScreen.kt:906、MiuixCaptureScreen.kt:997-1005 共用 generateQrCode（1321-1333，已是 IntArray+setPixels）；OrderQuickViewActivity.kt:552-566 可改用同一函数（200×200）。
- 生成放到 Dispatchers.Default 并按 qrCodeData + size 缓存；不要为所有订单预生成二维码（列表内存/CPU 放大）。
- 保持"弹窗出现即二维码"，不新增 loading/占位。

### 4.5 图片/图标同步读取（V1 §4.3/§4.4，保留并补证据）

- SimpleRuleCenterContent.kt:978-1004 在 Lazy item 内 BitmapFactory.decodeFile 全尺寸（58dp 展示），改为后台按 224px 解码 + 缓存/Coil；注意与 BrandIconResolver 缓存分开。
- GroupDetailScreen.kt:332-336、MiuixGroupDetailScreen.kt:441-447 的 decodeBounds 仍在 item 组合期 IO；按路径签名缓存，cache miss 后台预取。
- SettingsSponsor.kt:48-61、PrivacyConsentDialog.kt:61-63,244-246、SettingsRecognition.kt:240-244,433-437 按 V1 执行。

### 4.6 广播接收器（V1 §9.3，补协议前置）

- 现状成立：每个可见卡片注册一个 receiver + 各自 isScheduled（CaptureScreen.kt:1618-1631、1997-2010）。
- 但 ScheduledNotificationReceiver 发出的 FIRED 广播（receiver 第 27 行）没有 requestCode extra。集中化前先加 requestCode（必要时 is_group/order_id）extra；否则屏幕级接收器只能重查全部 N 个 requestCode，节省的是 receiver 注册而不是 prefs 读。
- 改完后按钮状态、广播响应、定时操作不变。

### 4.7 V1 其余 P1 条目（保留，微调优先级）

| 条目 | V2 判定 |
|---|---|
| §5.1 InnerShadow（透明/alpha=0 提前返回、layer 延迟创建、Outline 缓存、clipPath rewind） | 保留；shadow==null 已提前返回，需补 alpha<=0；layer 目前 onAttach 就创建（InnerShadow.kt:146-150），可延迟 |
| §5.2 InteractiveHighlight（Brush 复用） | 保留；透明度用 drawRect(brush, alpha=...) 表达，保留 Plus 混合 |
| §5.3 CardMorph Path/RoundRect 复用、覆盖进度去列表 | 保留；三处 morphFrame 参数不同，不能盲目合并 |
| §5.4 OCR 覆盖层 drawWithCache + TextLayoutResult 缓存 | 保留 |
| §5.5 OOBE Path 复用 | 保留 |
| §6.1 动画值改 lambda（QuickView/IdentityChooser/HomeScreen/MiuixHomeScreen/Onboarding） | 保留 |
| §6.2 预测返回 provider 化、顶栏 lerp 入 drawBehind、TabRow 隔离 | 保留；TabRow 不要整体 alpha |
| §7 Theme 双 scheme 缓存 | 降 P2（Theme 变更频率低，先测生成耗时） |
| §8.2 Lazy contentType | 保留；小静态列表按 V1 的"单独 benchmark"不强行改 |
| §8.3 自定义图标规则 key、品牌特征 Map 缓存 | 保留；"持久唯一 ID"需要数据模型/迁移，另立任务，不要夹在性能提交里 |
| §8.4 通知应用分区/图标缓存 | 保留；按 packageName 分 key，不合并不同包错误 |
| §10.1 Prompt 编辑器 lineStarts/文本测量/debounce | 保留；即时文本状态不变 |
| §10.2 存储圆柱 | 升 P0（见 P0-2） |
| §10.3 更新进度动画 | 保留；同时处理 SettingsAbout.kt:381-389 的 100ms 轮询（真正驱动源），百分比取整再重组 |
| §11.1 后台轮询 | 保留；repeatOnLifecycle(STARTED) + 回前台立即刷新 |
| §11.2 坐标监听 | 保留但修正：onSizeChanged 不是反向写修复；homeLaidOut 只写一次也要避免 Composition 读同一状态，优先 Modifier.layout/自定义 Layout；下拉关闭时移除监听 |
| §11.3 同步回调 LaunchedEffect | 仅 RulesScreen.kt:132、SettingsScreen.kt:128-131 可 SideEffect(keys)；SimpleRuleCenterContent 条目删除 |
| §11.4 Widget | 保留但按 E10 修正缓存模型；完成订单立即刷新 + generation 去重保留 |
| §11.5 关于页 | 降 P2（E9 不可直接实现） |

### 4.8 V2 新增（V1 漏掉的高频项）

1. **关于页 100ms 轮询 + 150f textureBlur**：SettingsAbout.kt:381-389 在下载弹窗显示期间每 100ms 写 downloadProgress；:839-875 两处 textureBlur(blurRadius = 150f)。改为订阅 UpdateHelper.currentProgress（StateFlow）或按帧节流，blur 复用 backdrop/降低半径先测。
2. **顶栏返回按钮逐帧组合读**：MiuixTopBarBackButton.kt:88-102 的 targetGlassProgress 由 derivedStateOf 读 collapseProgress() 并在 Composition 读入 animateFloatAsState，滚动收起区间（0.18–0.52）内逐帧重组按钮子树；改为绘制期读取/graphicsLayer 或让 blur 参数走 lambda。
3. **GroupDetail Lazy item 内 BoxWithConstraints**：GroupDetailScreen.kt:342 在 itemsIndexed 的 item 内（179-186），每次滚动/预取都触发子组合；用 Modifier.aspectRatio/普通 Box + 已知比例替代。
4. **时间选择器崩溃**：见 P0-3。
5. **图标缓存失效**：BrandIconResolver.kt:33,46-60 的缓存 key 只有 custom_${brandName}，saveCustomIcon（82-121）/saveCustomMappings（145-156）不清理，clearMemoryCache 只被 FairMemoryManager.kt:213 调用；替换同品牌图标后订单卡片/详情仍显示旧图，直到内存压力或重启。修 key（path+mtime+size）或在保存/删除时定点 evict。

## 5. P2 / Profile 后再定

- V1 §12 的 8 项（OOBE RenderEffect、DampedDrag、TimePicker composed/Shader、Lens、VisualEffectsPolicy、MiuixPageUtils sections、主题色 Path、静态 OOBE 大图）**核验全部成立**，保留。
- 新增待测：
  - §9.1 父级派生 ordersByGroupId：任何订单变更会让所有可见组的参数引用变化，可能从"每组一条查询"变成"全列表重组"；先测 Room 查询耗时与重组范围。
  - §9.2 合并 Room Flow：按 E4b 保留 Eagerly；先用 trace 证明 3+3 查询是热点。
  - §11.5 关于页 reserve 高度方案：固定 reserve 或 item 内 Modifier.layout，不要外部自定义 Layout。
  - §13 Baseline Profile：先补生成链路（见下节）。

## 6. Baseline Profile / Macrobenchmark 落地前置（V1 §13 修正版）

现状：

- Release 已启用 R8/shrinkResources/proguard-android-optimize（app/build.gradle.kts:97-106）。
- release APK 已有依赖库合并的 assets/dexopt/baseline.prof（12,840 B）+ baseline.profm（1,771 B）；无应用自有 baseline-prof.txt、无 benchmark 模块（settings.gradle.kts 仅 :app）。
- Manifest 无 <profileable>；release signingConfig 无密钥时为 null（app/build.gradle.kts:102）；ABI 仅 arm64；compileSdk 37。

建议步骤：

1. 新增 :baselineprofile 模块（androidx.baselineprofile 插件 + Profile Installer），定义可 profileable 的 benchmark build type（继承 release 混淆，单独签名）。
2. 生成并提交应用自有 baseline-prof.txt；用与 release 等价的 minified/profileable 变体，不用 Debug 结果。
3. 场景至少覆盖 V1 §13 的 8 项（冷启动、OOBE、主列表、BottomSheet、QuickView/二维码、组展开转场、液态导航栏、通知搜索）。
4. 指标：StartupTimingMetric、FrameTimingMetric、Perfetto 主线程 IO/解码/Room/Job 创建、GPU RenderEffect/Shader/离屏层；不以重组计数作为成功标准。

## 7. 实施批次与提交顺序

- **批次 0**：修 P0-3（小时级）、P0-2（手势/绘制）、图标缓存失效；补 §6 的 benchmark 前置。
- **批次 1**：P0-1 导入图片链路（解码/保存 IO + OCR 推理 Default），单独提交、可回滚。
- **批次 2**：P1 低风险——4.1 弹层进度、4.2 runBlocking、4.3 详情首帧、4.4 二维码、4.5 图片/图标读取、4.6 广播（先改 extra）、4.7 中低风险项。
- **批次 3**：独立专项——存储圆柱（已提前到 P0）、组订单 Flow、关于页轮询/blur、V1 §12 的 Profile 项。
- 每个提交只做一类改动；不混合 UI/数据/识别链路。

## 8. 统一验收约束（沿用 V1 §16）

- 不改变布局、颜色、文案、点击区域、手势线沉浸、动画 spec/时长/目标值/插值、退出时序。
- 不引入新的 Loading、占位、图片后出现或布局跳动。
- MD3E / Miuix 双路径、四种识别触发方式全部回归。
- 保持数据库排序、空列表、初始值、完成操作后的页面关闭顺序。
- 动画/转场用真机逐帧对比；IO 用主线程 Trace；列表用 Release 滚动 benchmark。

