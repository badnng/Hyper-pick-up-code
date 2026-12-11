# 澎湃记 Jetpack Compose 性能优化方案（Review 稿）

- 日期：2026-12-02
- 范围：主界面、订单/订单组详情、设置页、OOBE、Miuix 弹层与绘制、Widget、相关 ViewModel 数据流
- 审查方式：静态代码审查
- 约束：**不改变现有 UI、动画曲线、时序、交互和动态效果语义**
- 当前状态：本文件仅为方案；未修改 Kotlin、Gradle 或应用配置，未执行编译
- 验证要求：所有实际收益均需通过 Release 等价构建的 Macrobenchmark、Perfetto 和真机帧对比确认

## 1. 优先级与风险定义

### 优先级

- **P0**：明确的主线程阻塞、用户图片解码，或持续逐帧的高成本工作，建议优先处理。
- **P1**：滚动、动画、输入、数据库更新或绘制期间存在明确高频开销。
- **P2**：问题明确，但影响较局部，或收益依赖数据量和实际调用频率。

### 风险

- **低风险**：只缓存既有结果、改变状态读取阶段或增加复用信息，不改变计算结果。
- **中风险**：涉及首帧数据准备、Effect 生命周期、数据库数据流或手势状态，需要行为对比。
- **Profile 后再定**：存在热点代码形态，但优化方式或收益不能仅靠静态代码确定。

## 2. 优先级总表

| 编号 | 优先级 | 项目 | 风险 | 建议批次 |
|---|---|---|---|---|
| 1 | P0 | 导入图片时在主线程解码和保存 | 中 | 第一批 |
| 2 | P0 | Miuix 详情页 `runBlocking` 执行 Room 操作 | 中 | 第一批 |
| 3 | P0 | Miuix 弹层进度逐帧重启 Effect 并扩大重组 | 中 | 独立专项 |
| 4 | P1 | 二维码在主线程生成 | 中 | 第一批 |
| 5 | P1 | 订单详情同步 IO、密钥导出及不可见诊断工作 | 中 | 第一批 |
| 6 | P1 | 图片、图标、隐私文档等同步读取或完整解码 | 中 | 第一批 |
| 7 | P1 | InnerShadow、InteractiveHighlight、Morph、OCR 重复绘制分配 | 低～中 | 第二批 |
| 8 | P1 | 动画值提前在 Composition 读取 | 低～中 | 第二批 |
| 9 | P1 | Theme 重复生成两套完整颜色方案 | 低 | 第二批 |
| 10 | P1 | Miuix 待取列表重复过滤并导致下游缓存失效 | 低 | 第二批 |
| 11 | P1 | Lazy 列表缺少 `contentType`，部分 key 不稳定 | 低 | 第二批 |
| 12 | P1 | 每个可见订单组持有独立组内订单 Flow | 中 | 独立专项 |
| 13 | P1 | ViewModel 对同一表启动三路重复 Room 观察 | 中 | 独立专项 |
| 14 | P1 | 每张 MD3E 未完成卡片注册一个广播接收器 | 中 | 第二批 |
| 15 | P1 | 通知应用重复分区、图标重复加载和转换 | 低～中 | 第二批 |
| 16 | P1 | Prompt 行号重复计算和文本测量 | 低 | 第三批 |
| 17 | P1 | 存储圆柱动画逐帧重组、重启手势并分配绘制对象 | 中 | 独立专项 |
| 18 | P2 | Widget、轮询、坐标监听及局部 Effect 开销 | 视项目而定 | 第三批 |

## 3. P0：优先处理的主线程与逐帧问题

### 3.1 导入图片时在主线程解码和保存

**位置**

- `app/src/main/java/com/Badnng/moe/ui/component/AddOrderBottomSheet.kt:156-170`
- `app/src/main/java/com/Badnng/moe/ui/component/AddOrderBottomSheet.kt:191-195`
- `app/src/main/java/com/Badnng/moe/ui/component/AddOrderBottomSheet.kt:373-390`
- `app/src/main/java/com/Badnng/moe/ui/component/AddOrderBottomSheet.kt:413-417`

**问题**

Miuix 和 MD3E 两条路径都在 `coroutineScope.launch` 的主线程中直接执行：

- 图片来源元数据读取；
- `ImageDecoder.decodeBitmap` / `MediaStore.getBitmap`；
- `ScreenshotStorage.saveBitmap` 图片编码与文件写入。

用户可选择任意分辨率图片，完整解码、像素分配和 PNG 保存可能直接阻塞 UI。

**方案**

- 将元数据读取、Bitmap 解码和截图保存放入 `withContext(Dispatchers.IO)`。
- Compose 状态赋值、Toast 和页面跳转回到主线程。
- 保留识别结果、字段映射、去重顺序和保存路径规则。

**行为约束**

