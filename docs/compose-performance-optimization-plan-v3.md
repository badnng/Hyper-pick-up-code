# 澎湃记 Jetpack Compose 性能优化方案 V3（V2 复核修订版）

- 日期：2026-12-02
- 输入：`compose-performance-optimization-plan-v2.md`（V2，218 行；本文件不修改 V2）
- 性质：对 V2 的二次复核勘误。未在 V3 单列的 V2 条目视为维持原文，优先级按本文件 §2/§3 调整。
- 核验方式：直接读取当前工作区源码 + Gradle 依赖缓存（`D:\GradleCache`）+ runtime/material3 AAR 字节码；**未编译、未跑 Macrobenchmark**。
- 总体结论：V2 对 V1 的大部分勘误属实（computedStateOf / keyed SideEffect 字节码可证、E3/E4b/E7/E8/E10/E11/图标缓存失效应验均通过）；但 V2 自身有 2 处硬错误、3处描述不准：**§4.8-1 把普通字段当成 StateFlow、P0-3 崩溃触发时机与影响范围写错、P0-2 两个问题紧迫度不同且几何不能只挪到 Draw、§4.8-2 修复目标漏一半、Miuix 改动未写明规范前置**。

## 0. 决策摘要

1. **§4.8-1 的「订阅 UpdateHelper.currentProgress（StateFlow）」作废**：该字段是 `@Volatile var currentProgress: Float?` 普通字段（UpdateHelper.kt:72），不存在可订阅的 Flow。先改「按帧节流」低风险方案，或单独立任务把进度上报改为 `MutableStateFlow` 后再订阅。
2. **P0-3 触发时机修正**：崩溃在**打开定时弹窗时**就发生，不是点进自定义时间选择器才崩；且只影响 MD3E 路径，Miuix 路径不受影响。修与测都只需覆盖 CaptureScreen 的 `ScheduledNotificationSheet`。
3. **P0-2 拆分**：拖动中状态写取消手势（持续性功能缺陷）先修；fillProgress 作为 remember key 的逐帧重算只发生在填充动画窗口内，降为同一任务内的第二步。几何数据手势命中测试也在用，必须保留「按需现算」通道。
4. **§4.8-2 补全**：除 `targetGlassProgress` 外，`glassProgress`（animateFloatAsState）也在组合期被消费，两条读取要一起挪到绘制期。
5. **流程前置**：所有 Miuix 侧改动实施前必须先读 [docs/Miuix-ui-guidelines.md](docs/Miuix-ui-guidelines.md)（AGENTS.md 硬性要求）。
6. **证据链留档**：V2 引用的 APK 产物（META-INF 版本、baseline.prof 12,840 B 等）当前工作区不可复查，结论以 Gradle 缓存佐证为准；后续核验请随文留存 `gradlew :app:dependencies` 输出或产物副本。

## 1. V2 勘误表（必须改）

| # | V2 位置 | V2 说法 | 核验结果 | V3 处理 |
|---|---|---|---|---|
| F1 | §4.8-1 | 「改为订阅 UpdateHelper.currentProgress（StateFlow）」 | `currentProgress` 是 `@Volatile var currentProgress: Float? = null` 普通字段（UpdateHelper.kt:72），无 Flow 可订阅；SettingsAbout.kt:192/215/327/384 等多处直接读字段 | 改法改为「按帧节流轮询」或「先把进度上报改 MutableStateFlow（独立任务）再订阅」；不要写成一步替换 |
| F2 | P0-3 | 「点开自定义时间选择器必崩」「验收：打开选择器均正常」 | `rememberTimePickerState` 在 `ScheduledNotificationSheet` 函数体顶部（CaptureScreen.kt:2158-2161），弹窗一打开即构造 state，55–59 分打开弹窗就崩，无需进入自定义分支 | 触发条件改为「55–59 分打开定时弹窗即崩」；验收步骤测「打开弹窗」而非「打开选择器」 |
| F3 | P0-3 | 未区分 UI 路径 | Miuix 走 `MiuixScheduledNotificationSheet`（MiuixScheduledNotificationSheet.kt:62-64），用 `mutableIntStateOf` 存时分且无 +5，不越界、不崩 | 影响范围标注「仅 MD3E 路径（CaptureScreen 的 ScheduledNotificationSheet）」；修与测不含 Miuix 路径 |
| F4 | P0-2 | 手势取消与逐帧重算并列为同一 P0，改法「几何计算移到绘制/布局阶段」 | 两者紧迫度不同：手势被 `pointerInput(items, geometry, selectedItemId, isLoading)`（SettingsStorage.kt:699）取消是持续性功能缺陷；fillProgress 作 remember key（SettingsStorage.kt:652）的逐帧重算只在填充动画窗口发生。且 geometry 同时用于 pointerInput 命中测试（capRadius、left/right），只挪到 Draw 会打断手势 | 拆两步：先修手势 key（rememberUpdatedState/provider）；再把 fillProgress 驱动的几何重算挪出组合，provider 需能按需现算几何供手势使用 |
| F5 | §4.8-2 | 只指出 `targetGlassProgress` 的 derivedStateOf + 组合期读入 | 同段 `glassProgress = animateFloatAsState(...)` 也被组合期消费（`glassScale = 0.86f + 0.14f * glassProgress`，MiuixTopBarBackButton.kt:102 附近），动画期间每帧重组 | 修复目标补全：target 读取与 glassScale 消费一起挪到 graphicsLayer/绘制期 |
| F6 | §7 批次 | 未写 Miuix 规范前置 | V2 多个条目动 Miuix 侧代码（MiuixPageUtils、MiuixTopBarBackButton、BlurState） | 每个涉及 Miuix 的批次前注明「先读 docs/Miuix-ui-guidelines.md」 |
| F7 | §1 核验方式 | 引用 debug/release APK 产物证据（META-INF 版本、baseline.prof 12,840 B + baseline.profm 1,771 B） | 当前工作区 `app/build/outputs/apk` 无任何产物，数字不可复查；版本类结论可由 Gradle 缓存旁证（runtime-android 仅 1.13.0-rc01；material3 缓存 alpha19 与 alpha22 并存，冲突解析抬升到 alpha22 成立） | 结论标注「以依赖缓存为证」；产物类数字标记为不可复查，重新构建后补留档 |

