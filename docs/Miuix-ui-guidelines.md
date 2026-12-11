# Mishka UI 规范

Compose / miuix 相关的全部约定与踩坑约束。改 `app/src/main/kotlin/.../ui/` 下任何文件之前先读本文件；
其余架构约束在仓库根的 [AGENTS.md](../AGENTS.md)。

- 所有组件用 miuix（其内部已 squircle 渲染圆角）。全量图标使用 `MiuixIcons.Symbol.*`（0.9.5-rc03 起 `miuix-icons` / `miuix-glass-icons` 已移除，改为内置可变符号图标；经 `com.Badnng.moe.ui.miuix.vector()` 按 (symbol, weight, size) 缓文物化为 `ImageVector`，旧 Glass 图标传 `size = 28.dp` 避免无故压小导致描边过细；主页状态卡水印内置 MD3 `CheckCircleOutlineIcon`/`RemoveCircleOutlineIcon` 矢量路径）。返回按钮统一走 `BackNavigationIcon`（`GlassIconButton` + `MiuixIcons.Symbol.ChevronBackward`），顶栏操作按钮走 `TopBarIconButton`（`GlassIconButton` + `28.dp` `MiuixIcons.Symbol.*`）；底栏与侧边栏图标 `MiuixIcons.Symbol.HomeScreen` / `ControlCenter` / `Cloud` / `Settings`（符号库无填充变体，旧 `HomeFill`/`SettingsFill` 由线性图标替代；注意 `HomeButton` 是方形 Home 键、`HomeScreen` 才是房子）；Badge `squircleBackground(color, 3.dp)` + 9.sp Bold Monospace。顶栏弹出菜单使用 `GlassIconButton`（`.glassPopupAnchor(anchor)` + 图标上的 `.glassPopupAnchorContent(anchor)`）配合 `TopLayer { GlassIconDropdownMenu(...) }`；分段标签使用 `GlassSegmentedTabRow`；对话框/底栏弹窗优先使用 `GlassDialog` / `GlassBottomSheet` / `GlassDropdownPreference`（配合 `PageBackdropBox` 提供的 `LocalPageBackdrop`），`GlassDialog` 内输入框统一用 `GlassTextField`。
- **自定义形状用 squircle modifier**（`top.yukonga.miuix.kmp.squircle.*`，非 miuix 组件的手搓形状不用 `RoundedCornerShape` clip/background）。按性能选：非点击纯色背景 → `squircleBackground`（无 offscreen layer，**不要 clip**）；图片/必须裁剪 → `squircleClip`（一个 offscreen layer）；可点击 → `squircleSurface` + `.clickable{}`（涟漪裁进圆角），条件可点击时退化为 `squircleBackground`。
- **页面骨架**：Scaffold + TopAppBar(scrollBehavior) + LazyColumn。LazyColumn 必须加 `.scrollEndHaptic().overScrollVertical().nestedScroll(scrollBehavior.nestedScrollConnection)`；`contentPadding` 仅设 top，不设 bottom；首个 item 是 Card/表单时加 `item { Spacer(12.dp) }`，SmallTitle / RestartRequiredHint 开头**不加**（SmallTitle 自带 8dp 上下边距）；末尾统一 `item { Spacer(Modifier.height(24.dp).navigationBarsPadding()) }`。**二级页面签名禁止 `bottomPadding: Dp` 参数**（靠末尾 Spacer 自适应）；**4 个 Pager Tab 例外**——外层 `MainPage` Scaffold 持有 bottomBar，必须接 `bottomPadding` 透传给 `contentPadding`。
- **顶栏/底栏毛玻璃**：所有页面 Scaffold 用 `BlurredBar` 包裹 `AdaptiveTopAppBar`（`GlassTopAppBar` 自带 `progressiveBlur` 与 `bandBrush`），MainPage 与每个二级页各自一份 backdrop（嵌套 layerBackdrop OK）。**顶栏模糊一律走 [MiuixBlurredBar](../app/src/main/java/com/Badnng/moe/ui/miuix/MiuixPageUtils.kt) 自绘，参数见文末「模糊参数基线」**；`GlassTopAppBar` 的内建渐进模糊带在本项目 4 处调用均显式 `progressiveBlur = false`。模式：顶层 `val backdrop = rememberBlurBackdrop()`、`blurActive = backdrop != null`、bar 色 `if (blurActive) Color.Transparent else surface`；内容区 `LazyColumn` 在 `.fillMaxSize()` 之后、`.horizontalCutoutPadding()` **之前**追加 `.then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)`——**`layerBackdrop` 绝不能放在 `horizontalCutoutPadding()`/`sidebarStartInset()` 之后**，否则横竖屏或侧边栏展开时采样层会被缩窄并向右偏移，导致顶栏模糊出现矩形截断与错位。窄屏底栏仅保留 `GlassNavigationBar` 与 `IosLiquidGlassNavigationBar`（均显示图标与文字，无固定底栏）。
- **搜索页骨架**：使用 `miuix.kmp.glass.GlassSearchOverlay` + `rememberGlassSearchBarAlpha` + `glassSearchBarTransition`。`Scaffold` 仅做 `graphicsLayer { alpha = barAlpha.value }` 与 `clearAndSetSemantics`（搜索展开时），`glassSearchBarTransition(expanded, blurEnabled) { 1f }` 只挂到 `AdaptiveTopAppBar.contentModifier`。将 `searchListState = rememberLazyListState()` 提至外层传给 `scrollOffset`，结果列表 `LazyColumn` 用匿名 `PaddingValues` 延迟计算顶部 `searchBarSpace + searchTopPadding()` 避开悬浮搜索框与渐进模糊顶带，并在 `LaunchedEffect(query)` 变动时归零滚动位置。
- **下拉刷新间距**：`PullToRefresh.contentPadding` 只偏移刷新头，不给列表补边距；顶部偏移需包含列表首项自身的顶距（分应用代理首张卡片为 6dp），避免刷新提示上方留白不足。
- **分应用列表计数**：标题统计当前展示列表的「已选数 / 总数」，分子分母使用同一份过滤结果；隐藏系统应用只影响展示与计数，不清除隐藏项的勾选。
- **宽屏适配**（窗口宽 ≥ 600dp `WideScreenMinWidth`，优先读根部 `BoxWithConstraints` 提供的 `LocalContainerSize` + 缩放前 `LocalPlatformDensity` 量宽，界面缩放不翻转外壳）：底栏换可展开收起的侧边 `GlassNavigationRail`（持久化于 `AppNavigation` 外层 `Box`、`NavDisplay` 同级上方，打开二级页时不被覆盖；二级页期间 `selectedIndex = -1`，点击侧边栏项经 `InstantNavTransition` + `popUntil { it is Route.Main }` 立即返回主页面并切换 Tab）。`NavDisplay` 保持全屏铺满使背景与顶栏模糊延伸至侧边栏下方；展开态缩进 `(GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth) * railState.progress` 经 `LocalTopBarStartInset` 下发，折叠态标题透明度经 `LocalTopAppBarTitleAlpha` 下发，折叠态胶囊对二级页顶栏的居中避让经 `LocalTopAppBarCenterObstructionStart` 下发（`Route.Main` 内覆盖为 `Dp.Unspecified`）。所有 TopAppBar 走 [AdaptiveTopAppBar](app/src/main/kotlin/top/yukonga/mishka/ui/component/AdaptiveTopAppBar.kt)（宽屏固定不折叠，纵向空间紧张，内部自带 `topBarStartInset` 与 `contentOffset < -1f` 滚动判据）；**所有页面均不设最大宽度限制**，保持全宽布局。
- **横屏屏幕缺口与侧边栏缩进**：miuix `Scaffold` 不自动 padding 内容，所有页面（含主页 4 个 Tab 与二级页）的根 `LazyColumn` 均在 `layerBackdrop(backdrop)` 之后加 `Modifier.horizontalCutoutPadding()`（同时补齐水平 `displayCutout ∪ navigationBars` 与 `sidebarStartInset()`）。`AboutScreen` 的 `AdaptiveTopAppBar` 因 `defaultWindowInsetsPadding = false` 需传 `contentModifier = Modifier.horizontalCutoutPadding(applySidebarInset = false)`（避免与顶栏自带的 `topBarStartInset` 重复缩进），`AboutContent` 的头部 `Column` 与 `LazyColumn` 各自加 `.sidebarStartInset()`；`GlassSearchOverlay` 传 `horizontalInsetsModifier = Modifier.horizontalCutoutPadding()`、`searchTopPadding = LocalTopBarExtraTopInset.current`，结果 `LazyColumn` 同步加 `.horizontalCutoutPadding()`。
- **Card 间距**：水平 12.dp，每项统一 `padding(horizontal = 12.dp).padding(bottom = 12.dp)`；不用 `Arrangement.spacedBy`。**TextField 表单**不包 Card，直接同样的 padding。
- **多组件卡片拆为独立 lazy item（滚动性能）**：`LazyColumn` 里禁止 `item { Card { 多行 } }`——整卡一次性组合，行多时滚动/展开卡顿。改用 [GroupedCardItems](app/src/main/kotlin/top/yukonga/mishka/ui/component/GroupedCardItems.kt)：`groupedCardItems(keyPrefix, items = listOf(CardItem("k") { row() }, ...))` 每行独立 item，`CardSegment` 分角拼回视觉连续的卡片。要点：**分角背景**——有圆角的首/末段用 `squircleSurface`（fill+clip，**必须 clip**，否则段内 clickable 的方角涟漪溢出圆角），中间段纯 `background`（无 offscreen 最省），非末段直底角且不透明时通过 `drawBehind` 向下延伸 2px（`seamBleed`）防止 0.5x 降采样 RenderNode 光栅化漏出黑缝；语义对齐 miuix Card（surfaceContainer + 16.dp 圆角，preference 自带内边距故段 `insidePadding=0`）；`outerBottomPadding` 按所替换 Card 的 bottom padding 传；条件行用 `buildList`。`groupedCardItems` **不加 item 动画**（拆分是不可见的纯性能优化），需要动画自行在 item 内 `Modifier.animateItem(...)`，**placement spec 不能设 null**——否则下方各组硬跳、无展开感。
- **不适用 groupedCardItems**：纯静态文本卡（ExternalControl 提示、RootSettings 警告）与视差 + textureBlur 的 AboutScreen 保持单 `item { Card }`；AboutScreen 内容 Column 用 `heightIn(min = 视口高)` 而非 `fillParentMaxHeight()`——后者钉死恰好一屏，横屏矮视口下超出内容被裁且无法滚动。
- **ProxyScreen 特例**：展开状态从 item 内 `rememberSaveable` 上提到屏幕级 `SnapshotStateList`（节点行是顶层 lazy item、随展开动态增删，存 item 内会随销毁丢失）。**分行恒 `chunked(2)`**，「单列显示」的切换由行内自定义 `Layout` 按 `animateFloatAsState(tween(300))` 进度插值完成（节点宽半宽↔整宽、第二项位置右侧↔下方、行高单行↔两行；`NodeRowVerticalGap = 12.dp` 对齐段间 bottom padding，竖排 y 基准取首项实际高度而非行 max 高度）。**不要改回按开关切 `chunked(1/2)`**——行数一变 lazy key 语义整体错位，前半段是同 key 内容瞬变（无动画）、后半段是新 key fadeIn，`animateItem()` 对不上 key 帮不上忙，观感即「硬切」；morph 收进单个行 item 内部才能让两个节点同处一个 layout scope、位置与宽度连续插值。进度 `State<Float>` 传进 measure 阶段读取，**禁止在 composition 里 `by` 解包**。**排序 + 分块结果必须在 LazyColumn 之外 `remember(groups, sortOption)` 缓存**——content lambda 随 `expandedGroups`/`testingNodes` 等任一变化整体重跑，而 `/proxies` 延迟是逐条回填 groups 的，一次「测试全部」会把几百节点的排序重放几十遍；key 取 `groups` 而非 `uiState`，否则测速中的标记变化也会让缓存失效。节点名两种排布都不截断，走 `basicMarquee(iterations = Int.MAX_VALUE)` + `weight(1f, fill = false)`（marquee 仅在超容器时才动，短名零开销）。组头与节点行都用 `Modifier.animateItem()` 替代 `AnimatedVisibility`（一次性组合整组才是卡顿源）；组头底角随展开 `16.dp↔0.dp` 走 `animateDpAsState(tween(300))` 经 `CardSegment.bottomCornerRadius` 覆写，target 必须判 `isExpanded`（目标态）而非 `rows.isEmpty()`，否则圆角要等收起动画跑完才开始。
- **ProxyScreen 收起是连续高度收缩，不是 disappearing item 淡出**：点收起时**先跑动画、结束才从 `expandedGroups` 摘除**，期间 `retainedGroups`（非 saveable）保住行 item 继续产出，行高按 `(rowCount * 进度 - rowIndex).coerceIn(0f,1f)` 收缩（末行先卷完、逐行往上），内容仍按完整高度测量顶部对齐、由段上 `clipToBounds()` 裁掉——**卷起而非压扁变形**。段内底距 12dp 由行内 Layout 承担而非 `CardSegment.insidePadding`，否则收完残留一条底色。**不能直接移除 item**：移除后行变 disappearing item 脱离布局原位淡出，而下方内容目标位置已贴到组头、靠 placement spring 从远处追赶，两者交叠穿插即「收起时卡片不连贯」。**动画期间必须关掉 placement 动画**（`animateItem(placementSpec = null)`）：高度收缩本身已连续，再叠 spring 追赶会让行与行拖影不同步；开关用布尔标记而非直接读进度 State（读进度会让整屏每帧重组），单列 morph 期间同理。per 组进度存屏幕级 `mutableMapOf<String, MutableFloatState>`（普通 map，不是 `mutableStateMapOf`——它能驱动 UI 靠的是 `toggleGroup` 每次 `getOrPut` 之后必定跟一次 SnapshotStateList 写），进程恢复时 map 为空 → measure 取 `?: 1f` 直接全高无动画；打断重入靠 `expandJobs[name]?.cancel()`，被 cancel 的旧 job **不**清理状态（交给接手的新动画）。
- **代理组头图标**：网络图片与默认占位统一使用 `32.dp`，避免切换「显示图标」时撑高条目。
- **Edit Dialog 按钮顺序** `not_modified | cancel | confirm`（三按钮 weight(1f) + `spacedBy(8.dp)`，confirm 用 `textButtonColorsPrimary()`），内部输入框使用 `GlassTextField`。**长内容 Dialog**：miuix `GlassDialog` 手机上不限 content 高度，过长会把底部按钮顶出屏——包 `Column(Modifier.heightIn(max = 500.dp))`，滚动区 `weight(1f, fill = false).verticalScroll(...)`，按钮作为非加权子项固定底部。**选项列表 Dialog**（入口行点击弹出、内含若干操作行）：`insideMargin = DpSize(0.dp, 24.dp)`——水平 0 让 `ArrowPreference` 全出血（涟漪铺满整宽），行自带 `horizontal = 24.dp` 内缩；垂直 24 补内置 title 顶距（miuix 的 title 自身仅 `bottom 12dp`，垂直置 0 会贴顶）。**弹 Dialog 的入口行设 `holdDownState`**（dialog 打开期间保持按下态，MIUI 惯例，并在 `onDismissRequest` 立即清除）；操作行先关自身再弹下一层时无按下态窗口，不设。**玻璃表面内的分组卡片**（`GlassDialog` / `GlassBottomSheet` / `AboutScreen` 背景动效之上）统一使用 `GlassCard`，单选弹窗包裹 `RadioButtonPreference(radioButtonLocation = RadioButtonLocation.End)`，选中与当前一致时直接关闭不触发更新（仍用 `rememberUpdatedState` 接住 `onSelect`）。
- **BottomSheet 内容要自己补 inset 与高度过渡**：`WindowBottomSheet` 的 `defaultWindowInsetsPadding = true` **只装了 `imePadding()`**（名字有误导性）；水平 24dp 来自 `insideMargin` 默认值；`displayCutout` 与 **`captionBar`（小窗/桌面窗口模式的系统标题栏）**仅取 top 分量参与算 `safeTopInset`、用作 `heightIn(max)`，**不产生任何 padding**。内容根节点因此要加 [`sheetContentSafePadding()`](app/src/main/kotlin/top/yukonga/mishka/ui/util/WindowSize.kt)——取 `systemBars`（已含 statusBars/navigationBars/**captionBar**）∪ `displayCutout` 的**底部**，**不要逐项列举**（漏 captionBar 就是小窗下贴边的原因）。两处刻意排除：① **不含 ime**（sheet 已装 `imePadding()`，并进来叠成双倍底距）；② **不含水平方向**（sheet 是 `BottomCenter` 对齐且 `widthIn(max = 640.dp)`，水平 inset 只在有缺口的单侧生效，加上反而把居中内容推偏——与二级页 `horizontalCutoutPadding()` 场景不同，那里内容是全宽的）。**高度过渡**走 `Modifier.sheetHeightTransition()`：内容 Column 是 `wrapContentHeight()`，sheet 高度完全跟随内容且无动画，loading 切列表、条数增减都会硬跳；spec 与 sheet 入场动画同参（`folmeSpring` 是 miuix public API，别自己凑 spring 参数）。
- **卡片内背景水印绘制**（速度卡折线图 [TrafficSparkline](app/src/main/kotlin/top/yukonga/mishka/ui/screen/home/TrafficSparkline.kt) 与订阅卡用量条 [SubscriptionUsageBar](app/src/main/kotlin/top/yukonga/mishka/ui/screen/home/SubscriptionUsageBar.kt)；后者形状即前者退化成的方波，两者共用 `HomeShared.kt` 的 `Watermark*` 常量，**新增水印一律复用**否则同行两卡的绘图区高度/浓度会错开）：miuix `Card` 走 `squircleSurface`（fill + clip），**子内容会被自动裁到圆角**，卡内可直接铺满绘制、无需自套 `squircleClip`。三条要点：① `insideMargin = PaddingValues(0.dp)` + 内层 `Box(fillMaxSize)`，文字挪进 `Column(padding(16.dp))`，绘制层才能铺满（`BasicCard` 用 `propagateMinConstraints = true`，`fillMaxHeight` 的 Card 会把 min 约束传到 content）；② 绘制层用 `Modifier.matchParentSize()` **不参与测量**，卡片高度仍由文字决定——否则同一 `IntrinsicSize.Min` Row 里的邻卡会被一起拉高；③ 绘制层自身要 `clipToBounds()`，滑动动画会把曲线画到左右边界外。
- **1Hz 数据的连续动画**：`TrafficHistory.seq` 单调递增，既是动画 key（列表内容相等时无法区分「新采样点与上一点等值」）**也是动画目标值本身**——`Animatable` 追踪 `seq` 这个绝对量、`animateTo(seq)` 且**绝不 snapTo 归零**，进度由 `1 - (seq - scroll.value)` 反推。**这是防跳变的关键**：新点随重组立即进入绘制，而 `LaunchedEffect` 启动动画晚至少一帧，若用「snapTo(0) + animateTo(1)」的相对进度，那一帧会拿新点配旧进度画出整体左移、下一帧再被拽回形成双向抖动；数据早于动画时长到达时 snapTo 还会反向回退。绝对量方案下动画未启动时进度天然为 0。单格时长取 **1100ms 略长于 1Hz 推送周期**，让动画总在跑完前被下一帧接上（稳态恒落后约 0.1 格）以吸收抖动；取整 1000ms 则每周期末尾静止一小段。**滚动窗口的 x 步长取 `capacity - 2`**：窗口填满后最老的点滑入起点恰落在 `x=0`、终点滑出到 `x=-step`，左边缘始终有内容；按直觉的 `capacity - 1` 会让左端在 `0..step` 之间来回，每周期闪出一道空白。滑入进度与纵轴上限都在 `onDrawBehind` 里读（draw 阶段读 State 只重绘不重组）。
- **语义色 token**：状态/延迟/按钮/错误色统一走 `ui.theme.StatusColors`（`runState`/`delay`/`actionButton`/`danger`/`healthy`/`warning`/`neutral`/`selectedNodeContainer`/`trafficUpload`/`trafficDownload`/`usage`）。**禁止屏幕里散落 `Color(0xFF...)`**；合法颜色源仅 `MiuixTheme.colorScheme.*` 与 `StatusColors`。
- **Flow 收集**：所有屏幕用 `collectAsStateWithLifecycle()`，不用 compose runtime 的 `collectAsState`——后台时上游不再驱动重组。
- **主页 IP 是接口地址，不是代理公网出口**：VPN 显示与 `VpnService.Builder` 同源网关所在的接口；ROOT TUN 按运行中 `/configs` 的 `tun.device` 取接口，不根据 fake-IP 地址段或尚未生效的设置猜测；ROOT TPROXY 显示 `ConnectivityManager.activeNetwork` 的非 VPN 接口。IPv4 优先，无 IPv4 时展示 IPv6；缺失接口/地址时地址、网卡、Badge 都显示 `--`。TUN/LAN/WAN 分类由平台采集层随地址一起发布，UI 不再按字符串前缀判断 TUN。
- **状态形状以 Strong Skipping 为准**：本项目 Compose 编译器默认开启 Strong Skipping，裸 `List`/`Map`/`Set` 按引用相等（`O(1)`）判断跳过，**不引入** `kotlinx.collections.immutable` 的 `ImmutableList`/`ImmutableMap`/`PersistentSet`，也**不给含集合的模型加 `@Immutable`/`@Stable`**——换成不可变集合或补稳定性注解都会让跳过退化为 `O(N)` 的 `.equals()`，反而劣化滚动与重组。持有集合的 UiState 保持普通 `data class` + 只读集合引用，生产端（Repository / Provider）直接暴露 `List` 即可，不需要在 UI 层转换；`@Immutable`/`@Stable` 仅用于非 data class 的状态持有者 / Backdrop（如 `CombinedBackdrop`）与纯原始字段小 data class（如 `InnerShadow`、`MiuixHomeBottomLayoutInfo`）。其余 Miuix 规范（组件选型、毛玻璃、布局与动效红线）不受此条影响。
- **帧率级 State 不能在组合期读**：滚动折叠比例、动画进度这类每帧都变的值，用 `computedStateOf` 包成 `Dp`/`Float` 再 `by` 解包等于把失效上浮到整个 restart scope（值每帧都不同，结构相等去重不生效）。一律以 `State<T>` 或 `() -> T` 透传，由消费方在 **layout/draw 阶段**读：布局用自定义 `layout{}` modifier（`AdaptiveTopAppBar.kt` 中的 `topBarStartInset` 是现成范式，**不要** `Modifier.padding(value)`），绘制用 `graphicsLayer{}` / `onDrawBehind{}`（`Modifier.rotate/scale/alpha` 这些值形式包装同样是组合期读，合并进已有的 `graphicsLayer{}` 即可）。只有夹紧成布尔或离散档位后才可在组合期读。
- **持续动画在不可见时必须停**：[BgEffectModifier](app/src/main/kotlin/top/yukonga/mishka/ui/component/effect/BgEffectModifier.kt) 的帧循环与 [BgEffectBackground](app/src/main/kotlin/top/yukonga/mishka/ui/component/effect/BgEffectBackground.kt) 的色阶推进都由 `alpha()` 门控——About 页滚到底后 alpha 归零，两者不停就是纯空转（色阶的 spring 还会持续让 draw 失效）。**判定只能在 draw 里做**：alpha 是延迟读的 lambda，组合期拿不到；draw 阶段的快照读会在 alpha 变回非零时自动重新触发 draw，故不需要额外唤醒路径。协程侧要门控则用 `snapshotFlow { alpha() > 0f }.first { it }` 挂起，**不能** `by` 解包（那正是上一条禁止的组合期读）。
- **Compose 1.13.0 API 约定**：派生状态用 `computedStateOf`，条件显隐动画用 `CapturedAnimatedVisibility`。`TextField` / `BasicTextField` 统一使用 `TextFieldState`（`rememberTextFieldState`，按 ID/UUID 重置时包 `key(...)`，单行用 `TextFieldLineLimits.SingleLine`，长度限制用 `maxLengthReject`），无捕获 `InputTransformation` 提取为文件级顶层常量避免重组期重复分配。

---

## 模糊参数基线（写死，改动必须同步本节）

以下数值是 **2026-12-11 对齐提交 `3d4cad05` 顶部观感后**的固定基线，代码中按此硬编码，不按主题/设备分档（仅低性能设备走降级路径）。任何一项要调，必须同时改本表并说明原因，否则视为偏离规范。

### 顶栏 `MiuixBlurredBar`（[MiuixPageUtils.kt](../app/src/main/java/com/Badnng/moe/ui/miuix/MiuixPageUtils.kt)）

| 参数 | `progressive = true`（默认） | `progressive = false` |
| --- | --- | --- |
| `blurRadius` | `18f`，实际上限 `min(18f, 52f / density)` | `20f` |
| `blendAlpha` | `0.14f` | `0.8f` |
| 渐变 | `ProgressiveBlur.Top.copy(startFraction = 0.15f, endFraction = 1f, curve = 1.25f)` | — |
| 混合色 | `surface α = 0.52f × (1 − collapseProgress)`，再叠 `dim × blendAlpha × collapseProgress`（`BlurBlendMode.Multiply`）；`dim` 深色主题取 `surface`、浅色主题取 `onSurface` | 单色 `surface α = blendAlpha` |
| 顶部薄雾（veil） | **无**——不要加回白色/底色纵向渐变 | — |
| `featherHeight` | `16.dp`（截图页 `MiuixCaptureScreen` 显式 `44.dp`）；实际栏外延伸按 `featherProgress`（默认跟随 `collapseProgress`）缩放 | 同左 |
| 低档设备降级 | 纯色纵向渐变 α `0.96@0 / 0.94@0.15 / 0.86@0.5 / 0.55@0.72 / 0.12@0.9 / 0@1`，另叠 `min(blendAlpha, 0.1f) × collapseProgress` 的 dim；不创建 RenderEffect | 同左（低档分支与 `progressive` 无关，`activeBackdrop` 为 null 时一律走它） |

> 2026-12-12 调整：`featherHeight` 的栏外延伸改为按 `collapseProgress` 缩放（`featherProgress`，默认跟随）。大标题展开时不向栏外多画一段模糊，避免把首段正文洗白；随收起进度逐渐恢复完整羽化。固定顶栏/常驻顶栏（如关于页收起态）显式传 `{ 1f }` 保持原样。

### 弹层遮罩 `MiuixModalScrim`

| 项 | 数值 |
| --- | --- |
| 模糊半径 | `r = 36f × progress^0.92` |
| 颜色矩阵 | `brightness = baseBrightness × blurCurve`（深色 `-0.05f` / 浅色 `-0.06f`）、`contrast = 1f + 0.10f × blurCurve`、`saturation = 1f + 0.05f × blurCurve` |
| 背景缩放 | `1f − 0.06f × progress`（`applyBackdropScale = true` 时） |
| 黑色覆盖 | `tintAlpha = 0.34f`（深）/`0.22f`（浅），α = `tintAlpha × progress^0.55 × (progress / 0.06f).coerceIn(0f, 1f)` |
| 无 backdrop 降级 | `Color(0xFF5A5A5A)`，α = `0.34f`（深）/`0.26f`（浅）× 同上曲线 |
| 可见阈值 | `progress > 0.003f`；整体 `graphicsLayer alpha = (progress / 0.06f).coerceIn(0f, 1f)` |

### 卡片展开 / OOBE morph 背景（[MiuixCardMorph.kt](../app/src/main/java/com/Badnng/moe/ui/screen/miuix/MiuixCardMorph.kt)）

| 项 | 数值 |
| --- | --- |
| 模糊半径 | `r = 60f × progress^0.70` |
| 颜色矩阵 | `brightness` 深 `-0.08f` / 浅 `-0.10f` × `blurCurve`、`contrast = 1f + 0.10f × blurCurve`、`saturation = 1f + 0.05f × blurCurve` |
| 背景缩放 | `1f − 0.06f × blurCurve` |
| 黑色覆盖 | `0.46f`（深）/`0.32f`（浅）× `progress^0.30 × edgeFade`，`edgeFade = (progress / 0.07f).coerceIn(0f, 1f)` |
| 进入阈值 | `progress > 0.003f` |

### 其它固定模糊

| 位置 | 参数 |
| --- | --- |
| [BlurBackdrop.kt](../app/src/main/java/com/Badnng/moe/ui/component/BlurBackdrop.kt)（底部弹层全屏背景） | `blurRadius = 34f × animatedAlpha`；`brightness = 0.18f × α`、`contrast = 1f + 0.2f × α`、`saturation = 1f + 0.08f × α`；底层黑 `0.3f`；alpha 动画 `spring(dampingRatio = 0.9f, stiffness = 300f)` |
| [MiuixTopBarBackButton.kt](../app/src/main/java/com/Badnng/moe/ui/miuix/MiuixTopBarBackButton.kt)（顶栏玻璃按钮） | `blurRadius = 12f`、`noiseCoefficient = 0f`、`saturation = 1.1f`，混合色 `buttonColor × glassAlpha` |
| [MiuixHomeScreen.kt](../app/src/main/java/com/Badnng/moe/ui/screen/miuix/MiuixHomeScreen.kt)（`GlassNavigationBar`） | `blurRadius = 25f`，混合色 `surface α = 0.8f` |
| [MiuixHomeScreen.kt](../app/src/main/java/com/Badnng/moe/ui/screen/miuix/MiuixHomeScreen.kt)（`FloatingToolbar` 悬浮底栏） | `blurRadius = 25f`，混合色 `surfaceContainer α = 0.6f` |
| [SettingsAbout.kt](../app/src/main/java/com/Badnng/moe/ui/screen/settings/SettingsAbout.kt)（About 页玻璃 logo / 应用名） | `blurRadius = 150f`、`contentBlendMode = DstIn`，形状圆角 `24.dp`（logo）/ `16.dp`（应用名） |
| [MiuixProgressiveNumberPicker.kt](../app/src/main/java/com/Badnng/moe/ui/component/MiuixProgressiveNumberPicker.kt)（时间选择器上下候选区） | `maxBlurRadius = 5.5.dp`、`fadeEndFraction = 0.36f`（`clearHalfBand = 0.5 − 0.36` 夹到 `0.08f..0.28f`），AGSL 单通道对称模糊，中间选中带保持清晰 |
| [IosLiquidGlassNavigationBar.kt](../app/src/main/java/com/Badnng/moe/ui/miuix/liquid/IosLiquidGlassNavigationBar.kt)（iOS 液态玻璃弹层） | `GlassMaterial(blurRadius = 4.dp)`，`surfaceContainer α = 0.4f` |

### 浮层（组件内固定，无法传参）

| 组件 | 规则 |
| --- | --- |
| `GlassBottomSheet` | 8 处调用显式 `progressiveBlur = true`；模糊半径固定 `GlassBottomSheetDefaults.ProgressiveBlurRadius = 32.dp`，rc05 起标题区模糊改为「内容与标题区重叠即淡入」（原 `ProgressiveBlurRampDistance` 已删除） |
| `GlassTopAppBar` | 4 处调用 `progressiveBlur = false`；**禁止**改用它自带的渐进模糊带替代 `MiuixBlurredBar`（rc06 半径 `32.dp`、外扩 `10.dp` 不可按调用覆盖） |
| `GlassSearchOverlay` | 只有 `blurEnabled` 开关，头部模糊半径取库常量 `GlassTopAppBarDefaults.ProgressiveBlurRadius`（rc06 = `32.dp`），不可传参 |

### 禁止

- 不要用 `GlassTopAppBar(progressiveBlur = true)` 或 `GlassBottomSheet` 的默认值来“顺手”产生顶栏模糊：前者半径/外扩不可控，后者默认已改为 `false`。
- 不要在顶栏再叠 `Modifier.blur(...)` 或第二层 `textureBlur`：`MiuixBlurredBar` 内已有一条模糊管线，重复叠加会破坏 `layerBackdrop` 采样并显著掉帧。
- 低性能设备（`MiuixDevicePerformanceTier.Low`）与平台不支持 RenderEffect 时必须走本表「低档设备降级」分支，不要给它们留 `null` modifier 导致画面露底。