两条 UI 路径必须同时覆盖；不顺带改变 `RecognitionRouter` 的识别流程、识别后端或触发语义。

### 3.2 Miuix 详情页使用 `runBlocking` 执行 Room 操作

**位置**

- `app/src/main/java/com/Badnng/moe/ui/screen/miuix/MiuixHomeScreen.kt:811-813`
- `app/src/main/java/com/Badnng/moe/ui/screen/miuix/MiuixHomeScreen.kt:1002-1004`
- `app/src/main/java/com/Badnng/moe/ui/screen/miuix/MiuixHomeScreen.kt:1019-1029`

**问题**

- 组合期间同步查询订单、订单组。
- 点击完成按钮时同步执行一条或两条数据库更新。

即使 Room suspend DAO 内部使用查询线程，`runBlocking` 仍会阻塞主线程等待数据库结果。

**方案**

- 优先从 ViewModel 已持有的订单、订单组数据按 ID 获取。
- 导航前完成冷数据预取；真正 cache miss 时再异步查询。
- 保留当前 `null` 时不渲染内容的分支，不新增 Loading、占位或额外转场。
- 完成操作放入 ViewModel 或页面协程，在 IO 中按原顺序执行 DAO，完成后调用 `onMarkAllCompletedDone()`。

**行为约束**

保持“数据库完成后才关闭详情”的时序，不能先关闭页面再后台写入。

### 3.3 Miuix 弹层进度导致逐帧 Effect 重启和整页重组

**位置**

- `app/src/main/java/com/Badnng/moe/ui/miuix/MiuixPageUtils.kt:168-211`
- `app/src/main/java/com/Badnng/moe/ui/miuix/MiuixPageUtils.kt:389-447`
- `app/src/main/java/com/Badnng/moe/ui/screen/OnboardingScreen.kt:1134-1145`

**问题**

- `BlurState.progress.floatValue` 在父级 Composition 中读取。
- `LaunchedEffect(rawProgress)` 以逐像素变化的进度为 key，拖拽时不断取消并重建协程。
- `animatedProgress.value` 也在父级读取，使页面 `content()` 跟随模糊层一起重组。
- Scrim 的曲线、BlurColors 和背景色 alpha 在 Composition 中重复计算。

**方案**

- 将进度读取和动画收敛到独立 Scrim 子组件，父页面不再订阅逐帧进度。
- 使用单个长期 Effect 配合 `snapshotFlow + collectLatest`：拖拽时 `snapTo`，归零时执行现有退出动画。
- 仅在跨越 `0.003f` 可见阈值时重组挂载状态。
- 连续进度通过 provider 在 Draw/Backdrop 阶段读取；需先确认 Miuix `effects` 回调的执行阶段，不能直接假定它一定属于 Draw。

**行为约束**

- 保留 `p^0.92`、`p^0.55`、背景缩放和透明度公式。
- 保留现有 **120–200ms** 退出时序。
- 保留拖拽期间 1:1 跟手行为，不做有损节流。
- 当前 Compose 版本不能直接使用 `computedStateOf`；需要派生布尔值时使用现有版本支持的方案。

## 4. P1：主线程计算、IO 与不可见工作

### 4.1 二维码生成阻塞主线程

**位置**

- `app/src/main/java/com/Badnng/moe/ui/screen/CaptureScreen.kt:905-906`：512×512。
- `app/src/main/java/com/Badnng/moe/ui/screen/miuix/MiuixCaptureScreen.kt:997-1005`：512×512。
- `app/src/main/java/com/Badnng/moe/activity/OrderQuickViewActivity.kt:548-566`：200×200，并逐像素调用 `setPixel`。

**问题**

`remember` 只能避免重复生成，首次组合仍会在主线程执行 ZXing 编码、像素数组遍历和 Bitmap 创建。

**方案**

- 统一二维码生成器，在 `Dispatchers.Default` 按 `qrCodeData + size` 预生成并缓存。
- 在订单数据准备好后、弹窗展示前完成生成，或将 Bitmap 一并放入弹窗 UI State。
- 统一使用 `IntArray + setPixels`；黑白二维码可采用 `RGB_565` 降低内存占用。

**行为约束**

不建议直接改成“先显示暂无数据，随后二维码突然出现”。应在后台准备好完整状态后展示，避免新增加载闪烁。

### 4.2 订单详情首帧同步 IO 和不可见诊断工作

**位置**

- `app/src/main/java/com/Badnng/moe/ui/screen/OrderDetailHost.kt:58-69`：截图存在性和尺寸读取。
- `OrderDetailHost.kt:77-86`：OCR JSON 诊断解码。
- `OrderDetailHost.kt:102-119`：版本读取、导出并解密全部 API Key、预先构建完整诊断报告。

**问题**