## 2. P0（按 V3 修正后执行）

### P0-1 导入图片链路（维持 V2，核验通过）

V2 证据链抽验属实：AddOrderBottomSheet.kt 导入回调在 `rememberCoroutineScope().launch` 内依次执行元数据解析 → 全尺寸解码 → `RecognitionRouter.recognizeImage` → `ScreenshotStorage.saveBitmap`，无 `withContext`；`PaddleOcrHelper.initAsync`/`recognizeAsync` 只用 Mutex 不切线程，仅 ML Kit 条码显式 `Dispatchers.Main`。改法维持 V2（IO + Default 分流），验收与回归要求不变。

### P0-2 存储圆柱（按 F4 拆两步）

1. **第一步（功能缺陷，先修）**：`pointerInput(items, geometry, selectedItemId, isLoading)`（SettingsStorage.kt:699）去掉 `geometry`/`selectedItemId` key，改 `rememberUpdatedState` 或 lambda provider 在事件发生时取最新几何与选中态；修复拖动中写 `selectedItemId`（765/950）导致跨段拖动断触。
2. **第二步（动画窗口重组）**：fillProgress（SettingsStorage.kt:625-662）从组合期 remember key 链中解耦，几何改为绘制/布局期计算；**手势命中测试必须保留按需现算能力**（provider 读当前 fillProgress 现算 capRadius 与边界），不能只把几何挪进 Draw。
3. 视觉语义（圆柱升起、淡入淡出、引导线、拖动时长）不变。

**验收**：第一段按住拖到第二段不中断；填充动画期间该组件 recomposition 计数不随 fill tick 增长；命中区域与改前逐点一致。

### P0-3 时间选择器分钟越界（按 F2/F3 修正范围）

- **触发条件**：每小时 55–59 分打开 MD3E 定时弹窗（`ScheduledNotificationSheet`）即构造 `rememberTimePickerState(initialMinute = MINUTE + 5)`（CaptureScreen.kt:2158-2161），material3 1.5.0-alpha22 的 `TimePickerStateImpl` 对 minute 有 `require(0..59)`（字节码已复核），直接抛 `IllegalArgumentException`。
- **影响范围**：**仅 MD3E 路径**。Miuix 路径（`MiuixScheduledNotificationSheet`）用 `mutableIntStateOf` 存当前时分、无 +5，不受影响。
- **改法**：`Calendar.add(MINUTE, 5)` 后再取 hour/minute（保留跨小时进位），不要直接 +5。
- **验收**：55–59 分及 23:55–23:59 打开弹窗正常，默认值 = 当前时间 +5 分钟；Miuix 路径回归确认无变化即可。

### P0-4 图标缓存失效（维持 V2，核验通过）

`BrandIconResolver.kt:48` 的 `cacheKey = "custom_${brandName}"` 与 `saveCustomIcon`/`saveCustomMappings`/`deleteCustomIcon` 不 evict 属实（`clearMemoryCache` 仅 FairMemoryManager.kt:213 内存压力时调用）。修法维持 V2（key 带 path+mtime+size 或保存/删除定点 evict）。

## 3. P1（按 V3 修正后执行）

### 3.1 关于页进度轮询（§4.8-1，按 F1 改写）