这些工作都在 `remember` 计算块内同步执行。完整报告只在点击“复制完整诊断信息”时使用，却在打开详情页时立即支付成本。

**方案**

- 将截图存在性、宽高比整理为详情元数据，在 IO 中预取并缓存，再传给详情 UI。
- 密钥导出和报告构建延迟到 `onCopyDiagnostics`，在后台生成后回主线程写剪贴板。
- 应用版本等进程级不变信息只解析一次。
- OCR 调试数据仅在对应调试区域真正启用时解析。

**行为约束**

- 保持复制报告的最终文本完全一致。
- 保留首帧截图宽高比，不能简单用默认比例异步替换，避免布局跳动。
- 优先采用进入详情前预取，而不是首帧先显示 fallback。

### 4.3 订单摘要同步解码完整自定义图标

**位置**

- `app/src/main/java/com/Badnng/moe/ui/component/Md3eOrderDetailContent.kt:254-256`
- `app/src/main/java/com/Badnng/moe/ui/component/MiuixOrderDetailContent.kt:214-216`

**问题**

直接在 `remember` 中调用 `BrandIconResolver.resolveCustomIconBitmap()`，首次进入详情时会同步解析映射并解码文件，最终却只显示为 `36.dp`。

**方案**

后台加载、按目标尺寸降采样并缓存，保留品牌匹配及内置 fallback。

### 4.4 其他图片和资源仍在 Composition 中同步读取或解码

| 位置 | 问题 | 方案 |
|---|---|---|
| `ui/screen/GroupDetailScreen.kt:123-126` | 组合阶段逐路径调用 `ScreenshotStorage.exists()` | 以路径签名缓存文件检查；cache miss 后台预取，保持排序和去重 |
| `ui/screen/miuix/MiuixGroupDetailScreen.kt:164-167` | 同上，订单状态变化也可能触发重新检查 | 使用 `createdAt + screenshotPath` 等路径签名，不仅依赖整个 `orders` 对象 |
| `ui/screen/FullScreenImageViewer.kt:82-86` | 打开大图时同步读取图片 bounds | 提前在 IO 获取并缓存尺寸，缩放、双击和 pan 公式不变 |
| `ui/component/SimpleRuleCenterContent.kt:960,978-1004` | Lazy 预取期间同步解析映射并完整解码图标 | 使用后台图片加载及目标尺寸降采样，不在 Lazy item body 做磁盘读取 |
| `ui/component/SimpleRuleCenterContent.kt:962-969` | 选择图标后的解码、缩放和写文件位于同步回调链路 | 将保存流程移至 IO，只把结果切回主线程 |
| `ui/screen/settings/SettingsSponsor.kt:48-61` | 进入页面时同步解码两张赞助图片 | 后台预加载、按显示宽度降采样并缓存，保留空资源表现 |
| `ui/component/PrivacyConsentDialog.kt:61-63,244-246` | 隐藏弹窗也会同步读取隐私文档 | IO 预热 + 进程级缓存，保持 `documentAvailable` 和按钮规则 |
| `ui/screen/settings/SettingsRecognition.kt:240-244,433-437` | NPU 查询和检测包含文件、系统属性读取 | 移至 IO，状态结果回主线程更新 |

**组详情补充**

- `GroupDetailScreen.kt:332-336`、`MiuixGroupDetailScreen.kt:441-447` 还在 Lazy item 组合期间同步读取图片 bounds。
- Miuix 堆叠比例通过 `mapNotNull` 解码全部路径，却只使用第一个有效比例；可改为遇到第一个有效 bounds 即停止，结果与当前 `ratios.firstOrNull()` 相同。

## 5. P1：绘制阶段重复分配

### 5.1 透明 InnerShadow 仍执行完整离屏绘制

**位置**

- `app/src/main/java/com/Badnng/moe/ui/miuix/liquid/InnerShadow.kt:100-143`

**方案**

- `shadow == null || shadow.alpha <= 0f` 时，在 `drawContent()` 后立即返回。
- GraphicsLayer 延迟到第一次真正可见时创建。
- 按 shape、size、density、layoutDirection 缓存 Outline。
- 热路径的 `clipPath.reset()` 改为 `rewind()`。
- 动态 BlurEffect 继续按原曲线更新，不量化半径。

视觉不变，属于较明确的低风险优化。

### 5.2 按压高光每帧重建径向渐变

**位置**

- `app/src/main/java/com/Badnng/moe/ui/miuix/animation/InteractiveHighlight.kt:34-59`

**方案**

- 圆心和半径不变时复用 Brush。
- 透明度动画通过 `drawRect` 的 alpha 表达，仅在几何参数变化时重建渐变。
- 保留 `BlendMode.Plus` 和颜色停止点。

### 5.3 卡片形变热绘制路径持续分配

**位置**

- `app/src/main/java/com/Badnng/moe/ui/screen/miuix/MiuixCardMorph.kt:1132-1155`
- `MiuixCardMorph.kt:1137,1206,1242`
- `MiuixCardMorph.kt:981-989`

**问题**

- 每次 `drawWithContent` 新建 Path、RoundRect 等对象。
- 同一帧多个 `morphFrame()` 返回新对象。
- 覆盖进度通过 `dropWhile().drop()` 创建中间列表。

**方案**

- 用 `drawWithCache` 持有 Path，每帧 `rewind()` 后写入相同几何。
- 覆盖进度改为从当前 session 后开始的索引循环求最大值，不创建列表。
- MorphFrame 可复用计算结果或使用局部原始数值，但三个调用点参数并不完全相同，尤其容器包含 `cornerSquareProgress`、内容层不包含它，不能盲目合并。

### 5.4 OCR 调试覆盖层每次 Draw 重建几何和文本布局

**位置**

- `app/src/main/java/com/Badnng/moe/ui/component/OcrDebugComponents.kt:99-138`

**问题**

每个检测框都会创建 Offset 列表、`drop(1)` 列表、Path，并调用 `textMeasurer.measure()`。

**方案**

使用 `drawWithCache`，按尺寸、图片尺寸、blocks 和文字样式缓存检测框几何及 `TextLayoutResult`。动态 Path 需要重建时复用 Path 并 `rewind()`，颜色、编号和位置保持完全一致。

### 5.5 OOBE 圆形揭幕每帧创建 Path

**位置**

- `app/src/main/java/com/Badnng/moe/ui/oobe/OobeGlowBackground.kt:524-544`

**方案**

持久化 Path，逐帧 `rewind()` 后重建椭圆；尺寸和圆心未变时复用最大半径计算。保留半径、圆心和 Clip 行为。

## 6. P1：动画值提前在 Composition 读取

### 6.1 适合低风险处理的位置

| 位置 | 问题 | 方案 |
|---|---|---|
| `activity/OrderQuickViewActivity.kt:259-269,281-307` | scale/alpha 使用参数式 `graphicsLayer` | 改为 lambda，在 Draw 中读取 |
| `activity/IdentityChooserActivity.kt:156-165,183-190` | 同上 | 改为 lambda，动画 spec 不变 |
| `ui/screen/HomeScreen.kt:736-769` | 跨页转场进度提前读成裸值 | 在两个现有 `graphicsLayer` 内直接读取 `directTopLevelTransitionProgress.value` |
| `ui/screen/miuix/MiuixHomeScreen.kt:1651` | 快捷按钮按压缩放提前读成裸值 | 移除裸值，在三个现有 `graphicsLayer` 内直接读取 |
| `ui/screen/HomeScreen.kt:249-257,1034-1037` | 侧栏位移动画在 Composition 读取 | 改为 lambda `offset` |
| `ui/screen/miuix/MiuixHomeScreen.kt:1795,1968` | 底栏位移动画在 Composition 读取 | 改为 lambda `offset` |
| `ui/screen/OnboardingScreen.kt:1545-1550` | 箭头旋转在 Composition 读取 | 改为 `graphicsLayer { rotationZ = ... }` |

这些改动只改变状态读取阶段，保留全部动画 spec、初始值、目标值和时序。

### 6.2 需要行为对比的动画项目

#### 预测返回

**位置**

- `HomeScreen.kt:305,347-352,981-990,1403-1447`
- `ui/screen/settings/SettingsScreen.kt:143-172,209-223`
- `ui/screen/RulesScreen.kt:113-132,190-204`

**方案**

向覆盖层传递进度或属性 provider，在 `graphicsLayer` 内计算缩放、位移和圆角，在绘制阶段计算边框透明度。保留现有缩放、位移、圆角和 PredictiveBackHandler 流程。

#### 顶栏颜色和 Tab 表面透明度

**位置**

- `CaptureScreen.kt:357-361`
- `MiuixCaptureScreen.kt:337-341,373,400`
- `SettingsScreen.kt:366-375`

**方案**

- 顶栏背景 `lerp` 可移入 `drawBehind`，在 Draw 中读取 `overlappedFraction`。
- Miuix TabRow 至少隔离到独立子组件；若组件支持 provider，再在最终使用处延迟读取。
- **不要直接给整个 TabRow 添加 `graphicsLayer.alpha`**，否则会连文字一起淡出，改变视觉语义。

#### 液态导航栏 Padding 与底栏 Bias

**位置**

- `ui/miuix/liquid/IosLiquidGlassNavigationBar.kt:495-508`
- `ui/screen/miuix/MiuixHomeScreen.kt:1194-1207,1795-1799,1821-1838,1968-1971,2033-2046`

**方案**