- **位置维持**：SettingsAbout.kt:381-389 的 100ms 轮询、:839-875 的 150f textureBlur。
- **改法（二选一，按风险排序）**：
  1. **低风险**：保留轮询但按帧/百分比取整节流（百分比变化才写 `downloadProgress`），配合 blur 半径/复用先测；
  2. **正确但前置更大**：先把 `UpdateHelper.currentProgress` 从 `@Volatile var` 改为 `MutableStateFlow<Float?>`（UpdateHelper.kt:72，注意 105/118/123/127/277/296 等写入点与 SettingsAbout.kt:192/215/327/384 等读取点一并迁移），再在 UI 层 `collectAsState` 订阅。
- **不要**写「直接订阅 currentProgress」——该字段不是 Flow，无法订阅。

### 3.2 顶栏返回按钮逐帧组合（§4.8-2，按 F5 补全）

- **位置**：MiuixTopBarBackButton.kt:88-102 及其后 `glassScale` 计算。
- **改法**：`targetGlassProgress`（derivedStateOf 读 `collapseProgress()`）与 `glassProgress`（animateFloatAsState）的**两处组合期读取**一并挪到 graphicsLayer/绘制期；blur 参数走 lambda。只挪 target 不挪 glassScale 无效。
- **前置**：先读 docs/Miuix-ui-guidelines.md。

### 3.3 其余 P1 条目（维持 V2）

4.2 runBlocking 补取消保护、4.3 详情首帧（exportApiKeys + 报告构建）、4.4 二维码首次生成后台化、4.5 图片/图标同步读取、4.6 广播先加 requestCode extra、4.7 各项及 §4.8-3（GroupDetail item 内 BoxWithConstraints）、§4.8-5（图标缓存，已升 P0-4）均维持 V2 判定与改法。

## 4. V2 抽验通过、维持不变的结论

以下 V2 结论经源码/字节码复核属实，后续实施直接采信：

- **E1/E2**：runtime 1.13.0-rc01 字节码含 `computedStateOf`（ComputedStateKt）与 keyed `SideEffect`（key1–key4 及 vararg `keys` 重载，Effects.kt），且均无 Experimental 注解；V1 的「版本不支持」作废成立。
- **E3**：remember key 用 equals，结构相等命中缓存；真正浪费在 MiuixCaptureScreen.kt:259-261/602 附近的逐重组 `filter`。
- **E4b**：WearableSyncManager.kt:782、906 直接读 `incompleteOrders.value`/`completedOrders.value`，合并 Room Flow 后必须保持 Eagerly 或提供同步快照接口。
- **E7**：SimpleRuleCenterContent.kt:247-252 是 `repository.load()`/`wordRepo.load()` 磁盘读取，不可 SideEffect。
- **E8**：onSizeChanged 同为 Layout→Composition 反向写，不算修复。
- **E10/E11**：OrderWidgetBrandIcons.kt:12 `useCache=false` + 缩放回收属实；FIRED 广播仅 `setPackage` 无 requestCode extra 属实。
- **P0-1 证据链、P0-4 缓存失效**：见 §2。
- **§1 版本结论**：Compose 1.13.0-rc01、material3 冲突解析 1.5.0-alpha22 与 Gradle 缓存一致；BOM 被 Miuix 传递依赖抬升的判断成立。
- **§5 P2、§6 Baseline Profile 前置、§8 验收约束**：维持 V2。

## 5. 实施批次与提交顺序（V3 修订版）

- **批次 0**：P0-3（小时级、仅 CaptureScreen 弹窗）、P0-4 图标缓存失效、P0-2 第一步（手势 key）；补 §6 benchmark 前置。
- **批次 1**：P0-1 导入图片链路（单独提交、可回滚）。
- **批次 2**：P1 低风险——3.1 节流方案、4.2 runBlocking、4.3 详情首帧、4.4 二维码、4.5 图片/图标读取、4.6 广播 extra、4.7 中低风险项。
- **批次 3**：独立专项——P0-2 第二步（fillProgress/几何解耦）、组订单 Flow、关于页 blur、3.2 顶栏返回按钮（**前置：读 docs/Miuix-ui-guidelines.md**）、V1 §12 Profile 项。
- **每个提交只做一类改动**；Miuix 相关提交在描述中标注已读 Miuix-ui-guidelines.md。

## 6. 统一验收约束（维持 V2 §8，补一条）

- 不改变布局、颜色、文案、点击区域、手势线沉浸、动画 spec/时长/目标值/插值、退出时序。
- 不引入新的 Loading、占位、图片后出现或布局跳动。
- MD3E / Miuix 双路径、四种识别触发方式全部回归（P0-3 例外：仅回归 MD3E 定时弹窗 + Miuix 无变化确认）。
- 保持数据库排序、空列表、初始值、完成操作后的页面关闭顺序。
- 动画/转场用真机逐帧对比；IO 用主线程 Trace；列表用 Release 滚动 benchmark。
- **新增**：涉及 Miuix 组件/模糊/弹层的改动，合入前确认已对照 docs/Miuix-ui-guidelines.md 自查（尤其 layerBackdrop 与 textureBlur 递归渲染禁令）。