Padding 使用自定义 `Modifier.layout` 在测量阶段读取；Alignment 可持有 State，并在布局调用中读取，避免每帧重建 `BiasAlignment` 或 `Alignment.Horizontal`。

## 7. P1：Theme 重复生成完整颜色方案

**位置**

- `app/src/main/java/com/Badnng/moe/ui/theme/Theme.kt:159-195`

**问题**

即使当前只显示一种 UI，也会生成 MD3E 和 Miuix 两套 scheme。两个 Monet 入口可能重复调用相同 dynamic scheme，seed 路径也会重复生成 CorePalette。

**方案**

- 以完整输入为 key 缓存：`seedColorInt / darkTheme / amoledPureBlack / Monet 状态 / Miuix seed`。
- 两套 UI 使用相同 dynamic scheme 时共享解析结果。
- Widget 的日/夜 Palette 也可按 revision、configuration 和相关偏好缓存。

**行为约束**

保留 UI 转场期间两套 Theme 同时可用的能力，避免转场首帧变色。

## 8. P1：列表、派生数据与 Lazy 复用

### 8.1 Miuix 待取列表重复过滤

**位置**

- `app/src/main/java/com/Badnng/moe/ui/screen/miuix/MiuixCaptureScreen.kt:260-275`
- `MiuixCaptureScreen.kt:603-606`

**问题**

- 选择状态和 LazyColumn 分别执行 `filteredIncompleteOrders.filter { it.groupId == null }`。
- 每次过滤都创建新列表，使 `remember(currentSelectableOrders)` 和 ID Set 派生即使数据未变也重新执行。
- 顶栏动画引起的重组会进一步放大这项开销。

**方案**

在屏幕级通过 `remember(filteredIncompleteOrders)` 计算一次 `standaloneIncompleteOrders`，同时供多选 ID 集合、Lazy items 和空状态判断使用。

MD3E 对应过滤已经使用 `remember`，不需要重复修改。

### 8.2 Lazy 列表缺少 `contentType`

**代表位置**

- `CaptureScreen.kt:617,629,662,674`
- `MiuixCaptureScreen.kt:541,606,678,739`
- `GroupDetailScreen.kt:179-225`
- `MiuixGroupDetailScreen.kt:242-306`
- `SettingsNotificationApps.kt:273-285,343-355,439-458`
- `BrandFeatureRulesPage.kt:155-158`
- `NpuDownloadSheet.kt:183-195`

**方案**

- 为订单组、订单、截图、标题、空状态、应用 row、下载文件 row 等提供一致且稳定的 `contentType`。
- `NpuDownloadSheet` 以唯一 `fileName` 为 key。
- `CaptureScreen.kt:1052-1059` 的图标 Grid 可使用稳定 `resName` 作为 key。
- 小型静态列表的收益需要单独 benchmark，不为优化而更换布局。

### 8.3 部分 key 或 item 内查找需要调整

#### 自定义图标规则

**位置：** `SimpleRuleCenterContent.kt:978`

当前 key 为 `"$index-${iconPath}"`，删除项目会导致后续 index 改变，换图标也会改变 item 身份。

**方案**

为规则增加持久、唯一 ID 作为 key；`iconPath` 只作为图片加载 key，并增加固定 `contentType`。

#### 品牌特征词

**位置：** `BrandFeatureRulesPage.kt:155-158`

每个 item 都对 `pack.brandFeatures` 做 `firstOrNull`。

**方案**

`remember(pack)` 建立规范化名称到 rule 的 Map，使 item 查询为 O(1)，同时补充 `contentType`。

### 8.4 通知应用列表重复分区和图标加载

**位置**

- `SettingsNotificationApps.kt:150-161`
- `SettingsNotificationApps.kt:250-257`
- `SettingsNotificationApps.kt:480-490,520-534,551-559`

**问题**

- 主列表和搜索覆盖层都重复执行 active/inactive 两轮完整过滤。
- item 离开组合后图标状态和加载任务销毁，再次滚回会重新加载。
- `Drawable.toBitmap(192,192).asImageBitmap()` 在 item body 中执行，可能重复分配。

**方案**

- 用 `remember(filteredApps, enabledApps)` 缓存一次分区结果，搜索覆盖层同理。
- 建立以 `packageName` 为 key 的页面级或进程级有界图标缓存。
- 在 IO 中完成 `getApplicationIcon + toBitmap`，直接缓存目标尺寸 ImageBitmap。
- 这里适合共享图标缓存，不应把不同包名的加载错误地合并成一个共享 Flow。

## 9. P1：数据库数据流与广播监听

### 9.1 每个可见订单组持有独立组内订单 Flow

**位置**

- `CaptureScreen.kt:1391-1394`
- `MiuixCaptureScreen.kt:1178`
- `OrderViewModel.kt:52-53,156-164`

**边界**

ViewModel 已缓存每组 StateFlow，因此不是每次重组都重建 Flow；但每个可见组仍持有一条独立的组内订单上游流，orders 表失效时各活动组分别重查。Miuix 镜像卡片还会增加对同一缓存 StateFlow 的生命周期收集器。

**方案**

- 在主列表父级基于已经收集的全部订单一次派生 `ordersByGroupId`。
- 将各组订单列表作为参数传给卡片。
- 必须使用**未按分类过滤的全部订单**。
- 保持 DAO 的 `createdAt DESC` 组内排序。
- 详情页真正需要单独查询的入口可以保留，不必一刀切删除 API。

### 9.2 ViewModel 对同一表启动三路重复 Room 观察

**位置**

- `OrderViewModel.kt:62-96`
- `OrderDao.kt:28-35`
- `OrderGroupDao.kt:24-31`

**问题**

一次订单表变更会驱动全部、待取、已取三条查询；订单组也一样，并进一步引起多路 StateFlow 更新和页面重组。

**方案**

- 订单、订单组各保留一个基础 Room Flow。
- 在 `Dispatchers.Default` 上派生待取/已取列表，并使用 `distinctUntilChanged`。
- 可进一步向屏幕暴露单一列表 UI State，减少多路收集。

**行为约束**

- 未完成：`createdAt DESC`。
- 已完成：`completedAt DESC`。
- 公共 StateFlow 类型、初始值、空列表语义和 UI 数据语义保持不变。
- 此项属于中风险数据层改动，建议独立 review。

### 9.3 每张 MD3E 未完成卡片注册一个广播接收器

**位置**

- `CaptureScreen.kt:1618-1631`
- `CaptureScreen.kt:1997-2010`

**问题**

一条定时通知广播会唤醒所有可见卡片，并分别调用 `NotificationScheduler.isScheduled()`。

**方案**

在屏幕、Scheduler 或 ViewModel 中只注册一个接收器，集中维护 `requestCode → scheduled` 状态，再把布尔值传给卡片。按钮状态、广播响应和定时操作保持不变。

## 10. P1：编辑器、存储图表与进度 UI

### 10.1 Prompt 行号重复计算和文本测量

**位置**

- `app/src/main/java/com/Badnng/moe/ui/screen/settings/SettingsPromptEditor.kt:70-71`
- `SettingsPromptEditor.kt:80-85`
- `SettingsPromptEditor.kt:140`
- `SettingsPromptEditor.kt:179-197`

**问题**

- 每次输入执行两次 `logicalLineStarts()`。
- 滚动 Draw 中每个可见行号都会重新 `textMeasurer.measure()`。
- 每个不同文本立即写 SharedPreferences。

**方案**

- 在父级只计算一次 `lineStarts`，将同一列表及 size 传给标题和编辑器。
- 按行号集合和文字样式缓存数字 `TextLayoutResult`。
- 自动保存可做短暂 debounce，并保留 `onDispose` 最终落盘。

**行为约束**

编辑器即时文本状态仍逐字更新，不改变输入、光标和滚动表现。

### 10.2 存储圆柱动画逐帧重组并重启手势

**位置**

- `SettingsStorage.kt:625-662`
- `SettingsStorage.kt:664-677`
- `SettingsStorage.kt:699`
- `SettingsStorage.kt:779-885`
- `SettingsStorage.kt:940-952`
- `SettingsStorage.kt:1035-1104`

**问题**

- `fillProgress` 作为 `remember` key，每个动画 tick 都重新计算几何并重组图表。
- 多个 alpha 动画提前读取 `.value`。
- `pointerInput(items, geometry, ...)` 随几何动画不断取消、重启手势协程。
- Draw 中重复创建 Path、Brush、颜色列表和多份几何 List/Pair。

**方案**

- 保留同一 Animatable 和动画 spec，在 Draw 中读取填充进度并计算几何。
- 手势通过最新 geometry provider 查询，不再以逐帧 geometry 重启 `pointerInput`。
- 保留 alpha 的 State 对象，在 `graphicsLayer` 或 Canvas Draw 中读取。
- 用 `drawWithCache` 缓存尺寸相关 Brush、可复用 Path 和静态几何；Path 更新使用 `rewind()`。
- 将几何派生尽量改为单遍计算，减少临时 List/Pair。

**行为约束**

保持圆柱升起、选中淡入淡出、引导线和拖动手势的时间及视觉语义不变。

### 10.3 更新进度动画使整个 BottomSheet 重组

**位置**

- `ui/component/UpdateDialog.kt:81-105`
- `ui/screen/settings/SettingsAbout.kt:381-395`

**方案**

将动画状态下移到进度指示器和百分比叶节点；百分比文本只在取整后的值变化时重组。保留 `ProgressIndicatorDefaults.ProgressAnimationSpec`。

## 11. P2：局部优化与后台工作

### 11.1 后台仍持续执行系统状态轮询

**位置**

- `SettingsPermission.kt:63-71`
- `SettingsKeepAlive.kt:95-100`
- `SettingsScreenshot.kt:64-93`
- `SettingsPreference.kt:227-233`

**方案**

使用 `repeatOnLifecycle(STARTED)` 在 Activity 停止时暂停轮询，恢复前台时立即刷新一次；前台更新频率和 UI 不变。

### 11.2 坐标监听

**位置**

- `MainActivity.kt:350-354`
- `HomeScreen.kt:814-835`
- `ui/miuix/MiuixGlassDropdownPreference.kt:83-86,108-116`

**方案**

- 只读尺寸的监听改为 `onSizeChanged`。
- `homeLaidOut` 只在首次有效尺寸时写入，保留现有 readiness 双帧流程。
- 下拉关闭时移除全局定位监听；展开期间仍保持实时位置更新。
- 转场锚点不能统一替换或加节流。

### 11.3 同步回调使用 `LaunchedEffect`

**位置**

- `RulesScreen.kt:132`
- `SettingsScreen.kt:128-131`
- `SimpleRuleCenterContent.kt:247-253`

**方案**

同步状态通知可使用 `SideEffect`，避免协程分配。当前项目不能直接假定支持 Compose 1.12+ 的 keyed `SideEffect(keys)`，需要使用普通 `SideEffect` 配合 remembered last-key，或收敛为单一派生状态。

### 11.4 Widget 图标和重复刷新

**位置**

- `widget/OrderWidgetBrandIcons.kt:9-24`
- `widget/OrderWidgetActions.kt:56-69`
- `widget/OrderWidgetUpdates.kt:101-110,127-138`

**方案**

- 自定义图标以映射签名、路径和文件元数据为 key 缓存 64px 缩略图，并通过 `inSampleSize` 降采样。
- 不回收共享缓存 Bitmap。
- 完成订单保留立即刷新，同时使用 generation/版本让 Room 延迟 Worker 跳过已处理版本；不能简单删除失效监听。

### 11.5 关于页滚动和尺寸回写

**位置**

- `SettingsAbout.kt:459-484,514-516,639-647,672-674,782-784,887-900`

**方案**

- 标题透明度移到标题内容的 Draw 阶段。
- “可点击”改为只在阈值跨越时失效的派生布尔值。
- 用自定义 Layout 同时测量 header、正文和底部 spacer，在 Layout 阶段计算高度，减少尺寸 MutableState 回写。

## 12. 需要 Profile 后再决定的项目

| 项目 | 位置 | 审查结论与候选方向 |
|---|---|---|
| OOBE RenderEffect | `ui/oobe/OobeGlowBackground.kt:270-295,366-417` | 每帧创建 RenderEffect 确有成本，但**不能直接缓存同一个 RenderEffect**；动态 uniform 可能被旧 effect 快照固定，导致背景动画冻结。先 Profile，再评估直接 Shader 绘制路径 |
| 液态导航栏拖拽协程 | `ui/miuix/animation/DampedDragAnimation.kt:127-154` | 若 Job 启动/取消进入帧热点，可改单协程 conflated actor；不能直接合并导致最新拖拽值丢失 |
| TimePicker `composed` 与 Shader | `ui/component/MiuixProgressiveNumberPicker.kt:112-157` | 可迁移 Modifier.Node 并持久保存 Shader，保持双通道模糊算法和参数；仅在 TimePicker 热点确认后处理 |
| Lens effect 数组 | `ui/miuix/liquid/Lens.kt:36-86` | 先确认 effects lambda 的真实调用频率，再决定是否复用 buffer |
| 视觉策略监听器数量 | `ui/miuix/MiuixVisualEffectsPolicy.kt:145-209` | 需运行时确认同时活跃监听器数量，再决定是否上收到 Theme 统一分发 |
| 通用设置 sections | `ui/miuix/MiuixPageUtils.kt:663-680` | 可引入稳定 sectionId/contentType；少量静态 section 收益有限，不优先于动态长列表 |
| 主题色预设 Path | `ui/screen/settings/SettingsPreference.kt:548-560` | 可按尺寸缓存三个 Path，仅在该面板重绘频繁时优先 |
| 静态 OOBE 大图 | `ui/oobe/OobeGlowBackground.kt:56-88` | 低性能降级路径仍同步解码大图；先测量解码和峰值，再决定预热或异步加载 |

## 13. Baseline Profile 与 Macrobenchmark

### 当前状态

Release 已正确启用：

- `isMinifyEnabled = true`
- `isShrinkResources = true`
- `proguard-android-optimize.txt`

位置：`app/build.gradle.kts:97-106`。

源码中未发现可维护的应用 `baseline-prof.txt`、Baseline Profile 生成模块或 Macrobenchmark 场景。旧 APK 中存在的 Profile 不能替代当前源码的可重复生成链路。

### 建议补齐

- 独立 benchmark/baselineprofile 模块。
- `androidx.baselineprofile` 插件及 Profile Installer。
- 生成并提交应用 `baseline-prof.txt`，让正式 Release 可重复打包。
- 使用与 Release 等价的 minified/profileable 变体，不能用 Debug 结果判断收益。

### 建议覆盖场景

1. 已完成 OOBE 的 MainActivity 冷启动。
2. 首次 OOBE 欢迎页和完整设置流程。
3. 主列表首次组合、快速滚动和底部导航。
4. BottomSheet 展开、拖拽和退出。
5. QuickView 与二维码展示。
6. 订单组展开和一镜到底转场。
7. 液态导航栏 trailing action 和拖拽。
8. 通知应用搜索与滚动。

### 验收指标

- `StartupTimingMetric` 冷启动时间。
- `FrameTimingMetric` 帧时间及慢帧比例。
- Perfetto 中主线程 IO、Bitmap 解码、Room、Job 创建/取消、Composition、Layout、Draw 和 GC。
- GPU 侧 RenderEffect、GraphicsLayer.record、Shader 和离屏层成本。
- 不仅看 recomposition count，不以单一计数判断优化成功。

## 14. 已核实无需重复处理或不建议做的事项

- Release R8 配置正确，不建议通过关闭 R8 解决性能问题。
- Strong Skipping 已可用，不批量添加 `@Immutable`、`@Stable` 或 `ImmutableList`。
- 不为了性能降低模糊质量、分辨率、帧率或删减动画。
- 不统一替换所有 `BoxWithConstraints` / `onGloballyPositioned`，先确认是否位于热点及是否承担转场定位。
- 不把普通 Column/Row 循环误当成 Lazy 列表。
- MD3E 主列表筛选和主要卡片自定义图标 IO 调度已经存在，不重复报为问题。
- 通知应用 item 没有共享 `collectAsStateWithLifecycle()` 误用；`LocalContext` 已在列表父级获取并下传。
- `MiuixGroupExpansion` 的主要动画值已在 layout/draw 阶段读取，不列为问题。
- `MiuixTopBarButtonOverlay` 的坐标状态属于 Layout 写、Draw 读，不是 backwards write。
- 部分 Miuix 顶栏和模糊实现已经正确使用 `drawWithCache`，不重复增加缓存。
- 隐私 Markdown 的 `parsePrivacyMarkdown(markdown)` 已通过 `remember(markdown)` 缓存。
- Widget LazyColumn 已使用稳定 Long `itemId`。

## 15. 推荐 review 与实施顺序

### 批次 0：建立测量基线

- 增加 Release Macrobenchmark、Perfetto 场景和 Baseline Profile 生成链路。
- 记录优化前冷启动、列表滚动、弹层拖拽、二维码和转场数据。

### 批次 1：优先移除主线程阻塞

1. 导入图片解码和保存。
2. Miuix `runBlocking` Room 操作。
3. 二维码生成。
4. 订单详情不可见诊断工作。
5. 图片、图标、隐私文档和 NPU 文件/系统读取。

### 批次 2：低风险 Compose 优化

1. 动画值改为 Layout/Draw 阶段读取。
2. Miuix 重复过滤和通知应用分区缓存。
3. Lazy `contentType` 与稳定 key。
4. InnerShadow 透明提前返回、InteractiveHighlight Brush 复用。
5. Theme 解析结果缓存。
6. 广播接收器上收。

### 批次 3：独立专项，逐项 review

1. Miuix 弹层进度和 Effect 生命周期。
2. 组订单 Flow 与 ViewModel 三路 Room 观察合并。
3. 存储圆柱几何、手势和绘制。
4. 预测返回与关于页滚动/尺寸回写。
5. OCR、Prompt 文本测量缓存。

### 批次 4：按 Profile 决定

- OOBE RenderEffect 替代绘制路径。
- DampedDrag actor。
- TimePicker Modifier.Node。
- Widget 刷新去重和图标缓存。
- 轮询、局部 Effect 与小型绘制分配。

## 16. 每项改动的统一验收约束

- 不改变布局、颜色、文案、点击区域和手势线沉浸。
- 不改变动画 spec、时长、目标值、阈值、插值公式和退出时序。
- 不引入新的 Loading、占位、图片后出现或布局跳动。
- Miuix / MD3E 双 UI 路径必须同时检查。
- 识屏、分享、文本选择等识别触发方式不因性能改动发生差异。
- 保持数据库排序、空列表、初始值和完成操作后的页面关闭时序。
- 对动画和转场使用真机逐帧对比；对 IO 使用主线程 Trace；对列表使用 Release 滚动 benchmark。
