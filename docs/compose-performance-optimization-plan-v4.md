# 澎湃记 Jetpack Compose 性能优化方案 V4（Rev 4.2 施工定稿版）

> **文档定位**：本文档为澎湃记（Hyper Note）Jetpack Compose 性能优化的**唯一权威施工定稿版（V4 / Rev 4.2）**，完全自包含，可直接作为研发排期、原子提交、Code Review 与验收的唯一依据；Rev 4.2 修订记录见 §1.3。三模型（Kimi K3.1 Pro / DeepSeek V4.1 Flash 1017 / MiMo v2.6 Pro）历史演进与实证对比资产完整归档于文末 **附录 A**。

> **施工状态（2026-12-02，全部改动保持未提交、整合于单一工作区；真机实测由用户执行）**
>
> | 批次 / 任务 | 当前状态 | 已实施内容与验证边界 |
> |---|---|---|
> | **批次 0-Hotfix / P0-3** | **代码已改，待真机专项验收** | `CaptureScreen.ScheduledNotificationSheet` 已改用同一个 `Calendar` 实例 `add(Calendar.MINUTE, 5)` 后读取时、分，覆盖 55–59 分及跨日进位；55–59 分、23:55–23:59 与 Miuix 回归尚未执行，不能标记为已验收。 |
> | **批次 0A / 评测工程与种子** | **代码已改，离线编译已通过，未跑真机** | `:baselineprofile` 模块、`benchmark` buildType、`profileable`、ProfileInstaller / Macrobenchmark / UIAutomator、`BuildConfig.ENABLE_LOGCAT_CAPTURE` 均已配置。种子订单 ID 已拆成独立订单 `0..119`、组成员 `1000..1047` 两段，配合 `insertOrReplace` 与只删种子区间的 cleanup，修掉此前 `UNIQUE constraint failed: orders.id`；`auto_group_enabled=false` 与 OOBE key 已写入。`:app:compileDebugAndroidTestKotlin` 与 `:baselineprofile:compileNonMinifiedReleaseJavaWithJavac` 通过。 |
> | **批次 0A / 首份真机基线** | **部分完成（启动 + 主列表滚动已采集）** | Redmi `2602BRT18C` / Android 17 / arm64 / 120Hz，app `benchmark`（Release 派生，minify+shrink，debuggable=false）手动 `am instrument`，两场景各 10 iterations。Startup TTID median **308.630ms**；主列表滚动 `frameDurationCpuMs` P50 **13.1177ms**、P95 **19.1920ms**。原始 JSON / instrumentation / Perfetto traces 位于 `D:\opencode-scratch\perf-results\2026-12-02-release\`。`BaselineProfileGenerator` 因「规则」tab 选择器失败，应用自有 `baseline-prof.txt` **未生成**；8 大场景未全部覆盖。 |
> | **Miuix blur/backdrop 专项（真机归因）** | **已定位，接受设计成本，本轮不改代码** | 同设备/同 seed/同 Release 对照：Miuix CPU P50 **13.1177ms**、overrun>8.333ms **22.752%**；MD3E **7.0273ms / 1.962%**；临时 blur-off **7.4275ms / 3.938%**（实验后源码与 APK 均按哈希恢复）。Miuix `TextureOp` 15754 vs MD3E 28、`flush layers` 343 vs 1。多层 backdrop 各自排除不同子树，合并会有自采样/转场首帧风险；没有零视觉变化的小范围高置信改法，**不为 benchmark 数字降画质或做结构改造**。数据在 `D:\opencode-scratch\perf-results\2026-12-02-release-md3e\` 与 `...-miuix-noblur\`。 |
> | **0B / P0-0、P0-4、依赖锁定、P0-2 Step 1** | **代码已改** | `AppLogger` 门控；`BrandIconResolver` 的 `iconRevision` / peek / prewarm / `ImageBitmap` 缓存与 `BrandIconImage`、`ScreenshotBounds`；Compose `1.13.0-rc01`、Material3 `1.5.0-alpha22`、icons `1.7.8` 显式锁定并移除 BOM；存储圆柱 Step 1 拖动断触已修。 |
> | **批次 1 / P0-1、P0-5、P1-15、P1-16、P1-17** | **代码已改，待真机验收** | 导入识别链路、Miuix 详情 `runBlocking` 清零、诊断报告延后到点击、二维码 200/512px 后台化 + LRU + 预热、详情/规则/通知/隐私/NPU/Keystore IO 迁移均已完成。 |
> | **批次 2-A ~ 2-H** | **代码已改，待真机验收** | P1-4、P1-5、P1-10、P1-20、P2-1、P2-2、P2-3、P2-7，以及规则中心、通知应用、设置页、Widget、2-G 绘制/主题、2-H 标注/Prompt 编辑器均已合并。 |
> | **批次 3 / P0-2 Step 2、P0-6、P1-1、P1-6、P1-13、P1-14** | **代码已改，待真机验收** | 存储圆柱已拆 `buildCylinderStaticLayout` / `computeSegmentBounds` / `hitTestSegment`，绘制与命中同源，`chartSize` 反向写与逐帧几何重算已移除；Miuix 弹层模糊、顶栏返回按钮、液态导航栏、Activity/OOBE 动画、预测返回与顶栏绘制均已完成。 |
> | **批次 4 / P1-18、P1-21、P2-4/P2-5/P2-6** | **代码已改，待真机验收** | 定时广播上收屏幕级 `scheduledCodes`（含 `scheduledSyncVersion` 防扫描竞态）；`verticalScrollbar` 已迁 `ModifierNodeElement + DrawModifierNode`；空 `REFRESH_ORDERS` 接收器已删；主题 Monet 共享缓存与剩余 SideEffect/绘制项已收尾。 |
> | **主控统一离线验证（2026-12-02）** | **已通过（仅 2 个既有失败）** | `:app:compileDebugKotlin` ✅；`:app:compileDebugAndroidTestKotlin` ✅；`:baselineprofile:compileNonMinifiedReleaseJavaWithJavac` ✅；`:app:testDebugUnitTest` 共 **181** 个测试，**179 通过、2 失败**，失败仍为既有 `OcrReadingOrderTest.removesRecognitionResultsBelowNinetyThreePercent` 与 `SimpleRuleTemplateCompilerTest.ambiguousPickupLabelUsesFoodContextButExplicitParcelLabelStaysExpress`，与本次改动无关。 |
> | **真机验收（四态 / 双 UI / 四路识别 / Perfetto）** | **未执行（用户自测）** | 所有 `[Core-必做]` 收益均无真机 Profile 证据，不得标记为已验收；自测步骤见 `docs/compose-performance-acceptance-checklist.md`。 |
> | **明确保留/延期项** | **未执行或保守保留** | PP 项仍需真机 Profile 证据；`MiuixGroupScreenshotStack` 的 `BoxWithConstraints` 因父宽参与手势与几何计算而保留；`SettingsRecognition` 的 `keyStore.save()` 仍同步（避免异步乱序）；0A 真机数据未产出。 |
>
> **0A 实测兼容修正**：AGP 9.2.1 的 `com.android.test` 不再暴露 `testBuildType`，同名 `benchmark` buildType 自动匹配目标变体；该模块默认只有 `debug`，因此测试 buildType 继承 `debug`、显式关闭 `isDebuggable` 并配置签名。此项替代 §10.1 中不适用于 AGP 9 的旧写法。

---

## 1. 文档元信息与实测环境基准

### 1.1 文档元信息

| 项目 | 说明 |
|---|---|
| 版本与日期 | **V4（Rev 4.2 施工定稿版）** · 2026-12-02（修订记录见 §1.3） |
| 实测基线 Commit | **`7f7b454`**（`git rev-parse --short HEAD` 实测） |
| 定位锚点约定 | **以类/函数/组件符号名为主锚点，行号为基线 `7f7b454` 辅助参考**（随提交漂移时一律以符号名为准） |
| 覆盖范围 | 应用启动日志管线、主界面（MD3E / Miuix）、订单与订单组详情、设置页全系、OOBE、Miuix 弹层与毛玻璃绘制、规则中心与 Prompt 编辑器、小组件、Room / ViewModel 数据流、手表同步、构建与 Baseline Profile |
| 工程约束 | **全部业务与构建改动均保留在当前工作区、未提交；主控已执行离线编译与 JVM 单测，未连接设备、未执行真机验收；未在仓库内创建缓存或临时目录** |
| 基线红线 | 工作区现存 `app/build/outputs/apk/release/app-release.apk`（内部为旧构建 `Compose 1.12.0-rc01`）**仅作历史打包产物佐证，严禁作为优化前性能基线**；优化前基线必须在 **批次 0A**（仅新增 `benchmark` 评测配置与 BuildConfig 日志开关，零业务代码修改）完成后基于当前代码重新采集，批次 0B 起才允许业务修改 |

### 1.2 实测环境与工具链基准（字节码 + 产物实证）

| 维度 | 实测真相（基线 `7f7b454`） | 实证来源 | 对施工方案的直接影响 |
|---|---|---|---|
| **Compose Runtime / UI** | **`1.13.0-rc01`**（BOM `2025.05.01` 被 Miuix `0.9.5-rc01` 传递依赖抬升） | `D:\GradleCache` `runtime-android:1.13.0-rc01` AAR 字节码；`app-debug.apk` `META-INF` | **`ComputedStateKt.computedStateOf(SnapshotMutationPolicy, Function0)`** 与 **`EffectsKt.SideEffect`（0/1/2/3/4 keys + `Object[]` vararg 共 6 个重载）均存在且无 `@Experimental` 注解**；批次 0B 需在 `libs.versions.toml` 显式锁定 |
| **Material 3** | **`1.5.0-alpha22`**（`libs.versions.toml` 字面值 `1.5.0-alpha19` 被冲突解析抬升） | `D:\GradleCache` `material3-android:1.5.0-alpha22` 字节码；APK `META-INF` | `TimePickerStateImpl(int, int, boolean)` 字节码实测校验 `initialHour in 0..23`、`initialMinute in 0..59`，越界直接抛 `IllegalArgumentException`；批次 0B 显式锁定 |
| **Miuix Blur** | **`0.9.5-rc01`** | `miuix-blur-android-0.9.5-rc01.aar` 字节码 | `DrawBackdropNode` 实现 `ObserverModifierNode` + `DrawModifierNode`，`observeEffects()` 在 Draw 阶段执行，状态变化仅 `invalidateDraw()` 不触发 Composition；`TextureEffectKt.textureBlur` **仅接受原始 `float` 半径与 `BlurColors`，无任何 lambda 重载** |
| **图片加载库** | **Coil `2.5.0`**（`io.coil-kt:coil-compose`，包名 `coil.compose.AsyncImage`） | `gradle/libs.versions.toml` 与源码 import | **非 Coil 3**，禁止使用 `coil3.*` API；支持 `file:///android_asset/...` 资产加载 |
| **构建工具链** | AGP **`9.2.1`**、Kotlin **`2.4.21`**、JDK **`21`** | `gradle/libs.versions.toml`、`app/build.gradle.kts` | Strong Skipping Mode 默认开启；`java.time` 原生可用 |
| **Android SDK & ABI** | `compileSdk = 37` + **`compileSdkMinor = 2`**（android-37.2，Miuix `0.9.5-rc01` 强依赖）、`minSdk = 35`、`targetSdk = 37`、ABI 仅 **`arm64-v8a`** | `app/build.gradle.kts:48-51, 136-140` | 排除 x86/x86_64/armeabi-v7a；Macrobenchmark 必须在本地物理 `arm64-v8a` 真机执行 |
| **R8 与 Baseline Profile** | Release 已启用 `isMinifyEnabled = true`、`isShrinkResources = true`、`proguard-android-optimize.txt`；现存旧 `app-release.apk` 含库合并 `assets/dexopt/baseline.prof`（**12,840 B**）+ `baseline.profm`（**1,771 B**） | `app/build.gradle.kts:98-106`、`app/build/outputs/apk/` | 并非「零 Profile」，但**缺少应用自有 `baseline-prof.txt` 与 `:baselineprofile` 生成模块**（`settings.gradle.kts:36` 仅 `:app`） |

---

### 1.3 Rev 4.1 → Rev 4.2 修订记录（仅文档修订，未改任何业务源码）

| # | 修订点 | Rev 4.1 | Rev 4.2 |
|---|---|---|---|
| 1 | **P1-1 修法** | 保留 `animateFloatAsState`（去 `by`）+ `computedStateOf`：`targetGlassProgress` 仍在组合期读取，滚动 0.18–0.52 区间每帧重组**并未消除** | 改为 `snapshotFlow` + 单 `Animatable`（首帧目标值做初值、`animateTo` 继承瞬时速度）：真正 0 组合期读取且保留原 `spring(1f, 900f)` 手感；另留“最小改动备选” |
| 2 | **批次 0 拆分** | 基线采集与 P0-0 / P0-4 / P0-2 Step1 修复同批，采到的是改后数据，收益不可归因 | 拆为 **0A**（仅评测配置 + BuildConfig 关日志 + 首份基线，零业务改动）与 **0B**（修复），基线先于业务修改产出 |
| 3 | **§10.1 工程前置** | 缺 `self-instrumenting` 与 `:baselineprofile` 模块自身 buildType | 补 `experimentalProperties["android.experimental.self-instrumenting"] = true`、测试模块 `benchmark` buildType 与签名、`:app:signingReport` 预检 |
| 4 | **CI 口径** | “严禁接入 x86_64 云端 CI”表述过严，且未给回归门禁方案 | 改为“x86_64 runner 无法运行 arm64 Macrobenchmark”；回归门禁可选本地真机 / self-hosted arm64 / Firebase Test Lab，CI 仅做构建与静态检查 |
| 5 | **工时与责任** | 无 | 新增 §2.3 批次工时估算（人日区间）与提交流程约定（owner / reviewer / 回滚点 / 基线对比） |
| 6 | **P1-19 模糊复用** | 含 `StackedScreenshotCard` 精确相等复用（动画期半径逐帧变化、几乎不命中，动画期零收益） | 移出 P1-19，归入 **PP-14**（先 Profile 再决策；仍禁止有损 `0.5px` 量化） |
| 7 | **P0-6 表述** | “驱动 `content()` 整页重组” | 收窄为“驱动宿主 `MiuixPageBackdropBox` 与 `MiuixModalScrim` 逐帧重组；`content` 子树实例不变时可跳过” |
| 8 | **遗留事项** | 无 | 新增 §12 遗留风险与开工前待确认项 |
| 9 | **覆盖边界** | 标题称“零漏项” | 主任务表改为“全量任务清单”；§12 增加覆盖边界声明（未列热点按 PP 流程补，不视为缺漏） |

---

## 2. 施工总览、分级门禁与执行约定

### 2.1 优先级定义

- **P0（立即修）**：静态可确证的功能崩溃/缺陷、全局后台持续 IO 污染，或重度主线程阻塞/逐帧高成本重组，不依赖 Profile 即可立项。其中 **`P0-3`（MD3E 定时弹窗越界崩溃）可作为独立单点 Hotfix 立即先行合入**。
- **P1（核心性能项）**：滚动、动画、输入、绘制或首帧路径上的明确高频开销，按 `/jetpack-compose-performance` 7 大维度组织。
- **P2（局部治理项）**：影响较局部或收益依赖数据量与调用频率的确定性清理。
- **P-Profile（先测再定）**：存在可疑热点形态但优化收益或副作用无法仅靠静态代码确认的灰区项，**必须先在 Release 等价变体下跑 Perfetto / Macrobenchmark 证实热点后再立项**。

### 2.2 P1 / P2 Perfetto 门禁分层（防过度工程）

为避免无收益的代码扰动，所有 P1 / P2 条目均标注两级执行标签：
- **`[Core-必做]`**：存在明确主线程阻塞、可见帧率/重组热点、内存峰值或协议/架构缺陷，按批次计划必做。
- **`[Hygiene-伴随/按需]`**：收益偏局部或静态小规模清理（如静态单条 `item` 的 `key`、`CompositionLocal` 上提、纯同步 `SideEffect` 清理等），**仅在触及同一文件的 `[Core-必做]` 提交时顺手完成，或在 Perfetto 证实为热点时单独实施**，不为清理而专门开 PR。

---

### 2.3 批次工时估算与提交流程约定（Rev 4.2 新增）

> 估算口径：单人天（1 人日 ≈ 6h 有效编码 + 自测），按“熟悉本模块、已有真机”估，**±50%，排期前须由 owner 复核**；不含四态回归与真机验收（另计 3–5 人日）。

| 批次 | 内容 | 估算人日 |
|---|---|---|
| 0-Hotfix | P0-3（MD3E 定时弹窗越界，单点） | 0.5 |
| 0A 基线 | `benchmark` buildType / `:baselineprofile` 模块、BuildConfig 关 logcat、首份真机基线 | 2–3 |
| 0B 修复 | P0-0 / P0-4（10 处消费方）/ P0-2 Step1 / 依赖锁定 | 3–5 |
| 1 | P0-1 / P0-5 / P1-15 / P1-16 / P1-17 | 5–7 |
| 2-A ~ 2-H | 8 个低风险子提交（Lazy / 动画 / 绘制 / 广播 / 编辑器等） | 13–19（合计） |
| 3 | P0-6 / P0-2 Step2 / P1-1 / P1-2 / P1-6 / P1-7 / P1-14 预测返回 | 10–14 |
| 4 | P2-7 + PP 立项实施（仅实测证实热点） | 4–6 |
| **合计** | | **约 38–55 人日** |

**提交流程约定（每个原子提交必须附）**：① owner / reviewer；② 改动文件清单与回滚点（`git revert` 一条命令）；③ 对应 §10.2 基线指标对比（无数据不允许合入 `[Core-必做]`）；④ 涉及 Miuix 的提交注明已读 `docs/Miuix-ui-guidelines.md`（第 28 行除外，见 §3.1）。

---

## 3. 核心规范冲突裁决与工程红线

### 3.1 冲突裁决：Strong Skipping Mode vs `docs/Miuix-ui-guidelines.md` 第 28 行

| 对比项 | `docs/Miuix-ui-guidelines.md` 第 28 行（Mishka 模板遗留） | `/jetpack-compose-performance` 规范 + 本仓实证 |
|---|---|---|
| **条款主张** | 要求 UiState `data class` 必须 `@Immutable`，大集合一律 `ImmutableList`/`ImmutableMap`/`PersistentSet`，称「裸 `List` 不可 skip」 | Strong Skipping Mode 下裸 `List<T>` 按 **`O(1)` 引用相等（`===`）** 跳过；给含集合模型加 `@Immutable` 或换 `ImmutableList` 会强制触发 **`O(N)` `.equals()`**，反而劣化滚动与重组性能 |
| **本仓现状实证** | `gradle/libs.versions.toml` 与 `app/build.gradle.kts` **未引入** `kotlinx.collections.immutable` | 全仓仅 **11 处** `@Stable`/`@Immutable`（8 个非 data class 状态持有者/Backdrop + 2 个无集合纯原始字段小 data class `InnerShadow`/`MiuixHomeBottomLayoutInfo` + 1 个 companion 常量），**零集合 `@Immutable`、零 `ImmutableList`** |
| **V4 终审裁决** | **明确禁止执行第 28 行稳定性条款**。实施 Miuix 改动前必须阅读 `docs/Miuix-ui-guidelines.md`，但**仅采信其 Miuix 组件选型、毛玻璃、布局与动效红线**；稳定性与跳过策略一律以 Strong Skipping 规则为准。 |

### 3.2 依赖显式锁定与文档同步治理

1. **依赖显式锁定（列入批次 0B）**：在 `gradle/libs.versions.toml` 中显式升级并固定 Compose 至 `1.13.0-rc01`、Material3 至 `1.5.0-alpha22`，消除当前仅靠 Miuix `0.9.5-rc01` 传递依赖偶然抬升的脆弱状态，确保后续升级 Miuix 时不会意外回落或触发隐式行为变化。
2. **规范文档同步建议（单独文档提交，不混入代码提交）**：
   - 更新 `docs/Miuix-ui-guidelines.md` 第 28 行，注明本项目采用 Strong Skipping 规则、不引入 `ImmutableList`/集合 `@Immutable`；
   - 更新 `AGENTS.md` 中已过时的描述（Kotlin `2.2.10` → 实际 `2.4.21`、`targetSdk 36` → 实际 `37`、`BlurState.hide()` → 实际由 `miuixBottomSheetBlurTracker()` / `MainActivity.kt:767` 归零）。

### 3.3 Compose 1.13 API、MotionScheme 与图片缓存边界

1. **`computedStateOf` vs `derivedStateOf` vs 普通 `get()`**：
   - 高频输入派生的布尔条件或离散档位（如 `scrollState.value > 0`、`progress() > 0.003f`、`glassProgressState.value > 0.005f`）：一律使用 Compose 1.13 **`computedStateOf`**。
   - 仅当计算昂贵需多处读取缓存，或单次重组内读取次数达约 **`10 / statesRead`** 且期间不失效时使用 `derivedStateOf`。
   - 极简属性或集合 `.size`：直接使用普通 Kotlin `get()`。
2. **`SideEffect(keys)` 适用红线**：仅限纯同步、无 `suspend`、无磁盘/网络 IO 的状态同步或回调通知；凡含 `suspend`、磁盘读取或 `Repository.load()`（如 `SimpleRuleCenterContent.kt:247-252`）必须留在 `LaunchedEffect` 中。
3. **`collectAsStateWithLifecycle()` vs `collectAsState()`**：屏幕级会驱动上游后台工作的 Flow 用 `collectAsStateWithLifecycle()`（本仓 4 个主屏已合规）；严禁在 `LazyColumn` item 内逐条 `collectAsStateWithLifecycle()`。
4. **`MotionScheme` 铁律（AGENTS.md 硬约束）**：透明度/颜色等视觉效果动画必须使用 **`defaultEffectsSpec<Float>()`**，尺寸/位置等空间形变动画必须使用 **`defaultSpatialSpec<IntSize>()`**，**严禁混用**。
5. **Coil 2.5.0 与三套图标缓存隔离**：使用 `coil.compose.AsyncImage`（非 Coil 3）；`BrandIconResolver`（品牌自定义图标 + `iconRevision`）、`SimpleRuleCenterContent`（224px 预览缓存）、`OrderWidgetBrandIcons`（64px 独立缩略图缓存）三套缓存严格隔离，互不回收对方 `Bitmap`。

### 3.4 Miuix 毛玻璃红线与 `AGENTS.md` 工程铁律

- **严禁递归渲染**：`layerBackdrop(backdrop)` 与 `textureBlur(backdrop)` / `drawBackdrop(backdrop)` 绝不能处于同一渲染子树；底栏、弹层 Scrim 等覆盖层必须作为 `Scaffold` / 内容层的兄弟节点。
- **采样层顺序**：`Modifier.layerBackdrop(backdrop)` 必须放在 `.fillMaxSize()` 之后、`.horizontalCutoutPadding()` / `.sidebarStartInset()` **之前**。
- **弹层模糊归零**：保持现有 `miuixBottomSheetBlurTracker()` / `MainActivity.kt:767` 的归零机制不变，**不新增重复归零调用**。
- **全局 UI 与业务铁律**：按钮圆角统一 `15dp`；所有可交互控件保留震动反馈；每页手势线必须沉浸（**顺带修复 `SettingsSponsor.kt:135`** MD3E `Column` 的 `windowInsetsPadding(navigationBars)` 阻挡手势线问题）；凡触及识别/规则链路的改动必须回归 **4 种触发方式**（识屏 `ScreenCaptureService`、分享 `ShareRecognitionService`、文本选择 `ProcessTextRecognitionService`、手动导入 `AddOrderBottomSheet`）。

---

## 4. V4 主任务总表（全量任务清单，按批次一一对应）

| 编号 | 优先级 | 门禁层级 | 所属维度 | 主锚点模块 / 符号 | 风险 | 推荐批次 | 正文章节 |
|---|---|---|---|---|---|---|---|
| **P0-0** | P0 | `[Core-必做]` | 全局 IO / 基准污染 | `HyperNoteApp.onCreate` / `AppLogger.startLogcatCapture` | 低 | 批次 0A（开关）/ 0B（治理） | §5.1 |
| **P0-1** | P0 | `[Core-必做]` | 线程与 IO / 内存 | `AddOrderBottomSheet` / `RecognitionRouter` / `PaddleOcrHelper` / `OnlineRecognitionClient` | 中 | 批次 1 | §5.2 |
| **P0-2** | P0 | `[Core-必做]` | 状态 / 布局 / 绘制 | `SettingsStorage`（存储圆柱 Step 1 断触 + Step 2 几何/绘制/反向写） | 中 | 批次 0B / 批次 3 | §5.3 |
| **P0-3** | P0 | `[Core-必做]` | 功能缺陷（崩溃） | `CaptureScreen.ScheduledNotificationSheet`（MD3E 55–59 分越界，可独立 Hotfix） | 低 | 批次 0-Hotfix | §5.4 |
| **P0-4** | P0 | `[Core-必做]` | 状态与缓存（缺陷） | `BrandIconResolver` + 全量 10 处图标消费方 | 低 | 批次 0B | §5.5 |
| **P0-5** | P0 | `[Core-必做]` | 线程与 IO | `MiuixHomeScreen`（4 处 `runBlocking` + `initialOrder`/`initialGroup` 同步直传） | 中 | 批次 1 | §5.6 |
| **P0-6** | P0 | `[Core-必做]` | 状态 / 动画 / 绘制 | `MiuixPageUtils.MiuixPageBackdropBox` / `MiuixModalScrim` / `OnboardingScreen` | 中 | 批次 3 | §5.7 |
| **P1-1** | P1 | `[Core-必做]` | 状态与动画 | `MiuixTopBarBackButton`（`snapshotFlow` + `Animatable` 消除组合期目标读取，保留原弹簧 `spring(1f, 900f)`） | 中 | 批次 3 | §6.1.1 |
| **P1-2** | P1 | `[Core-必做]` | 状态与布局 | `SettingsAbout.MiuixAboutPage`（抽 `AboutSmallTopBar` + `Column.heightIn`） | 中 | 批次 3 | §6.1.2 |
| **P1-3** | P1 | `[Core-必做]` | 状态与快照 | `MiuixCaptureScreen`（同时替换 `:261` 与 `:604` 重复 `filter`） | 低 | 批次 2-A | §6.1.3 |
| **P1-4** | P1 | `[Core-必做]` | 状态与快照 | `SettingsNotificationApps`（`remember(filteredApps, enabledApps)` 分区缓存） | 低 | 批次 2-E | §6.1.4 |
| **P1-5** | P1 | `[Core-必做]` | 状态与快照 | `BrandFeatureRulesPage`（品牌特征词 `Map` 缓存） | 低 | 批次 2-E | §6.1.5 |
| **P1-6** | P1 | `[Core-必做]` | 布局与测量 | `IosLiquidGlassNavigationBar`（`onSizeChanged` 反向写改自定义 `Layout`） | 中 | 批次 3 | §6.2.1 |
| **P1-7** | P1 | `[Core-必做]` | 布局与测量 | `MiuixGroupDetailScreen`（顶栏）与 `MiuixCaptureScreen`（底部悬浮 `GlassFloatingToolbar`） | 中 | 批次 3 | §6.2.2 |
| **P1-8** | P1 | `[Core-必做]` | 布局与测量 | `HomeScreen`（`cardWidthMeasured`）与 `MainActivity`（`homeLaidOut`） | 中 | 批次 2-B | §6.2.3 |
| **P1-9** | P1 | `[Core-必做]` | 布局与测量 | `GroupDetailScreen` / `MiuixGroupDetailScreen` / `Md3e/MiuixOrderDetailContent` `BoxWithConstraints` | 低 | 批次 2-C | §6.2.4 |
| **P1-10** | P1 | `[Core-必做]` / `[Hygiene]` | Lazy 布局 | 全仓 8 文件 Lazy 动态项 `contentType`/`key`（Core）；静态单条 `item` `key`（Hygiene） | 低 | 批次 2-A / 2-C / 2-E | §6.3.1 |
| **P1-11** | P1 | `[Core-必做]` | Lazy 布局 | `CaptureScreen`（先抽 `:254-258` 多选栏）与 `MiuixCaptureScreen` `isSelectedProvider` | 低 | 批次 2-A | §6.3.2 |
| **P1-12** | P1 | `[Core-必做]` / `[Hygiene]` | Lazy / 分配 | `ui/component/OrderDetailPresentation.formatOrderTime`（Core）；卡片 `CompositionLocal` 上提（Hygiene） | 低 | 批次 2-A / 2-C | §6.3.3 |
| **P1-13** | P1 | `[Core-必做]` | 动画与转场 | `OrderQuickViewActivity` / `IdentityChooserActivity` / `HomeScreen` / `MiuixHomeScreen`（仅 `:1651`） / `OnboardingScreen` / `MiuixGroupDetailScreen` | 低～中 | 批次 2-B / 2-C | §6.4.1 |
| **P1-14** | P1 | `[Core-必做]` | 动画与转场 | 预测返回、顶栏滚动背景、TabRow、`UpdateDialog` 与 `SettingsAbout` 轮询节流 | 中 | 批次 2-F / 批次 3 | §6.4.2 |
| **P1-15** | P1 | `[Core-必做]` | 效果与线程 | `OrderDetailHost` / `Md3e/MiuixOrderDetailContent`（延迟诊断报告 + `brandFeatureLabel`） | 低 | 批次 1 | §6.5.1 |
| **P1-16** | P1 | `[Core-必做]` | 效果与线程 | `CaptureScreen` / `MiuixCaptureScreen` / `OrderQuickViewActivity`（二维码后台化 + LRU 直读） | 低 | 批次 1 | §6.5.2 |
| **P1-17** | P1 | `[Core-必做]` | 效果与线程 | 详情/组详情图标与尺寸、大图、赞助页（含 `:135` 手势线）、隐私文档静默预热、规则中心、通知应用、NPU/Keystore IO | 低～中 | 批次 1 | §6.5.3 |
| **P1-18** | P1 | `[Core-必做]` | 效果与生命周期 | `ScheduledNotificationReceiver` extra + `CaptureScreen` 屏幕级单接收器 | 中 | 批次 2-D | §6.5.4 |
| **P1-19** | P1 | `[Core-必做]` | 图形与绘制 | `InnerShadow` / `InteractiveHighlight` / `MiuixCardMorph` / `OobeGlowBackground` | 低～中 | 批次 2-G | §6.6.1 |
| **P1-20** | P1 | `[Core-必做]` | 图形与绘制 | `OcrDebugComponents`（去嵌套 `Canvas` + 缓存）与 `SettingsPromptEditor`（`150ms` 防抖 + `ON_PAUSE` flush） | 低 | 批次 2-H | §6.6.2 |
| **P1-21** | P1 | `[Core-必做]` | 自定义 Modifier | `CaptureScreen.verticalScrollbar` 迁 `Modifier.Node` | 低 | 批次 2-A | §6.7.1 |
| **P2-1** | P2 | `[Core-必做]` | 效果与生命周期 | 5 处后台轮询补 `repeatOnLifecycle(STARTED)` + 回前台立即刷新 | 低 | 批次 2-F | §7.1 |
| **P2-2** | P2 | `[Hygiene-伴随/按需]` | 效果与生命周期 | 10 处纯同步 `LaunchedEffect` / 空 `DisposableEffect` 迁 `SideEffect(keys)` 与合并 | 低 | 批次 2 伴随 | §7.2 |
| **P2-3** | P2 | `[Hygiene-伴随/按需]` | 状态与快照 | 4 文件高频滚动/动画 `derivedStateOf` 迁 `computedStateOf` | 低 | 批次 2 伴随 | §7.3 |
| **P2-4** | P2 | `[Hygiene-伴随/按需]` | 生命周期清理 | `MiuixVisualEffectsPolicy` 死监听、空 `REFRESH_ORDERS` 广播、下拉关闭态坐标监听 | 低 | 批次 2 伴随 | §7.4 |
| **P2-5** | P2 | `[Hygiene-伴随/按需]` | 状态与缓存 | `Theme.kt` 双套 ColorScheme `remember` 缓存 | 低 | 批次 2-G | §7.5 |
| **P2-6** | P2 | `[Hygiene-伴随/按需]` | 局部绘制/IO | `IosLiquidGlassNavigationBar` 空 `InnerShadow`、`StorageCleanupRow` 背景、隐私 `Regex`、`SettingsScreenshot` Shizuku IO | 低 | 批次 2 伴随 | §7.6 |
| **P2-7** | P2 | `[Core-必做]` | Widget | `OrderWidgetBrandIcons` 64px 缓存 + `OrderWidgetActions/Updates` generation 去重 | 低～中 | 批次 4 | §7.7 |
| **PP-1..14** | P-Profile | `Profile 门禁` | 灰区待测（14 项） | 组订单 Flow、三路 Room Flow、关于页 blur、OOBE RenderEffect/大图、DampedDrag、TimePicker、Lens、VisualEffectsPolicy、主题色 Path、通用 sections、`UpdateHelper` StateFlow、`HyperNoteApp` NPU 冷启动、`MiuixHomeScreen` 底栏测量链、`StackedScreenshotCard` 模糊复用 | Profile 后定 | 批次 4 | §8.1–§8.14 |

---

## 5. P0 专项详解（功能缺陷与重度阻塞，静态可证立即修）

### 5.1 P0-0：`AppLogger` 常驻 `logcat` 管道逐行 `stat` 与强 `flush()` 治理（批次 0B 前置必做；0A 只加 BuildConfig 日志开关）

- **主锚点**：`HyperNoteApp.onCreate`（`HyperNoteApp.kt:23`）、`AppLogger.startLogcatCapture` / `extractLogTag`（`helper/AppLogger.kt:94-163`）
- **根因**：应用启动即拉起常驻 `logcat -v time` 子进程，每读一行日志就执行 `appWriter.flush()`（以及命中识别/更新 tag 时再 `flush()` 对应 writer）、`extractLogTag()` 内部 `line.split(" ")` 字符串数组分配，且每行均调用 `File(dir, "app.log").length()` 触发磁盘 `stat` 系统调用。在高频 UI 交互、滚动与 Benchmark 压测期间持续产生无谓 CPU、GC 与磁盘 IO 噪声，直接污染 Perfetto 基线。
- **V4 改法**：
  1. 用内存字节累加器 `appLogBytes` 替代每行 `File(dir, "app.log").length()`（启动打开文件时初始化一次 `length()`，写行累加字节数，仅超过 `MAX_APP_LOG_SIZE` 6MB 时触发截断并归零）。
  2. 移除 `appWriter.flush()` / `recogWriter.flush()` / `updateWriter.flush()` 的逐行强刷，依赖 `BufferedWriter(..., 8192)` 缓冲，仅在周期性间隔（如 2–5 秒）、应用退后台（`onActivityStopped` 计数归零）及未捕获异常/进程终止时统一 `flush()`。
  3. `extractLogTag()` 改为基于字符索引的扫描提取，消除每行 `line.split(" ")` 临时 `List` 分配。
  4. 通过 `BuildConfig` 开关在 `benchmark` buildType 停用 `logcat` 捕获进程，确保 Macrobenchmark 与 Perfetto 采集零日志管道噪声。
- **验收**：Perfetto 采集期间无常驻 `logcat` 写盘/逐行 `stat` 干扰；正常 Release/Debug 退后台及崩溃时日志落盘完整不丢。

### 5.2 P0-1：手动导入图片与 OCR / 在线识别链路主线程阻塞与内存峰值

- **主锚点**：`AddOrderBottomSheet`（`ui/component/AddOrderBottomSheet.kt:156-205` Miuix `GlassBottomSheet`、`:373-427` MD3E `Md3eAddOrderBottomSheet`）、`RecognitionRouter.recognizeImage` / `offlineRecognizeImage`（`RecognitionRouter.kt:40-47, 57, 104, 108, 265-346`）、`TextRecognitionHelper`（`:39, 55-92`）、`PaddleOcrHelper`（`:178-267, 271-316`）、`OnlineRecognitionClient.recognizeImage` / `toImageDataUrl`（`:46-54, 183, 723-741`）
- **根因**：
  1. `AddOrderBottomSheet` 两条 UI 路径均在 `rememberCoroutineScope().launch`（Main）内同步执行元数据解析、全尺寸解码、`RecognitionRouter.recognizeImage` 与 `ScreenshotStorage.saveBitmap`，且临时 `originalBitmap` 未在 `finally` 调用 `recycle()`（与 `ScreenCaptureService.kt:440`、`ShareRecognitionService.kt:192` 不一致）。
  2. `RecognitionRouter` / `TextRecognitionHelper` / `PaddleOcrHelper` 全程仅用 `Mutex` 不切调度器（仅 ML Kit 条码扫描在 `RecognitionRouter.kt:405-407`、`TextRecognitionHelper.kt:87-89` 显式切 `Dispatchers.Main`）。识屏、分享、文本选择三路服务已在 `Dispatchers.IO` 调用，唯独手动导入从 Main 调用导致模型初始化与离线推理直接卡死主线程。
  3. **仅在手动导入走在线识别分支时**，`OnlineRecognitionClient.kt:46-54` 的 `bitmap.toImageDataUrl()`（`723-741` 缩放+JPEG+Base64）在 `request()` 的 `withContext(Dispatchers.IO)`（`:183`）之前于主线程执行；`RecognitionRouter.kt:104` 降级分支 `diagnosticSecrets` 与 `:45-47` `BrandFeatureRecognition.apply` 也在调用线程执行。
- **V4 改法**：
  1. `AddOrderBottomSheet` 两条路径：元数据解析、Bitmap 解码与 `ScreenshotStorage.saveBitmap` 全部放入 `withContext(Dispatchers.IO)`，并在 `try/finally` 中对临时 `originalBitmap` 调用 `recycle()`；Compose 状态赋值、Toast 与导航回 Main。
  2. `RecognitionRouter.recognizeImage` 顶层 CPU 密集段统一 `withContext(Dispatchers.Default)`（保留条码扫描内部既有的 `withContext(Dispatchers.Main)`）；`OnlineRecognitionClient.recognizeImage` 将 `toImageDataUrl()` 移入 `withContext(Dispatchers.Default)` 或 `IO`。
- **行为不变量与验收**：不改变识别后端优先级、结果顺序、去重、字段映射与保存路径；导入 4000×3000 图片时 Perfetto 主线程无 `> 50ms` 长任务，native 内存回落正常；**4 种触发方式 × 在线/离线 × MD3E/Miuix 全部回归**。

### 5.3 P0-2：存储圆柱跨段拖动断触 Bug、逐帧重算与布局反向写（分两步实施）

- **主锚点**：`SettingsStorage` 存储圆柱组件与 `calculateCylinderGeometry`（`ui/screen/settings/SettingsStorage.kt:620-678, 693-765, 779-885, 929-930, 950-973, 1046-1098`）
- **根因**：
  1. **Step 1（持续性功能缺陷）**：`:699` `pointerInput(items, geometry, selectedItemId, isLoading)` 包含 `selectedItemId` 与填充动画窗口内逐帧变化的 `geometry`，拖动切换分段写 `selectedItemId` 时会取消手势协程导致**跨段拖动断触**；另 `:755` `onSelectItem(currentId)` 位于 `if (hitId != null && hitId != currentId)` 之外（同值重复写入，属代码卫生清理）。
  2. **Step 2（填充动画窗口重组与布局反向写）**：`:625-662` `fillProgress` 组合期解包并作为 `remember` key 在填充动画期间逐帧重算几何；`:664-678, 952` `itemAlphas` 组合期读 `.value`；`:620-622, 693-694, 967-973` `onSizeChanged` 写 `chartSize` 构成 Layout→Composition 反向写 + 外层 `Box` 与 6 个图例圆点挂 `onGloballyPositioned` 滚动每帧触发；`:779-885` Draw 内反复建 `Path`/Brush/颜色 List。
- **V4 两步改法**：
  - **Step 1（批次 0B 立即修）**：`pointerInput(isLoading)`（或 `Unit`），用 `rememberUpdatedState` 持有 `items`/`selectedItemId`/`onSelectItem`/最新几何访问器；把 `:755` `onSelectItem(currentId)` 移入 `if (hitId != null && hitId != currentId)`（首次进入 `VERTICAL` 时同步一次 `currentId`）。
  - **Step 2（批次 3 独立专项）**：将 `calculateCylinderGeometry` 拆为纯静态 `CylinderStaticLayout`（仅随 `items`/`size`/`density` 变化）+ 纯函数 `computeSegmentBounds(staticLayout, fillProgress)` 与 `hitTestSegment(staticLayout, fillProgress, y)`（**保证绘制与手势命中 100% 同源且可按需现算**）；`fillProgressState = animateFloatAsState(...)` 不 `by` 解包，仅在 Draw 与手势回调中读 `.value`；图例行 `:952` 改 `.graphicsLayer { alpha = itemAlphaStates[index].value }`；Canvas 改 `drawWithCache` 复用 `Path`（`rewind()`）与不透明渐变 Brush（`drawPath/drawOval` 传 `alpha = alpha`，SrcOver 数学等价）；用自定义 `Layout`/`Modifier.layout` 替换 `chartSize` 反向写，图例圆点改 `onPlaced` 计算相对 `Box` 坐标。
- **验收**：Step 1 从首段按住拖到末段不断触；**Step 2 实施前必须使用固定测试数据做命中边界数值校验与真机逐帧截图比对**，确保命中区域、升起曲线与引导线完全一致且填充窗口零逐帧重组。

### 5.4 P0-3：MD3E 定时通知弹窗 55–59 分打开即崩（可独立单点 Hotfix 先行合入）

- **主锚点**：`ScheduledNotificationSheet`（`ui/screen/CaptureScreen.kt:2158-2161`，调用点 `:1692, 2062`）
- **根因**：函数体顶部直接构造 `rememberTimePickerState(initialHour = HOUR_OF_DAY, initialMinute = MINUTE + 5)`。`material3:1.5.0-alpha22` 的 `TimePickerStateImpl` 强制 `require(initialMinute in 0..59)`，导致每小时 **55–59 分打开定时弹窗瞬间即抛 `IllegalArgumentException`**（无需点开「自定义时间」）。Miuix 路径 `MiuixScheduledNotificationSheet.kt:63-64` 用 `mutableIntStateOf` 存当前时分、无 `+5`，不受影响。
- **V4 改法**：改为 `Calendar.getInstance().apply { add(Calendar.MINUTE, 5) }` 后再取 `HOUR_OF_DAY` 与 `MINUTE`（自动跨小时及 23:55→00:00 跨日进位）。
- **验收**：系统时间设为 14:55–14:59 及 23:55–23:59 打开 MD3E 定时弹窗均正常且默认值为当前时间 +5 分钟；Miuix 定时弹窗回归确认无变化。

### 5.5 P0-4：`BrandIconResolver` 自定义图标缓存不失效（功能缺陷 + 零闪烁兜底）

- **主锚点**：`BrandIconResolver`（`BrandIconResolver.kt:33, 48-58, 82-126, 145-156`）及 **全量 10 处消费方**：
  - 订单/组详情 4 处：`Md3eOrderDetailContent.kt:254`、`MiuixOrderDetailContent.kt:214`、`GroupDetailScreen.kt:385, 452`、`MiuixGroupDetailScreen.kt:1115, 1188`
  - 主列表与二维码弹层 6 处：`CaptureScreen.kt:1188-1193, 1372-1381, 1824-1830`、`MiuixCaptureScreen.kt:1015-1019, 1191-1201, 1529-1538`
- **根因**：缓存 key 仅 `"custom_${brandName}"`，`saveCustomIcon`/`deleteCustomIcon`/`saveCustomMappings` 均不清理 `bitmapCache`（仅内存压力时由 `FairMemoryManager.kt:213` 清理）；消费方以 `remember(brandName)` 或带 `if (bmp != null)` / `delay(200)` 方式加载，既无法感知修改，删除自定义图标后也无法回退内置图标。
- **V4 改法（含防闪与 `null` 回退兜底）**：
  1. 在 `BrandIconResolver` 维护单调递增 `val iconRevision: StateFlow<Int>`（内部 `MutableStateFlow(0)`）；`saveCustomIcon` / `deleteCustomIcon` / `saveCustomMappings` 时定点/全量 evict 缓存并递增 `iconRevision`。
  2. 提供内存 `LruCache` 同步 `peekCustomIconBitmap(brandName): ImageBitmap?` 作为 UI 状态初始值，并在应用/页面启动后后台静默预热常用品牌图标，确保**缓存命中时第 0 帧直出自定义图标，不闪默认图标**。
  3. 全部 10 处消费方订阅 `iconRevision`，按 `(brandName, iconRevision)` 后台加载，且**加载结果必须无条件覆盖状态（含返回 `null` 或组卡命中自定义 `iconResName` 时置为 `null` 以回退内置图标）**，彻底移除旧 `if (bmp != null)` 残留与 `delay(200)`。
- **验收**：新增、替换、删除同品牌自定义图标后，主列表、二维码弹层、订单详情、组详情立即生效且删除后准确回退内置图标；已缓存图标滚动/打开第 0 帧零闪烁。

### 5.6 P0-5：Miuix 详情页 4 处 `runBlocking` 阻塞主线程（含 0 帧直出兜底）

- **主锚点**：`MiuixHomeScreen`（`ui/screen/miuix/MiuixHomeScreen.kt:812, 965, 972, 1003, 1020-1022, 1025-1029`）
- **根因**：组合期同步 `runBlocking` 查询订单/订单组（`:812, 1003`），点击完成按钮时 `runBlocking` 同步写 1–2 次 DAO 后调 `onMarkAllCompletedDone()`（`:1020-1029`），直接阻塞主线程。
- **V4 改法（含零空白兜底）**：
  1. **常规跳转与分栏展开第 0 帧直出**：在路由分发处（`MiuixHomeScreen.kt:965, 972`）从 `OrderViewModel` 内存流按 ID 同步查找并传入已有的 `initialOrder` / `initialGroup` 参数，第 0 帧零空白直出，不新增 Loading/占位。
  2. **冷恢复边界**：仅进程冷恢复导致内存流未命中时，走 `produceState` + `withContext(Dispatchers.IO)` 异步查询，保留 `null` 不渲染分支（风险栏注明：极端进程冷恢复瞬间存在 1 帧极短异步加载窗口，属预期可接受边界）。
  3. **完成写入取消保护**：完成写入迁移至 `viewModelScope.launch(Dispatchers.IO)`（或 `withContext(NonCancellable + Dispatchers.IO)`），防止用户快速返回取消页面协程导致双 DAO 只写一半；全部写入完成后回 Main 回调 `onMarkAllCompletedDone()`，严格保持「写完再关闭详情」时序。
- **验收**：点击完成无主线程阻塞，快速返回不丢写；常规跳转详情第 0 帧无空白闪烁，关闭顺序与改前完全一致。

### 5.7 P0-6：Miuix 弹层模糊进度逐帧重启 Effect 与整页重组

- **主锚点**：`MiuixPageBackdropBox`、`MiuixModalScrim`、`miuixBottomSheetBlurTracker`（`ui/miuix/MiuixPageUtils.kt:168-192, 389-461`）、`OnboardingScreen`（`:1134-1146`）、`MainActivity.kt:767`
- **字节码实证与根因**：
  - `BlurState.progress.floatValue` 与 `animatedProgress.value` 在父级组合期读取，拖拽期间 `LaunchedEffect(rawProgress)` 每像素重启协程，驱动宿主 `MiuixPageBackdropBox` 与 `MiuixModalScrim` 逐帧重组（`content` 子树实例不变时可跳过）。
  - `miuix-blur-android-0.9.5-rc01.aar` 字节码证实 `DrawBackdropNode` 在 Draw 阶段执行 `observeEffects()`，状态变化仅 `invalidateDraw()`，不触发 Composition。
  - `MiuixModalScrim` 内部 `:441` 参数式 `.graphicsLayer(alpha = edgeFade)` 与 `:447, 456` `.background(Color...copy(alpha = ...))` 亦在组合期读取进度。
- **V4 改法**：
  1. 拆出独立 Scrim 子组件，父级 `MiuixPageBackdropBox` 不订阅逐帧进度，`content()` 与 Scrim 保持兄弟节点（严守不递归渲染红线）。
  2. 用单个长期 `LaunchedEffect(Unit) { snapshotFlow { BlurState.progress.floatValue }.collectLatest { ... } }` 驱动 `Animatable`：拖拽期间 `snapTo` 保持 1:1 跟手，归零时保持原 120–200ms 退出动画。
  3. 仅向 `MiuixModalScrim` 传递 `progress: () -> Float`；顶部用 **`val visible by remember(progress) { computedStateOf { progress() > 0.003f } }`** 门控挂载（仅跨越 `0.003f` 布尔跃迁时重组，无弹层时不挂载 `drawBackdrop`）。
  4. Scrim 内部全部进度消费下沉 Draw 期：`drawBackdrop` 的 `effects` 内读 `progress()`，`:441` 改 lambda `.graphicsLayer { alpha = ... }`，`:447, 456` 改 `.drawBehind { drawRect(...) }`。`OnboardingScreen.kt:1134-1146` 同步改造。**保持现有 `miuixBottomSheetBlurTracker()` / `MainActivity.kt:767` 的归零机制不变，不新增重复调用**。
- **验收**：弹层拖拽 1:1 跟手、退出 120–200ms 视觉一致；Perfetto / Layout Inspector 证实拖拽期间页面 `content()` 与 Scrim 零逐帧重组。

---

## 6. P1 专项详解（按 `/jetpack-compose-performance` 7 大维度组织）

### 6.1 维度一：状态、快照与稳定性（State, Snapshots & Stability）

#### 6.1.1 P1-1 `[Core-必做]`：`MiuixTopBarBackButton` 3 处组合期读取导致滚动逐帧重组（Rev 4.2 重写修法）
- **主锚点**：`MiuixTopBarBackButton`（`MiuixTopBarBackButton.kt:88-103, 117, 120-129, 150, 154-158`）
- **根因**：`targetGlassProgress`（`:88-96`）、`glassProgress`/`glassScale`（`:98-103`）与 `if (glassProgress > 0.005f)`（`:150`）三处均在组合期读取，滚动收起区间 `0.18–0.52` 内按钮每帧重组。`:120-129` 的 `textureBlur` 半径为常量 `12f`（无 lambda 重载），不需修改。
- **Rev 4.1 修法的缺陷（已废弃）**：保留 `animateFloatAsState` 时 `targetValue` 必须在组合期传入；`targetGlassProgress` 在滚动期间连续变化，换成 `computedStateOf` 仍每帧失效，**只消除了 `glassScale` 与布尔门控两处小头，主导的 target 组合读仍在**。
- **V4.2 改法（0 组合期读取 + 原弹簧手感）**：
  ```kotlin
  // initialGlassTarget = 首帧按当前 collapseProgress/alwaysShowGlass 计算出的目标值
  val glassProgress = remember { Animatable(initialGlassTarget) }
  val alwaysShowGlassState = rememberUpdatedState(alwaysShowGlass)
  LaunchedEffect(Unit) {
      snapshotFlow { computeGlassTarget(collapseProgress(), alwaysShowGlassState.value) }
          .collect { target ->
              launch { glassProgress.animateTo(target, spring(dampingRatio = 1f, stiffness = 900f)) }
          }
  }
  val showGlass by remember { computedStateOf { glassProgress.value > 0.005f } }
  ```
  1. **目标值在组合外计算**：`snapshotFlow` 内读 `collapseProgress()`，组合期零读取；`glassProgress` 只在 `graphicsLayer {}` / `dropShadow {}` 与布尔门控处消费。
  2. **手感等价性**：Compose 1.13 的 `animateFloatAsState` 内部即 `AnimateAsState`（`Animatable` + `Job`，新目标 `job.cancel()` 后重新 `launch`），`Animatable.animateTo` 默认以当前 `velocity` 为初速续跑 —— 上述写法与原生弹簧逐帧等价；无需手写 `collectLatest` 驱动动画。
  3. **初值防回归**：`Animatable` 初值必须取**首帧计算出的目标值**，避免“恢复到已收起页面时多出 0→1 淡入”。
  4. `:103` 的 `glassScale` 局部变量删除，`:117` `dropShadow {}` 与 `:154-158` `graphicsLayer {}` 内直接读 `glassProgress.value` 并内联 `0.86f + 0.14f * p`；`:150` 用 `showGlass` 布尔门控（只在跨越 `0.005f` 时重组挂载）。
  5. **快照源防陈旧**：`alwaysShowGlass` 用 `rememberUpdatedState` 包一层；`collapseProgress` 直接放入 `snapshotFlow` 读取（若其 lambda 实例可变，同样先 `rememberUpdatedState` 再读），避免 `LaunchedEffect` 重启或读到旧值。
- **备选（仅当评审要求最小改动时）**：把 `animateFloatAsState` 整体下沉到只负责目标值的 `GlassButtonProgress` 子组件——重组范围缩小到该子组件，但**仍是逐帧重组**，不满足“0 重组”验收，只能作过渡。
- **验收**：滚动 0.18–0.52 区间该按钮 recomposition 计数为 0（仅 `0.005f` 阈值跨越一次）；真机逐帧录屏比对玻璃底座出现/消失与改前一致；恢复已收起页面无 0→1 淡入。

#### 6.1.2 P1-2 `[Core-必做]`：`SettingsAbout` `MiuixAboutPage` 每像素重组与 `aboutContentHeightPx` 反向写
- **主锚点**：`MiuixAboutPage`（`ui/screen/settings/SettingsAbout.kt:468-485, 514-540, 556-581, 668-775, 896`）
- **根因**：连续滚动进度经 `by derivedStateOf` 解包并在组合期用于 `:896` `.clickable(enabled = versionFadeProgress < 0.95f)` 与窄屏 `SmallTopAppBar` `:514-540` `titleColor`，导致滚动 0–176dp 每像素重组整页（含 `Scaffold`、`LazyColumn`、`AndroidView`）；`:668-775` 用 `aboutContentHeightPx` 反向写算 `headerCollapseReserve`。注意实测 `SmallTopAppBar` 仅接收 `title: String` + `titleColor: Color`（无 composable `title` 槽位，整栏套 `graphicsLayer` 会连返回按钮一起淡出）。
- **V4 改法**：
  1. 将窄屏 `SmallTopAppBar` 抽离为独立微型子组件 `AboutSmallTopBar(scrollProgressProvider: () -> Float, ...)`，把滚动 0–176dp 的颜色重组严格隔离在该微型顶栏内，外层 `MiuixAboutPage` 零重组；
  2. 其余连续进度保持 `State<Float>`/`() -> Float` 仅在 Draw 期读取；`:482, 484, 896` 可点击阈值改 `computedStateOf` 离散布尔；
  3. 对 `aboutContent` 的 `Column` 加 `.heightIn(min = (maxHeight + headerCollapseDistance + 1.dp - listTopPadding - listBottomPadding - logoSpacerHeight).coerceAtLeast(0.dp))`（符合 `Miuix-ui-guidelines.md` 第 17 条），彻底移除 `aboutContentHeightPx` 反向写与 `headerCollapseReserve` item。

#### 6.1.3 P1-3 `[Core-必做]`：`MiuixCaptureScreen` 待取列表两处重复 `filter` 破坏 `O(1)` 引用短路
- **主锚点**：`MiuixCaptureScreen`（`ui/screen/miuix/MiuixCaptureScreen.kt:260-264, 270-272, 604`）
- **根因**：`:261` 与 `:604` 两处对 `filteredIncompleteOrders` 重复执行 `.filter { it.groupId == null }`，每次重组造出新 `ArrayList` 实例，迫使下游 `remember(currentSelectableOrders)` 无法命中 `AbstractList.equals` 首行 `o === this` 的 `O(1)` 指针短路，退化为 `O(N)` 结构比较。
- **V4 改法**：用 `val standaloneIncompleteOrders = remember(filteredIncompleteOrders) { filteredIncompleteOrders.filter { it.groupId == null } }` 统一缓存，**同时替换 `:261` 与 `:604` 两处**共享同一列表引用。

#### 6.1.4 P1-4 `[Core-必做]`：`SettingsNotificationApps` 未 `remember` 重复分区过滤
- **主锚点**：`SettingsNotificationApps`（`ui/screen/settings/SettingsNotificationApps.kt:160-161, 256-257`）
- **V4 改法**：按真实依赖做 `remember` 分区缓存——主列表使用 `remember(filteredApps, resolvedState.enabledApps) { filteredApps.partition { (pkg, _) -> resolvedState.enabledApps[pkg] == true } }`，搜索浮层使用 `remember(filtered, state.enabledApps) { filtered.partition { (pkg, _) -> state.enabledApps[pkg] == true } }`，标题计数与列表复用同一份过滤结果。

#### 6.1.5 P1-5 `[Core-必做]`：`BrandFeatureRulesPage` 每 item 线性 `firstOrNull` 与重复 `normalize`
- **主锚点**：`BrandFeatureRulesPage`（`BrandFeatureRulesPage.kt:155-158`）
- **V4 改法**：在列表父级 `remember(pack.brandFeatures)` 预构建 `Map<String, BrandFeatureRule>`，item 内 `O(1)` 查找。

---

### 6.2 维度二：布局与测量优化（Layouts & Measurement）

#### 6.2.1 P1-6 `[Core-必做]`：`IosLiquidGlassNavigationBar` `onSizeChanged` Layout→Composition 反向写
- **主锚点**：`IosLiquidGlassNavigationBar`（`IosLiquidGlassNavigationBar.kt:520-524, 615-616, 691`）
- **根因**：`onSizeChanged` 写入 `totalWidthPx`/`tabWidthPx` 并在 `:615-616, 691` 组合期读取，`trailingAction` 动画期间 `Row` 宽度每帧变化导致整栏逐帧反向写重组（仅移走 `horizontalPadding` 无法根治）。
- **V4 改法**：使用自定义 `Layout` / `Modifier.layout` 在布局测量阶段直接按容器宽度计算指示胶囊宽度、偏移与内部镜像 Row 布局，彻底移除 `tabWidthPx`/`totalWidthPx` 的组合期读取。

#### 6.2.2 P1-7 `[Core-必做]`：`MiuixGroupDetailScreen` 顶栏与 `MiuixCaptureScreen` 底部悬浮工具栏 `onSizeChanged` 反向写
- **主锚点与区分改法**：
  1. `MiuixGroupDetailScreen`（`:163, 182-184, 218-222` `expandedTopBarHeightPx`）：属顶栏高度，改由 `Scaffold` 的 `innerPadding` 或自定义 `Modifier.layout` 在布局期消费。
  2. `MiuixCaptureScreen`（`:287-298, 871-876` `homeToolbarHeightPx`）：实为外层 `Box` 内的**底部悬浮 `GlassFloatingToolbar`**（`Scaffold` 兄弟覆盖层，`innerPadding` 不含其高度），**不可用 `Scaffold` `innerPadding` 替代**；改为在外层用自定义 `Layout` 或 `Modifier.layout` 在布局期避让其高度，消除组合期反向写。

#### 6.2.3 P1-8 `[Core-必做]`：`HomeScreen` 与 `MainActivity` 的 `onGloballyPositioned` 坐标监听
- **主锚点与区分改法**：
  1. `HomeScreen`（`:814-817, 834-835` `cardWidthMeasured`）：组合期读、Layout 期写造成首帧右边界弹出跳动 → 用 `Modifier.layout` 测出 `placeable.width`/`height` 后直接 `placeRelative(x, y)`，彻底消除 `cardWidthMeasured` 状态。
  2. `MainActivity`（`:223, 257, 350-354` `homeLaidOut`）：不驱动 UI，仅用于首次就绪上报 → 去掉 `homeLaidOut` `MutableState`，在 `onPlaced`/`onSizeChanged` 中用普通 `Boolean` 标记首次有效尺寸时直接 `coroutineScope.launch { withFrameNanos {}; withFrameNanos {}; OobeHomeReadiness.markReady() }`。

#### 6.2.4 P1-9 `[Core-必做]`：Lazy item 内 `BoxWithConstraints` 子组合消除
- **主锚点**：`GroupDetailScreen.kt:342`、`MiuixGroupDetailScreen.kt:461, 1081`、`Md3eOrderDetailContent.kt:495`、`MiuixOrderDetailContent.kt:421`
- **V4 改法**：结合已知图片宽高比用普通 `Box` + `Modifier.aspectRatio` / `Modifier.layout` 替代，消除滚动/预取期 SubcomposeLayout 子组合开销，保持截图展示比例与边距不变。

---

### 6.3 维度三：Lazy 布局优化（Lazy Layouts）

#### 6.3.1 P1-10 `[Core-必做]` / `[Hygiene]`：全仓 Lazy 列表 `contentType` 与 `key` 补齐
- **`[Core-必做]`（动态长列表 `contentType` 与不稳定 `key`）**：
  - `CaptureScreen.kt:617, 629, 662, 674`（4 处补 `contentType`）；`:1058`（`MergeGroupDialog` `LazyVerticalGrid` 补 `key = { AVAILABLE_GROUP_ICONS[it].first }` 与 `contentType`，且 `:1060` 预映射资源 ID 消除 `getIdentifier`）
  - `MiuixCaptureScreen.kt:541, 606, 678, 739`（补 `contentType`）
  - `GroupDetailScreen.kt` / `MiuixGroupDetailScreen.kt` 订单项 `items`（补 `contentType`）
  - `SettingsNotificationApps.kt:273-285, 343-355, 439-458`（补 `contentType`）
  - `SimpleRuleCenterContent.kt:978`（不稳定 key `"$index-${iconPath}"` 改稳定唯一业务键 + `contentType`；持久唯一 ID 数据模型迁移另立任务）
  - `BrandFeatureRulesPage.kt:155-158`（补 `contentType`）、`NpuDownloadSheet.kt:183-195`（改稳定 `fileName` key + `contentType`）
- **`[Hygiene-伴随/按需]`（静态单条 `item` 补 `key`/`contentType`）**：`MiuixCaptureScreen.kt:657, 675, 736, 779`、`GroupDetailScreen.kt:179..272`、`MiuixGroupDetailScreen.kt:242..340`、`Md3eOrderDetailContent.kt:82-246`、`MiuixOrderDetailContent.kt:75-207` 静态单条 `item`，触及同文件时顺手补齐。

#### 6.3.2 P1-11 `[Core-必做]`：Lazy 多选模式 `selectedIds` / `selectedGroupIds` 状态读下沉隔离
- **主锚点**：`CaptureScreen.kt:254-258, 644, 675`、`MiuixCaptureScreen.kt:544, 595, 609, 647, 681, 728, 742, 771`
- **V4 改法（两步联动，缺一不可）**：
  1. **先抽离顶层多选栏**：将 `CaptureScreen.kt:254-258` 在屏幕顶层读取 `totalSelectedCount`/`isAllSelected` 的多选操作栏抽入独立子组件（否则仅改 `items` 仍会因顶层读取触发整屏重组）；
  2. **再下沉卡片读取**：底层保持 `Set`（`O(1)`），向 `OrderCard`/`OrderGroupCard`/`MiuixSelectableRow` 改为传递 `isSelectedProvider: () -> Boolean`，把读取下沉至卡片/勾选框叶节点（同步消除 Miuix 同块内重复调用两次 `isGroupSelected`/`isOrderSelected`）。

#### 6.3.3 P1-12 `[Core-必做]` / `[Hygiene]`：`SimpleDateFormat` 替换与 `CompositionLocal` 上提
- **`[Core-必做]` 日期格式化**：区分 `ui/component/OrderDetailPresentation.kt:135-137`（`formatOrderTime()` 每次重组新建 `SimpleDateFormat`）与列表卡片（`CaptureScreen.kt:1370, 1718, 1822`、`MiuixCaptureScreen.kt:1503` 已包 `remember(createdAt)`）。统一改为线程安全 `DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")`（minSdk 35 原生 `java.time`）时，**严禁静态绑死 `ZoneId` 或 `Locale`**，必须在格式化调用时显式传入当前 `ZoneId.systemDefault()` 与 `Locale.getDefault()`（即 `Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).format(formatter.withLocale(Locale.getDefault()))` 或按当前 locale 缓存），防止系统切换时区/语言后时间显示错乱。
- **`[Hygiene-伴随/按需]` Lazy item `CompositionLocal` 上提**：`CaptureScreen.kt:1351-1352, 1397-1398, 1802-1804`、`MiuixCaptureScreen.kt:1169-1171, 1179, 1501, 1508, 1519-1520`、`GroupDetailScreen.kt:331, 384, 451`、`MiuixGroupDetailScreen.kt:419-420, 1071, 1114, 1187, 1194` 在触及同文件时由父屏读取 `context`/`haptic`/`density`/`performHaptic` 并下传。

---

### 6.4 维度四：动画与转场（Animation & Shared Transitions）

#### 6.4.1 P1-13 `[Core-必做]`：核心动画值 Composition 提前解包改为 Layout/Draw 阶段读取
- **主锚点与改法**：
  1. `OrderQuickViewActivity`（`:259-269, 288, 307`）& `IdentityChooserActivity`（`:156-165, 186-190`）：参数式 `graphicsLayer(scaleX, scaleY, alpha)` 改 lambda `graphicsLayer { ... }`。
  2. `HomeScreen`：`:736-769` `directTopLevelTransitionProgress.value` 移入 lambda `graphicsLayer {}`；`:249-257, 1036` `compactNavigationRailOffset` 改 `Modifier.offset { IntOffset(...) }`；`:782-803` 快捷菜单 `animatedScrimAlpha`/`animatedCardAlpha`/`animatedCardScale` 拆独立子组件 + `computedStateOf { alpha > 0f }` + `drawBehind`/`graphicsLayer`；`:267-286` 4 个 Padding 动画延迟到 `Modifier.layout` 或隔离到 FAB/底栏子组件。
  3. `MiuixHomeScreen`：仅处理真正在组合期读 `.value` 的 `:1651` `quickActionPressScale`（`:1658` `quickActionRotation` 已证实为局部委托属性仅在 `graphicsLayer {}` Draw 期求值，**免改**）；`:1194-1208, 1795-1799, 1821-1832, 1968-1972, 2033-2046` `animatedFloatingBarOffsetX` 改 lambda `offset {}`，`animatedBottomBarBias`/`standaloneBias` 改自定义 `Modifier.layout` 消除每帧重建 `BiasAlignment`。
  4. `OnboardingScreen`（`:1546-1550, 1604`）：`.rotate(arrowRotation)` 改 `graphicsLayer { rotationZ = arrowRotationState.value }`。
  5. `MiuixGroupDetailScreen`（`:963-971`）：圆点指示器 `animateDpAsState` 抽独立 `IndicatorDot` 子组件并用 `Modifier.layout` 在测量期读取高度。

#### 6.4.2 P1-14 `[Core-必做]`：预测返回手势、顶栏滚动背景、TabRow 与更新进度隔离
- **预测返回（批次 3）**：`HomeScreen.kt:347-352, 984-988, 1435-1446`、`RulesScreen.kt:106-111, 193-204`、`SettingsScreen.kt:167-172, 209-225` — `backProgress`/`backSwipeEdge` 改 lambda provider 下传，位移/缩放/圆角裁切与边框绘入 `graphicsLayer {}` / `drawWithContent {}`。
- **顶栏滚动背景（批次 2-F）**：`CaptureScreen.kt:357-361, 371`、`SettingsScreen.kt:366-375` — `overlappedFraction` 的颜色 `lerp` 移入 `drawBehind { drawRect(...) }`，外层 `Surface` 设 `Color.Transparent`。
- **TabRow 隔离（批次 2-F）**：`MiuixCaptureScreen.kt:337-341, 373, 400` — `tabSurfaceAlpha` 仅下传至背景绘制层，**严禁给整个 TabRow 套 `graphicsLayer { alpha = ... }`**。
- **更新进度条与轮询协同（批次 2-F）**：`UpdateDialog.kt:81-90` 的 `animateFloatAsState` 拆至独立进度条叶节点（MD3E `:624` `LinearWavyProgressIndicator` 已支持 `progress = { ... }` lambda；Miuix `:358` 独立包叶节点），并配合 `SettingsAbout.kt:381-390` 轮询按百分比整数变化节流 + `repeatOnLifecycle(STARTED)`（`UpdateHelper.currentProgress` 迁 `MutableStateFlow` 见 **PP-11**）。

---

### 6.5 维度五：Effect、生命周期与线程调度（Effects, Lifecycle & Threading）

#### 6.5.1 P1-15 `[Core-必做]`：订单详情首帧冗余诊断工作与 JSON 重复解析
- **主锚点**：`OrderDetailHost`（`OrderDetailHost.kt:58-69, 108-120`）、`Md3eOrderDetailContent.kt:159`、`MiuixOrderDetailContent.kt:130`、`ui/component/OrderDetailPresentation.kt:22-25, 162, 181`
- **V4 改法**：`OrderDetailHost.kt:74-87` 已有 `ocrDebugEnabled` 门控，保持不动；将 `SecureApiKeyStore.exportApiKeys()` 与 `OrderDiagnosticReportFormatter.build` 延迟到点击「复制诊断报告」时在后台协程执行；应用版本等进程级不变信息只解析一次；`brandFeatureLabel(order)` 用 `remember(order.ocrDiagnosticData, order.takeoutCode, order.brandName)` 缓存或移入 `OrderDetailUiState`。

#### 6.5.2 P1-16 `[Core-必做]`：二维码首次生成后台化与防白框兜底
- **主锚点**：`CaptureScreen.generateQrCode`（`CaptureScreen.kt:906, 1321-1333`）、`MiuixCaptureScreen.kt:997-1005`、`OrderQuickViewActivity.kt:552-566`
- **V4 改法（零劣化兜底）**：
  1. 明确尺寸与格式：`OrderQuickViewActivity.kt:552-566` 已是 `200×200 + RGB_565`，**保持 200px 尺寸不变**，仅改用 `IntArray + setPixels` 与后台生成；`CaptureScreen`/`MiuixCaptureScreen` 共用的 `512×512` `generateQrCode` 改为 `RGB_565`（内存减半）。
  2. 生成逻辑切 `Dispatchers.Default` 并按 `(qrCodeData, size)` 建小容量内存 LRU 缓存。
  3. **防白框跳变**：UI 初始值同步 `peek` 内存 LRU（命中即第 0 帧直出），并在点击二维码入口触发弹窗动画前即启动后台预热，**不为列表全量订单预生成二维码**。

#### 6.5.3 P1-17 `[Core-必做]`：图片、图标、赞助页、隐私文档与 NPU/Keystore 主线程同步 IO 迁移
- **主锚点与改法**：
  1. **详情 & 组详情自定义图标与截图 Bounds**：`Md3eOrderDetailContent.kt:254-256, 278`、`MiuixOrderDetailContent.kt:214-216, 236`、`GroupDetailScreen.kt:123-126, 332-336, 385-387, 451-454`、`MiuixGroupDetailScreen.kt:164-167, 441-447, 1072-1076, 1115-1117, 1187-1190`、`FullScreenImageViewer.kt:82-86` — 自定义图标走后台 IO 按目标尺寸降采样并直接缓存 `ImageBitmap`（配合 P0-4 `peek` + `iconRevision`）；`decodeBounds` 按路径签名缓存，cache miss 后台预取。
  2. **赞助页**：`SettingsSponsor.kt:48-61` 改用 Coil 2 `AsyncImage(model = "file:///android_asset/sponsor/Alipay.jpg", ...)` 或 `produceState + withContext(IO)` 按显示宽度降采样；**顺带修复 `SettingsSponsor.kt:135`** MD3E `Column` `windowInsetsPadding(navigationBars)` 阻挡手势线沉浸，改为底部 `Spacer`。
  3. **隐私文档（零劣化兜底）**：`PrivacyConsentDialog.kt:61-62, 244-245` & `PrivacyConsent.kt:67-84` — **不等到 `show == true` 才读**，改为宿主挂载后 `LaunchedEffect(Unit)` 在 `Dispatchers.IO` 静默预热进程级缓存，确保 `documentAvailable` 即时准确且点开弹窗第 0 帧即有完整正文。
  4. **规则中心与通知应用图标**：`SimpleRuleCenterContent.kt:960, 965-969, 978-1004` 读映射、保存缩放与 item 224px 降采样全切 `Dispatchers.IO`（缓存独立）；`SettingsNotificationApps.kt:480, 489, 520, 533, 551-559` 后台解码并按 `packageName` 缓存缩略图。
  5. **NPU 与 Keystore 检测**：`SettingsRecognition.kt:241-244, 284, 365-370, 436` — `NpuDeviceQuery.query()`、`NpuSupport.detect(context)` 与 `keyStore.get(provider)` 全切 `withContext(Dispatchers.IO)`。

#### 6.5.4 P1-18 `[Core-必做]`：MD3E 未完成卡片广播接收器集中化
- **主锚点**：`ScheduledNotificationReceiver.kt:27`、`CaptureScreen.kt:1622-1631, 2001-2010`
- **V4 改法**：**先**在 `ScheduledNotificationReceiver.kt:27` 发出的 `ACTION_SCHEDULED_NOTIFICATION_FIRED` 广播中补 `putExtra("request_code", requestCode)`（必要时附 `is_group`/`order_id`）；**再**将卡片级接收器上收为屏幕级单接收器，维护 `scheduledCodes: Set<Int>` 并向卡片下传 `isScheduledProvider: () -> Boolean`，定点更新不触发全列表重组。

---

### 6.6 维度六：图形与自定义绘制（Graphics & Custom Drawing）

#### 6.6.1 P1-19 `[Core-必做]`：高频绘制分配消除（零画质劣化）
- **`InnerShadow`（`InnerShadow.kt:100-150`）**：补 `shadow.alpha <= 0f` 早退；`GraphicsLayer` 延迟至首次实际绘制时创建；按尺寸/形状缓存 `Outline`；`clipPath.reset()` 改 `clipPath.rewind()`。
- **`InteractiveHighlight`（`InteractiveHighlight.kt:34-62`）**：按 `center`/`radius` 缓存 `Brush.radialGradient`，透明度改用 `drawRect(brush, alpha = 0.04f * progress, blendMode = BlendMode.Plus)`。
- **`MiuixCardMorph`（`MiuixCardMorph.kt:981-989, 1132-1155`）**：复用 `Path`（`rewind()`）与 `RoundRect`；`coverProgressProvider` 消除 `dropWhile().drop(1)` 中间列表分配。**移除跨 `drawWithContent` 与 `graphicsLayer` 同帧合并假设**（两者无顺序契约），且**严禁合并三处 `morphFrame()`**（`:1137, 1206, 1242` 参数语义不同）。
- **`OobeGlowBackground`（`OobeGlowBackground.kt:524-545`）**：`oobeCircularReveal` 复用 `Path`（`rewind()`）并按尺寸缓存最大半径，不每帧重算 4 次 `hypot()`。
- **`MiuixGroupDetailScreen` `StackedScreenshotCard`（`:1052`）**：`BlurEffect` 复用已移入 **PP-14**（动画期半径逐帧变化，精确相等几乎不命中、动画期无收益；有损量化被 §9 禁止，故不列入本批“必做”）。

#### 6.6.2 P1-20 `[Core-必做]`：OCR 标注覆盖层与 Prompt 编辑器绘制/测量缓存（防丢字兜底）
- **`OcrDebugComponents`（`OcrDebugComponents.kt:99-139`）**：移除装饰性嵌套 `Canvas`，在父 `Box`/`AsyncImage` 上直接用 `Modifier.drawWithCache` 缓存多边形 `Path`、`Stroke`、`TextStyle` 与 `TextLayoutResult`，顺带减少一个 LayoutNode。
- **`SettingsPromptEditor`（`SettingsPromptEditor.kt:71, 84, 140, 186-189`）**：合并 `:71` 与 `:140` 的 `logicalLineStarts` 并 `remember(text)`；`:186-189` 缓存行号 `TextLayoutResult` 实现 Draw 内零测量；`:84` SharedPreferences 写入防抖设为 **`150ms`** 并挂接 **`LifecycleEventObserver(Lifecycle.Event.ON_PAUSE)` 强制立即 `flush()`**，杜绝用户输入后切后台或强杀丢字。

---

### 6.7 维度七：自定义 Modifier（`Modifier.Node`）

#### 6.7.1 P1-21 `[Core-必做]`：`CaptureScreen.verticalScrollbar` 迁移 `Modifier.Node`
- **主锚点**：`Modifier.verticalScrollbar`（`ui/screen/CaptureScreen.kt:2125`）
- **V4 改法**：将挂在主 `LazyColumn` 上的旧版 `Modifier.composed` 滚动条迁移为 `ModifierNodeElement` + `DrawModifierNode`，消除子组合与额外 slot 表开销。

---

## 7. P2 专项详解

1. **P2-1 `[Core-必做]` 后台轮询补 `repeatOnLifecycle(STARTED)`**：`SettingsPermission.kt:63-72`、`SettingsKeepAlive.kt:95-100`、`SettingsScreenshot.kt:64-93`、`SettingsPreference.kt:227-233`、`SettingsAbout.kt:381-390` — `while(true)` 轮询包裹 `repeatOnLifecycle(Lifecycle.State.STARTED)`，切回前台立即刷新一次。
2. **P2-2 `[Hygiene-伴随/按需]` 同步 `LaunchedEffect` / 空 `DisposableEffect` 迁 Compose 1.13 `SideEffect(keys)`**：`RulesScreen.kt:132`、`SettingsScreen.kt:128-131`（顺带清理 `:88, 130` 未读 `previousPage`）、`SimpleRuleCenterContent.kt:253`（**保留 `:247-252` `LaunchedEffect(Unit)`**）、`FullScreenImageViewer.kt:62-77, 118-120`、`AddOrderBottomSheet.kt:117-119`、`PrivacyConsentDialog.kt:85-92, 356-358`、`SettingsNotificationApps.kt:144-148`、`SettingsRecognition.kt:349-363`、`MiuixCaptureScreen.kt:345-347`；另 `SettingsPromptEditor.kt:73-86` 同 key 双 `LaunchedEffect` 合并。
3. **P2-3 `[Hygiene-伴随/按需]` 高频 `derivedStateOf` 迁 `computedStateOf`**：`MiuixCaptureScreen.kt:330-336, 342-344`、`SettingsNotificationApps.kt:213-218`、`MiuixProgressiveNumberPicker.kt:369, 473, 477, 482`、`MiuixGroupExpansion.kt:60-76`。
4. **P2-4 `[Hygiene-伴随/按需]` 死监听、空广播与关闭态坐标监听清理**：`MiuixVisualEffectsPolicy.kt:45-46, 223-245` 移除未使用的死 pref 监听（直接返回 `!AppMemoryPressureState.active`）；`CaptureScreen.kt:125-138` & `MiuixCaptureScreen.kt:315-322` 移除空回调 `REFRESH_ORDERS` 广播；`MiuixGlassDropdownPreference.kt:85, 115` 下拉关闭态移除 `onGloballyPositioned`。
5. **P2-5 `[Hygiene-伴随/按需]` `Theme.kt:169-195` 双套 ColorScheme 缓存**：位于冷启动路径，用 `remember(darkTheme, dynamicColor, ...)` 缓存并共享 Monet `dynamic*ColorScheme` 计算。
6. **P2-6 `[Hygiene-伴随/按需]` 局部绘制、正则与 IO 清理**：`IosLiquidGlassNavigationBar.kt:661-667` `pressProgress <= 0f` 传 `null` 避免分配空 `InnerShadow`；`SettingsStorage.kt:1192-1200` `StorageCleanupRow` 背景改 `.drawBehind { drawRect(rowBgState.value) }`；`PrivacyConsentDialog.kt:480-483, 661-673` `PrivacyMarkdownContent` 补 `contentType` 且 2 个 `Regex` 上提文件级 `private val`；`SettingsScreenshot.kt:126` Shizuku AppOps 调用切 `Dispatchers.IO`。
7. **P2-7 `[Core-必做]` Widget 独立 64px 缩略图缓存与 generation 去重**：`OrderWidgetBrandIcons.kt:12-24` 新增独立 64px 缩略图缓存（key 含 `path+mtime+size` + `inSampleSize`，绝不回收共享缓存）；`OrderWidgetActions.kt:61, 68` & `OrderWidgetUpdates.kt:64-66, 101-110, 127-138` 保留立即刷新并用单调递增 `generation` 让 250ms 后的 `OrderWidgetRefreshWorker` 跳过已处理版本（保留 `InvalidationTracker` 监听）。

---

## 8. P-Profile 专项（14 项灰区，先实测再决策）

以下 14 项**必须先在 Release 等价变体下跑 Perfetto / Macrobenchmark 证实热点后再立项**：

| 编号 | 主锚点与位置 | 灰区权衡与前置约束 |
|---|---|---|
| **PP-1** | 组订单 Flow 合并（`OrderViewModel.kt:53, 156-164`、`CaptureScreen.kt:1392`、`MiuixCaptureScreen.kt:1178`） | 现网每组独立 `StateFlow`；若在父级 `groupBy` 派生并直传 `List`，Strong Skipping 下未变组因引用变新会触发**全列表重组**。若合并，必须在派生层对内容未变组复用旧 `List` 引用或保留每组 `distinctUntilChanged` 派生流 |
| **PP-2** | ViewModel 三路 Room Flow 合并（`OrderViewModel.kt:62-96`、`OrderDao.kt:28-35`、`OrderGroupDao.kt:24-31`） | `MutableStateFlow` 抑制连锁重组，实际成本为 3+3 重查 + 6 次 `O(N)` `equals`。**红线**：`WearableSyncManager.kt:782, 906` 直接同步读 `.value`，若合并**必须死守 `SharingStarted.Eagerly` 或提供同步快照接口，严禁改 `WhileSubscribed`** |
| **PP-3** | 关于页 `150f` `textureBlur`（`SettingsAbout.kt:842-850, 869-877`） | 两处**已共享同一个 `textBackdrop`**（`:593, 634`），不可降级 `150f` 半径破坏 HyperOS 混色视觉；先测 GPU 耗时 |
| **PP-4** | OOBE `RenderEffect` 与低配静态大图（`OobeGlowBackground.kt:56-88, 270-295, 366-417`） | **严禁直接缓存动态 uniform 的 `RenderEffect`**（快照会导致动画冻结）；先测再评估直接 Shader 绘制与低配大图异步加载 |
| **PP-5** | 液态导航栏拖拽协程（`DampedDragAnimation.kt:127-155`） | 确认每帧 `UNDISPATCHED` launch 是否入热点，若是再改单协程 conflated actor（不丢最新拖拽值） |
| **PP-6** | TimePicker `Modifier.composed` + `onSizeChanged` 反向写（`MiuixProgressiveNumberPicker.kt:112-158`） | 确认 TimePicker 热点后，迁 `Modifier.Node`（`LayoutAwareModifierNode` + `DrawModifierNode`）并持久化 `RuntimeShader` |
| **PP-7** | Lens `FloatArray` 分配（`Lens.kt:36-86`） | 先测 `effects` lambda 真实调用频次再决定是否复用 buffer |
| **PP-8** | 视觉策略活跃监听器聚合（`MiuixVisualEffectsPolicy.kt:145-209`） | 先统计运行时同时活跃的 `SharedPreferences`/`ContentObserver` 数量，再决定是否上收至 Theme 统一分发 |
| **PP-9** | 主题色预设 `Path` 缓存（`SettingsPreference.kt:548-560`） | 仅在主题色面板重绘成热点时按尺寸缓存 3 个 `Path` + `RoundRect` |
| **PP-10** | 通用设置静态 sections（`MiuixPageUtils.kt:663-680`） | 少量静态 section 收益有限，按需补 `sectionId`/`contentType` |
| **PP-11** | `UpdateHelper.currentProgress` 迁 `MutableStateFlow<Float?>`（`UpdateHelper.kt:72, 105, 118, 123, 127, 277, 296`、`SettingsAbout.kt:192, 215, 327, 384`） | 短期走 P1-14 节流方案；中期单独立项迁移所有 6 处写点与 4 处读点 |
| **PP-12** | `HyperNoteApp.onCreate` 主线程 `NpuDeviceQuery.query()`（`HyperNoteApp.kt:32-35`） | 冷启动同步检测 NPU 并设置 `ADSP_LIBRARY_PATH`；先用冷启动 Trace 测量真实耗时。**硬约束**：若迁异步，必须严格保证早于任何首次 QNN/DSP 连接动作完成，否则 NPU 会回落系统 Skel 导致版本不匹配 |
| **PP-13** | `MiuixHomeScreen` 底栏 `navigationBarMeasurement` 测量链（`MiuixHomeScreen.kt:1263-1297`） | 通过 `onGloballyPositioned` 回写 `navigationBarMeasurement` 计算 `bottomLayoutInfo`；先测窗口切换/旋转期重组频率。**硬约束**：任何改动必须保留 `useNavigationRail` 侧栏模式忽略底栏测量值的保护逻辑，防止退出中的底栏回写旧坐标导致工具栏悬空 |
| **PP-14** | `StackedScreenshotCard` 模糊半径 `BlurEffect` 复用（`MiuixGroupDetailScreen.kt:1052`） | 半径随动画逐帧变化，`BlurEffect` 精确相等复用几乎不命中（动画期零收益）；按帧有损量化已被 §9 禁止。先用 Perfetto/GPU 计数确认 `RenderEffect`/离屏层是否真为热点，再评估按步进缓存（须画质验收）或 Draw 期一次组合；默认不动 |

---

## 9. 明确禁止的反向优化与已核实免改清单（Guardrails）

1. **严禁批量添加 `@Immutable`、`@Stable` 或引入 `ImmutableList`**（明确豁免 `docs/Miuix-ui-guidelines.md` 第 28 行）。
2. **严禁使用不存在的 `textureBlur` lambda 重载**（`miuix-blur 0.9.5-rc01` 无此 API）。
3. **严禁把 `SimpleRuleCenterContent.kt:247-252` 改为 `SideEffect`**（含磁盘加载，仅 `:253` 可改）。
4. **严禁将 `OrderViewModel` 的 `incompleteOrders`/`completedOrders` 改为 `WhileSubscribed`**（破坏手表后台同步）。
5. **严禁直接缓存动态 uniform 的 `RenderEffect`**（`OobeGlowBackground` 会冻结动画）。
6. **严禁对 `StackedScreenshotCard` 模糊半径做有损 `0.5px` 步进量化**（该子项已移入 **PP-14**，默认不动；任何量化须先通过画质验收）。
7. **严禁静态绑死 `DateTimeFormatter` 的 `ZoneId`/`Locale`**（时区/语言切换后时间错乱）。
8. **严禁为整个 `TabRow` 添加 `graphicsLayer { alpha = ... }`**（文字与指示器变透明）。
9. **严禁盲目合并 `MiuixCardMorph.kt:1137, 1206, 1242` 三处 `morphFrame()`** 或跨 `drawWithContent`/`graphicsLayer` 强行合并。
10. **严禁为列表全量订单预生成二维码**，严禁降低模糊质量/分辨率/帧率或关闭 R8。
11. **严禁把普通 `Column`/`Row` 循环误当 Lazy 列表强加 `key`/`contentType`**。
12. **已核实免改（勿重复折腾）**：
    - `MiuixHomeScreen.kt:1658` `quickActionRotation`：局部委托属性仅在 `:1723/:1759` `graphicsLayer {}` Draw 期求值，无组合期读取。
    - `MiuixTopBarButtonOverlay.kt:29, 44, 59-72, 95-98`：Layout 写、Draw 读，前向流非 backwards write。
    - `MiuixGroupExpansion.kt:122-167`：主要动画值已在 `layout {}` 与 `graphicsLayer {}` 内读取。
    - `parsePrivacyMarkdown(markdown)`：已通过 `remember(markdown)` 缓存。
    - `OrderDetailHost.kt:74-87`：OCR 明细解码已受 `ocrDebugEnabled` 门控。
    - `OrderWidgetBrandIcons.kt:12-24`：已用 `useCache = false` 独立解码并安全回收。
    - `SettingsAbout.kt:842, 869`：两处 `150f` `textureBlur` 已共享 `textBackdrop`。
    - Widget `LazyColumn` 已用稳定 `Long` `itemId`；通知应用 item 无 `collectAsStateWithLifecycle()` 误用且 `LocalContext` 已由父级下传。

---

## 10. Baseline Profile 与 Macrobenchmark 工程落地前置与验收方案

### 10.1 工程配置前置清单

1. **工具链与 SDK 对齐**：AGP `9.2.1`、Kotlin `2.4.21`、JDK `21`、`compileSdk = 37` + **`compileSdkMinor = 2`**（android-37.2）、`minSdk = 35`、`targetSdk = 37`；先核实 `androidx.baselineprofile` 插件与 AGP `9.2.1` 的兼容版本后再引入。
2. **模块与依赖补全**：
   - `settings.gradle.kts` 新增 `:baselineprofile`（`com.android.test` + `androidx.baselineprofile`），配置 `targetProjectPath = ":app"` 与 `testBuildType = "benchmark"`；
   - `:baselineprofile` 依赖 `androidx.benchmark:benchmark-macro-junit4`、`androidx.test.uiautomator:uiautomator`、`androidx.test.ext:junit`；
   - `:baselineprofile` 声明 `experimentalProperties["android.experimental.self-instrumenting"] = true`，并创建自身 `benchmark` buildType（`initWith(release)`、`isDebuggable = false`、`signingConfig = debug`），否则测试变体无法装配；
   - `:app` 引入 `androidx.baselineprofile` 插件并显式声明 `androidx.profileinstaller:profileinstaller`。
3. **Manifest 与 `benchmark` BuildType**：
   - 在 benchmark/release-profileable manifest 补 `<profileable android:shell="true" />`；
   - `app/build.gradle.kts` 新增 `benchmark` buildType：`initWith(release)`、`matchingFallbacks += listOf("release")`、`isDebuggable = false`、`signingConfig = signingConfigs.getByName("debug")`，并注入 `BuildConfig` 开关关闭 `AppLogger` 的 `logcat` 捕获进程（配合 P0-0）；
   - 先用 `:app:signingReport` 确认 `debug` 签名配置存在（本仓 `signingConfigs` 仅在 `keyStorePath != null` 时创建 `release`，`debug` 依赖 AGP 内置默认值）。
4. **物理设备与回归门禁**：ABI 仅保留 `arm64-v8a`，**x86_64 runner 无法运行 arm64 Macrobenchmark**；生成与采集只在本地物理 `arm64-v8a` 真机执行，自动化回归门禁可选本地真机 / self-hosted arm64 runner / Firebase Test Lab（三选一，PM 决策），CI 仅做构建与静态检查。生成并提交应用自有 `baseline-prof.txt` 入库。

### 10.2 固定控制变量实验协议与 8 大场景

- **控制变量协议**：同一台 `arm64-v8a` 真机、固定刷新率（如 120Hz）、关闭省电模式、飞行模式/固定测试数据集（含固定订单数/组数/截图）、预热前确保设备表面温度处于同一区间、每次变更跑 `iterations = 10` 取中位数与 P95；**批次 0A 跑出首份真实 `benchmark` 基线数据后，再据实填定各场景 P95 帧耗时与慢帧率的具体数值通过线**。
- **8 大覆盖场景**：① 已完成 OOBE 的 `MainActivity` 冷启动；② 首次 OOBE 欢迎页与完整引导；③ 主列表首次组合、快速滚动与底部导航切换；④ Miuix BottomSheet 展开、拖拽与退出；⑤ QuickView 与二维码展示；⑥ 订单组展开与一镜到底转场；⑦ 液态导航栏 `trailingAction` 显隐与拖拽；⑧ 通知应用搜索与长列表滚动。
- **验收指标**：`StartupTimingMetric`（TTID/TTFD）、`FrameTimingMetric`（P50/P90/P95/P99 与慢帧率）、Perfetto 主线程长任务（IO/解码/Room/Coroutine 取消）、GPU `RenderEffect`/`GraphicsLayer.record`/离屏层耗时。**严禁以单一 recomposition count 判定优化成功**。

---

## 11. 分批次原子化提交路线图与统一验收回归矩阵

> **Miuix 批次强制前置**：凡涉及 Miuix 侧代码修改的提交，实施前**必须先阅读 `docs/Miuix-ui-guidelines.md`**（明确排除第 28 行稳定性条款），并在提交信息中注明已按毛玻璃与布局红线自查。

### 11.1 分批次原子化提交路线图（批次 2 细拆为 8 个独立小提交）

| 批次 / 子提交 | 包含任务 | 单提交职责、验证与回滚边界 |
|---|---|---|
| **批次 0-Hotfix** | `P0-3`（MD3E 定时弹窗 55–59 分越界） | 独立单点 Hotfix，改 1 处即可先行合入；55–59 分与 23:55–23:59 实测弹窗；单提交一键 `git revert` |
| **批次 0A-基线（零业务改动）** | §10.1 Benchmark / Baseline Profile 工程前置、`benchmark` buildType 与 BuildConfig 日志开关（配合 P0-0）、首份真机基线采集 | 只加评测配置与开关，不改业务路径；基线数据必须在本批产出并作为后续所有收益对比的基准；单提交可回滚 |
| **批次 0B-修复** | `P0-0`（`AppLogger` 治理）、`P0-4`（`BrandIconResolver` 全量 10 处 + `iconRevision` + `peek`）、`P0-2 Step 1`（存储圆柱手势 key）、`libs.versions.toml` 锁定 Compose `1.13.0-rc01` / M3 `1.5.0-alpha22` | 在 0A 基线之后进行；按「日志 / 图标缓存 / 存储手势 / 依赖」拆 4 个原子提交，各自独立回滚 |
| **批次 1：主线程阻塞清零** | `1-A`：`P0-1`（导入图片 IO + `recycle()` + OCR/在线编码切后台，**单独提交**）；`1-B`：`P0-5`（Miuix `runBlocking` + `initialOrder`/`initialGroup`）；`1-C`：`P1-15`（详情首帧）+ `P1-16`（二维码后台化 + LRU 直读）；`1-D`：`P1-17`（图片/图标/赞助页含 `:135` 手势线/隐私文档静默预热/规则中心/通知应用/NPU/Keystore IO） | 每子提交按模块隔离；Perfetto 主线程 Trace 验收无 `> 50ms` 长任务；各自独立可回滚 |
| **批次 2-A（主列表 Lazy 与多选）** | `P1-3`、`P1-10`（主列表）、`P1-11`（先抽多选栏再下沉卡片）、`P1-12`（主列表部分）、`P1-21`（`verticalScrollbar` `Modifier.Node`）+ 同文件 Hygiene（`P2-2/3/4`） | 仅动 `CaptureScreen` / `MiuixCaptureScreen`；验证列表滚动、多选与滚动条；单提交可回滚 |
| **批次 2-B（主页与 Activity 动画/坐标）** | `P1-8`（`HomeScreen:835`、`MainActivity:350`）、`P1-13`（QuickView / IdentityChooser / HomeScreen / MiuixHomeScreen `:1651` / OOBE） | 仅动导航壳与入口 Activity；验证底栏/快捷菜单/OOBE 动效与首帧就绪；单提交可回滚 |
| **批次 2-C（详情与组详情优化）** | `P1-9`（`BoxWithConstraints`）、`P1-10`（详情/组详情）、`P1-12`（`OrderDetailPresentation` `DateTimeFormatter`）、`P1-13`（组详情指示点）+ 同文件 Hygiene | 仅动详情与组详情文件；验证截图比例、时间格式化（含切时区）与翻页指示点；单提交可回滚 |
| **批次 2-D（定时广播协议与集中化）** | `P1-18`（`ScheduledNotificationReceiver` extra + `CaptureScreen` 屏幕级单接收器） | 仅动广播协议与 MD3E 订阅；验证定时触发、取消与单卡状态更新；单提交可回滚 |
| **批次 2-E（通知应用与规则中心）** | `P1-4`、`P1-5`、`P1-10`（通知应用/规则中心/NPU 弹窗）+ 同文件 Hygiene | 仅动通知应用与规则页；验证搜索/分区计数与品牌特征词查找；单提交可回滚 |
| **批次 2-F（顶栏/Tab/更新进度/后台轮询）** | `P1-14`（顶栏背景/TabRow/更新进度与轮询节流）、`P2-1`（5 处 `repeatOnLifecycle`）+ 同文件 Hygiene（`P2-6` Shizuku IO 等） | 仅动设置页轮询、顶栏与更新弹窗；验证前后台切换刷新与下载进度；单提交可回滚 |
| **批次 2-G（核心绘制与 Theme 缓存）** | `P1-19`（`InnerShadow`/`InteractiveHighlight`/`MiuixCardMorph`/`OobeGlowBackground`）、`P2-5`（`Theme`）+ 同文件 Hygiene | 仅动绘制/动效底层组件；真机逐帧比对光影、形变与堆叠模糊；单提交可回滚 |
| **批次 2-H（OCR 调试与 Prompt 编辑器）** | `P1-20`（`OcrDebugComponents` + `SettingsPromptEditor` `150ms` 防抖与 `ON_PAUSE` flush）+ 同文件 Hygiene | 仅动调试覆盖层与编辑器；验证编辑后立刻切后台/强杀不丢字；单提交可回滚 |
| **批次 3：高复杂交互独立专项** | `P0-6`（Miuix 弹层模糊）、`P0-2 Step 2`（存储圆柱几何/绘制/反向写）、`P1-1`（`MiuixTopBarBackButton`）、`P1-2`（`MiuixAboutPage` + `AboutSmallTopBar`）、`P1-6`（液态导航栏自定义 `Layout`）、`P1-7`（Miuix 顶栏 & 底部悬浮工具栏）、`P1-14`（预测返回） | **每项独立 PR / 提交**；全批次强制先读 Miuix 指南；**必须完成竖屏 / 横屏 / 小窗（含 `captionBar`） / 大字号四态真机对比** |
| **批次 4：Profile 驱动决策项** | `P2-7`（Widget 缓存与 generation 去重）、`PP-1..PP-14`（仅对实测证实为热点的项立项） | 以 Release Macrobenchmark + Perfetto 数据为唯一立项门槛 |

### 11.2 统一验收不变量与回归矩阵

| 回归维度 | 必测路径与验收标准 |
|---|---|
| **视觉与交互不变量** | 布局、颜色、文案、15dp 圆角、震动反馈、`MotionScheme` 规范、点击区域、手势线沉浸（含赞助页 MD3E）、模糊质量、动画曲线/时长/退出时序零变化；不引入新 Loading、白框闪烁或首帧跳动 |
| **四态适配验证（批次 3 必测）** | **竖屏、横屏、小窗/分屏（含 `captionBar` 避让）、大字号**四态下顶栏、底栏、底部悬浮工具栏、存储圆柱、关于页、弹层模糊均无截断、错位或悬空 |
| **双 UI 路径全覆盖** | MD3E 与 Miuix 双路径全回归（`P0-3` 仅修 MD3E + 确认 Miuix 无变化）；Miuix 侧核查 `layerBackdrop`/`textureBlur` 无递归渲染 |
| **四路识别触发回归** | `ScreenCaptureService`（识屏）、`ShareRecognitionService`（分享）、`ProcessTextRecognitionService`（文本选择）、`AddOrderBottomSheet`（手动导入）× 在线/离线后端，结果逐字段一致 |
| **数据与外部协同回归** | Room 排序、详情 0 帧直出与写完关闭时序、快速返回不丢写；Prompt 编辑退后台不丢字；手表 `WearableSyncManager` 后台同步正常；Widget 点击完成即时刷新且无双闪 |
| **性能量化验收** | 本地物理 `arm64-v8a` 真机跑通 `benchmark` 变体 8 大场景；主线程 Trace 无 `> 50ms` 阻塞；对比批次 0A 真机基线达成预设 P95/慢帧率通过线 |

---

## 12. 遗留风险与开工前待确认（Rev 4.2 新增）

1. **P1-1 动画等价性**：`snapshotFlow + Animatable` 与 `animateFloatAsState` 的取消/续跑时序理论一致（同为取消旧动画 + velocity 继承），但必须以真机逐帧录屏比对验收；若出现可感知差异，回退 §6.1.1 的备选方案（下沉子组件，接受逐帧重组）。
2. **“0 重组”口径**：本方案中的“0 重组”指该组件自身 restart scope 不因帧率级值失效；若父级仍订阅同一进度源，需以 Layout Inspector 实测确认，不得只凭代码推断。
3. **P0-5 冷恢复边界**：进程冷恢复时仍有 1 帧异步加载窗口（已写入 P0-5 风险栏）；若产品不可接受，需在路由层缓存 last order 快照，单独立项。
4. **Miuix 规范同步未完成前**：`docs/Miuix-ui-guidelines.md` 第 28 行与 `AGENTS.md` 过时描述须先以独立文档提交修正，再动 Miuix 代码（批次 3 前置）。
5. **回归门禁未接入前**：Rev 4.2 只定义可选门禁（本地真机 / self-hosted arm64 / Firebase Test Lab），未接入自动化；若长期不做，性能回退只能靠人工基准，需 PM 明确接受。
6. **工时与工具链**：§2.3 为估算（±50%），排期前须由各 owner 复核；`androidx.baselineprofile` 与 AGP 9.2.1 的兼容版本需在批次 0A 首日实测确认。
7. **覆盖边界声明**：本方案按 7 大维度扫描 + 已知热点清单覆盖；全仓仍有约 14 处 `onGloballyPositioned`、2 处 `Modifier.composed`，除已列条目外默认非热点；后续若发现新热点，按第 8 章 Profile 流程补项，不视为文档缺陷。

---

## 附录 A：三模型全景对比与实证裁决（历史归档）

> 本附录完整留存三份输入方案的实证对比：
> - **V1（`docs/compose-performance-optimization-plan.md`，761 行）**：**Kimi K3.1 Pro**
> - **V2（`docs/compose-performance-optimization-plan-v2.md`，218 行）**：**DeepSeek V4.1 Flash 1017**（基于 V1 审查修订）
> - **V3（`docs/compose-performance-optimization-plan-v3.md`，104 行）**：**MiMo v2.6 Pro**（基于 V1 + V2 审查修订）

### 表 A-1：三模型共同点与源码核验表

| # | 共同识别问题 | 精确文件与行号（基线 `7f7b454`） | 源码/字节码核验结论与 V4 落位 |
|---|---|---|---|
| C1 | 手动导入图片主线程解码与保存 | `AddOrderBottomSheet.kt:156-205`（Miuix）、`:373-427`（MD3E） | **成立**。叠加 OCR 推理、在线 `toImageDataUrl()` 与 `recycle()` → **P0-1** |
| C2 | Miuix 详情页 `runBlocking` 阻塞主线程 | `MiuixHomeScreen.kt:812, 1003, 1020-1022, 1025-1029` | **成立**（4 处）。补 `initialOrder`/`initialGroup` 0 帧直出与取消保护 → **P0-5** |
| C3 | Miuix 弹层模糊进度逐帧重启 Effect 与整页重组 | `MiuixPageUtils.kt:168-192, 389-461`、`OnboardingScreen.kt:1134-1146` | **成立**。字节码证 `DrawBackdropNode` Draw 期观测 + `0.003f` 门控 + Scrim 改造 → **P0-6** |
| C4 | 存储圆柱 `fillProgress` 重算、`itemAlphas` 组合读、`pointerInput` 重启与 Draw 分配 | `SettingsStorage.kt:625-678, 699, 779-885, 1046-1098` | **成立**。叠加断触修法与反向写治理 → **P0-2** |
| C5 | 二维码首次生成阻塞主线程 | `CaptureScreen.kt:906, 1321-1333`、`MiuixCaptureScreen.kt:997-1005`、`OrderQuickViewActivity.kt:552-566` | **成立**。512px 改 `RGB_565`、QuickView 保持 200px，后台生成 + LRU 直读 → **P1-16** |
| C6 | 订单详情首帧同步 IO 与冗余诊断构建 | `OrderDetailHost.kt:58-69, 108-120`、`Md3eOrderDetailContent.kt:254-256`、`MiuixOrderDetailContent.kt:214-216` | **成立**。`:74-87` 已有 `ocrDebugEnabled` 门控，真正无门控的是 `exportApiKeys()` 与报告构建 → **P1-15** |
| C7 | 组详情、大图、赞助页、隐私文档、规则中心图标与 NPU 检测主线程同步 IO | `GroupDetailScreen.kt:123-126, 332-336`、`MiuixGroupDetailScreen.kt:164-167, 441-447`、`FullScreenImageViewer.kt:82-86`、`SettingsSponsor.kt:48-61`、`PrivacyConsentDialog.kt:61-62, 244-245`、`SimpleRuleCenterContent.kt:960, 965-969, 978-1004`、`SettingsRecognition.kt:241-244, 436` | **成立**。补组详情自定义图标解码、隐私静默预热与 `SettingsRecognition:284, 365-370` → **P1-17** |
| C8 | 高频绘制阶段重复分配（`InnerShadow`/`InteractiveHighlight`/`CardMorph`/`OcrDebug`/`OobeCircularReveal`） | `InnerShadow.kt:100-150`、`InteractiveHighlight.kt:34-62`、`MiuixCardMorph.kt:981-989, 1132-1155`、`OcrDebugComponents.kt:99-139`、`OobeGlowBackground.kt:524-545` | **成立**。严守三处 `morphFrame()` 参数不同不可合并 → **P1-19 / P1-20** |
| C9 | 多处动画值提前在 Composition 解包驱动整页重组 | `OrderQuickViewActivity`、`IdentityChooserActivity`、`HomeScreen`、`MiuixHomeScreen`（`:1651` 等）、`OnboardingScreen`、`RulesScreen`、`SettingsScreen`、`CaptureScreen`、`MiuixCaptureScreen`、`UpdateDialog` | **成立**。补 `HomeScreen:782-803` 快捷菜单动画，剔除误报 `MiuixHomeScreen:1658` → **P1-13 / P1-14** |
| C10 | Lazy 列表缺失 `contentType` 与部分不稳定/缺失 `key` | 8 个列表/弹窗文件 | **成立**。按动态 Core 与静态 Hygiene 分层 → **P1-10** |
| C11 | 通知应用重复过滤与主线程同步转换图标 | `SettingsNotificationApps.kt:160-161, 256-257, 480, 489, 520, 533, 551-559` | **成立**。按真实 `enabledApps` key 缓存分区、按 `packageName` 缓存图标 → **P1-4 / P1-17** |
| C12 | 品牌特征词线性查找与 Prompt 编辑器重复测量/频繁写 SP | `BrandFeatureRulesPage.kt:155-158`、`SettingsPromptEditor.kt:71, 84, 140, 186-189` | **成立**。Prompt 补 `150ms` 防抖 + `ON_PAUSE` flush → **P1-5 / P1-20** |
| C13 | MD3E 每张未完成卡片注册独立 `BroadcastReceiver` | `CaptureScreen.kt:1622-1631, 2001-2010` | **成立**。先给 `ScheduledNotificationReceiver.kt:27` 补 `request_code` extra 再上收 → **P1-18** |
| C14 | 后台无生命周期感知轮询与 Widget 完成订单双刷新 | `SettingsPermission`/`KeepAlive`/`Screenshot`/`Preference`、`OrderWidgetActions`/`Updates` | **成立**。补 `repeatOnLifecycle(STARTED)` 与 generation 去重 → **P2-1 / P2-7** |
| C15 | 灰区待测项（V1 原 8 项，V4 扩展至 **14 项 PP-1..PP-14**）与已核实免改项 | 第 8 章 14 项灰区 + 第 9 章免改清单 | **成立**。与正文第 8 章 14 项严格对齐 |

### 表 A-2：三模型不同点与递进演进裁决表

| 分歧议题 | Kimi K3.1 Pro（V1） | DeepSeek V4.1 Flash 1017（V2） | MiMo v2.6 Pro（V3） | V4 终审定论 |
|---|---|---|---|---|
| **Compose 1.13 `computedStateOf` 与 `SideEffect(keys)`** | 误判版本不支持 | 实测 `1.13.0-rc01` 均可用 | 字节码复核无 `@Experimental` | **V2/V3 胜**。直接使用并在批次 0B 显式锁定依赖版本 |
| **导入图片主线程阻塞范围（P0-1）** | 仅覆盖解码与保存，漏 OCR 推理 | 补 OCR 推理，但 Miuix/MD3E 行号写反 | 维持 V2，未纠行号且漏在线编码 | **V4 补全**：纠正行号，补在线 `toImageDataUrl()` 后台化与 `recycle()` |
| **定时弹窗分钟 +5 越界崩溃（P0-3）** | 漏报 | 发现越界，但误称「点开自定义选择器才崩」且未分路径 | 精准纠偏：55–59 分**打开弹窗即崩**且**仅 MD3E 受影响** | **V3 胜**。按 V3 精确范围修复，可独立单点 Hotfix |
| **存储圆柱断触与几何重算（P0-2）** | 仅提 `geometry` 重启与重算（P1） | 升 P0 补 `selectedItemId` 断触，建议几何全挪 Draw/Layout | 拆两步，指出手势命中依赖几何不能只挪 Draw | **V3 方向胜 + V4 补全**：拆两步 + 静态布局/按需现算双通道 + 消反向写 + 固定数据边界校验 |
| **自定义图标缓存不失效（P0-4）** | 漏报 | 发现 `BrandIconResolver` 缓存不失效 | 升 P0-4，维持 V2 修法 | **V4 补全**：加 `iconRevision` + `peek` 0 帧防闪 + 全量 10 处消费方 + `null` 无条件覆盖回退 |
| **Miuix 弹层 `0.003f` 阈值挂载门控（P0-6）** | 建议仅跨 `0.003f` 重组挂载 | 误解为「量化进度」并否决 | 盲从 V2 否决 | **V1 胜**。延迟读后必须用 `computedStateOf { progress() > 0.003f }` 控制挂载 |
| **关于页进度轮询与 `150f` 模糊** | 提关于页滚动与外部自定义 Layout | 否决外部 Layout；误称 `UpdateHelper.currentProgress` 为 StateFlow；建议降 blur 半径 | 纠偏为 `@Volatile var`，沿袭「降 blur 半径」且漏 `UpdateDialog` 下沉 | **V4 裁决**：实证两处 `150f` 已共享 `textBackdrop` 不降级；抽 `AboutSmallTopBar` + `Column.heightIn`；协同节流与 `UpdateDialog` 叶节点化 |
| **顶栏返回按钮逐帧重组（`MiuixTopBarBackButton`）** | 漏报 | 发现 `targetGlassProgress`，虚构 blur lambda | 补 `glassScale`，漏 `:150` 且沿袭 blur lambda | **V4.2 裁决**：`snapshotFlow` + 单 `Animatable`（首帧目标值初值，`animateTo` 继承 velocity）+ `computedStateOf { > 0.005f }` 门控 + Draw 期读；`textureBlur(12f)` 不变，废弃“保留 animateFloatAsState”的旧修法 |
| **`SimpleRuleCenterContent` 同步 `LaunchedEffect`** | `:247-253` 全改 `SideEffect` | 拦截 `:247-252` 但一刀切删整条 | 盲从 V2 删整条 | **三方各错一半**：保留 `:247-252` `LaunchedEffect`，仅 `:253` 改 `SideEffect(state.page, pack)` |
| **Miuix 待取列表重复 `filter`（`MiuixCaptureScreen`）** | 误判下游 `remember` 每次重算 | 纠偏 `equals` 命中，但忽略 `o === this` `O(1)` 短路 | 盲从 V2 | **V4 精析**：同时替换 `:261` 与 `:604` 共享同一 `remember(filteredIncompleteOrders)` 恢复 `O(1)` 短路 |
| **Room 三路观察 & 组订单 `ordersByGroupId`** | 建议直接合并并父级 `groupBy` | 警示引用失效全量重组 & 手表需 `Eagerly` | 维持 V2 归 P-Profile | **V2/V3 胜**。归入第 8 章 PP-1/PP-2 |
| **APK 产物与 Baseline Profile 现状** | 称「无 Profile」 | 实测 `app-release.apk` 含 `12,840 B` 库 Profile | 误称工作区无任何 APK 产物 | **V2 实证胜 + V4 纠偏**：产物属实但旧 APK 为 `1.12.0-rc01` 禁作基线，缺应用自有 `baseline-prof.txt` |
| **Miuix 规范前置与稳定性注解** | 禁加 `@Immutable`/`ImmutableList` | 未提规范前置 | 强推 `Miuix-ui-guidelines.md`，未察觉第 28 行冲突 | **V4 裁决**：改 Miuix 前必读指南，但**明确禁止执行第 28 行稳定性条款** |

### 表 A-3：三模型各自「不可行 / 硬伤 / 幻觉 API / 伪优化」深度剖析表

| 归属模型 | 原提议与位置 | 源码 / 字节码实测反证 | 强行实施后果 | V4 可行替代方案 |
|---|---|---|---|---|
| **Kimi K3.1 Pro（V1）** | 声称不支持 `computedStateOf` 与 `SideEffect(keys)` | `runtime-android:1.13.0-rc01` 字节码实证均可用且无 `@Experimental` | 被迫写冗长手动记录上一次 key 的绕路代码 | 直接使用 `computedStateOf` 与 `SideEffect(keys)` |
| **Kimi K3.1 Pro（V1）** | `SimpleRuleCenterContent.kt:247-253` 全改 `SideEffect` | `:247-252` 含 `repository.load()` / `wordRepo.load()` 磁盘加载 | 编译失败或同步阻塞主线程 | 保留 `:247-252` `LaunchedEffect(Unit)`，仅 `:253` 改 `SideEffect` |
| **Kimi K3.1 Pro（V1）** | `HomeScreen:835`、`MainActivity:350` 改 `onSizeChanged` | `onSizeChanged` 仍在 Layout 写、Composition 读，仍属反向写 | 无法消除首帧跳动与二次重组（伪优化） | `HomeScreen:835` 改 `Modifier.layout`；`MainActivity:350` 去 `MutableState` 改非 State 标记 |
| **Kimi K3.1 Pro（V1）** | 关于页用外部自定义 `Layout` 测 header、正文与 spacer | 正文在 `LazyColumn` item 内部，外部测不到未组合子项 | 无法实现或破坏懒加载 | `aboutContent` `Column` 加 `.heightIn(min = ...)` 消除反向写 |
| **Kimi K3.1 Pro（V1）** | 直接将 MD3E 卡片广播上收为单接收器 | `ScheduledNotificationReceiver.kt:27` 未附 `request_code` extra | 只能重查全部 N 个 SharedPreferences key | 先补 `request_code` extra 再上收并下传 `isScheduledProvider` |
| **Kimi K3.1 Pro（V1）** | 父级直接 `groupBy` 传 `List`；详情完成写入放页面协程；全量预生成 QR | `groupBy` 造新引用触发全列表重组；退页取消写坏双 DAO；预生成爆内存 | 反向劣化滚动、数据半写、内存飙升 | PP-1 保旧引用；写入放 `viewModelScope`/`NonCancellable`；按需后台生成 QR |
| **DeepSeek V4.1 Flash 1017（V2）** | 直接订阅 `UpdateHelper.currentProgress`（StateFlow） | `UpdateHelper.kt:72` 实为 `@Volatile var` 普通字段 | **无法编译** | 短期节流轮询 + 下沉 `UpdateDialog` 动画；中期立项 PP-11 |
| **DeepSeek V4.1 Flash 1017（V2）** | P0-3 称「点开自定义选择器必崩」且未分 MD3E/Miuix | `CaptureScreen.kt:2158-2161` 打开弹窗即构造；Miuix 无 `+5` | 验收偏离真实崩溃时机，浪费 Miuix 回归 | 明确 55–59 分打开 MD3E 弹窗即崩，单点 Hotfix |
| **DeepSeek V4.1 Flash 1017（V2）** | 否决 `MiuixModalScrim` 的 `0.003f` 阈值门控 | 改 lambda 延迟读后不加门控无法卸载无弹层时的 `drawBackdrop` | 无弹层时常驻离屏合成或退回组合读 | 用 `computedStateOf { progress() > 0.003f }` 门控挂载 |
| **DeepSeek V4.1 Flash 1017（V2）** | `MiuixTopBarBackButton` 提议「blur 参数走 lambda」 | `:120-129` `textureBlur` 为常量 `12f` 且 AAR 字节码无 lambda 重载 | **幻觉 API，无法编译** | 保留 `textureBlur(12f)`，用 `snapshotFlow + Animatable` 消除组合期读取并保留原弹簧手感 |
| **DeepSeek V4.1 Flash 1017（V2）** | P0-1 行号反转 + 漏在线编码；误判关于页 `150f` blur 未复用 | `156-205` 是 Miuix、`373-427` 是 MD3E；`SettingsAbout:842,869` 已共享 `textBackdrop` | 在线导入仍卡主线程；降半径破坏视觉 | 修正路径并移走 `toImageDataUrl()`；保留 `150f` 与 `textBackdrop` |
| **MiMo v2.6 Pro（V3）** | 称工作区 `app/build/outputs/apk` 无任何产物不可复查 | 实测存在 `app-debug.apk`、`app-release.apk` 及 `12,840 B` `baseline.prof` | 误导团队丢弃已有产物核验 | 采信实测产物，同时明确旧 release APK 禁作优化前基线 |
| **MiMo v2.6 Pro（V3）** | `MiuixTopBarBackButton` 沿袭 blur lambda、未解 `animateFloatAsState` 且漏 `:150` | `:150` `if (glassProgress > 0.005f)` 仍在组合期读；无 blur lambda | 无法编译或滚动仍逐帧重组（伪优化） | `snapshotFlow + Animatable`（首帧初值）+ `computedStateOf { > 0.005f }` + Draw 期读 |
| **MiMo v2.6 Pro（V3）** | 无条件强推遵守 `docs/Miuix-ui-guidelines.md` | 该文档第 28 行要求全加 `@Immutable`/`ImmutableList`，与 Strong Skipping 冲突 | `O(1)` `===` 退化为 `O(N)` `.equals()` 反向劣化 | 明确采信 Miuix 布局/模糊红线，**禁止执行第 28 行** |
| **MiMo v2.6 Pro（V3）** | 轮询节流漏下沉 `UpdateDialog:81-90`；沿袭多项 V2 遗漏 | 每 1% 变化仍驱动整 sheet 60/120fps 重组；漏 `SimpleRuleCenterContent:253` 等 | 节流打折且遗漏对称页面问题 | 协同改造 `UpdateDialog` 叶节点并补全对称漏项 |

### 表 A-4：三模型共同遗漏、本次全量扫描新发现的问题表（已剔除误报并补入 `AppLogger`）

| # | 优先级 / 风险 | 所属维度 | 主锚点与行号 | 问题描述 | V4 落位 |
|---|---|---|---|---|---|
| N0 | **P0** / 低 | 全局 IO | `HyperNoteApp.kt:23`、`helper/AppLogger.kt:94-163` | 常驻 `logcat` 捕获逐行 `flush()`、`split(" ")` 与 `File.length()` 磁盘 `stat` 污染基线 | **P0-0** |
| N1 | **P0** / 中 | 线程与 IO | `OnlineRecognitionClient.kt:46-54, 723-741`、`RecognitionRouter.kt:45-47, 104` | 手动导入在线识别分支在 IO 前于主线程执行 `toImageDataUrl()` 缩放/JPEG/Base64 编码 | **P0-1** |
| N2 | **P0** / 低 | 内存与 IO | `AddOrderBottomSheet.kt:164-204, 381-426` | 手动导入临时 `originalBitmap` 未在 `finally` 调用 `recycle()` | **P0-1** |
| N3 | **P0** / 低 | 状态与卫生 | `SettingsStorage.kt:755` | 垂直拖动循环内 `onSelectItem(currentId)` 位于变更判断之外 | **P0-2 Step 1** |
| N4 | **P0** / 中 | 布局与测量 | `SettingsStorage.kt:620-622, 693-694, 967-973` | `chartSize` `onSizeChanged` 反向写 + 外层 `Box` 与 6 个图例圆点 `onGloballyPositioned` 滚动每帧触发 | **P0-2 Step 2** |
| N5 | **P0** / 低 | 动画与绘制 | `MiuixPageUtils.kt:441, 447, 456` | `MiuixModalScrim` 内部参数式 `graphicsLayer(alpha)` 与 `.background(...copy(alpha))` | **P0-6** |
| N6 | **P1** / 低 | 效果与分配 | `ui/component/OrderDetailPresentation.kt:135-137`（注：列表卡片已包 `remember(createdAt)`） | 详情/组详情 `formatOrderTime()` 每次重组新建 `SimpleDateFormat`（改 `DateTimeFormatter` 须动态读 `ZoneId`/`Locale`） | **P1-12** |
| N7 | **P1** / 低 | IO 与 Lazy | `GroupDetailScreen.kt:331, 385-387, 451-454`、`MiuixGroupDetailScreen.kt:1072-1076, 1115-1117, 1187-1190` 等 | 组详情页 Summary 与每项 `GroupOrderItem` 组合期同步解码自定义图标 + 每次重组 `.asImageBitmap()`；`MiuixSingleGroupScreenshot` 同步 `decodeBounds` | **P1-17** |
| N8 | **P1** / 低 | 状态与分配 | `Md3eOrderDetailContent.kt:159`、`MiuixOrderDetailContent.kt:130` | `brandFeatureLabel(order)` 在 `LazyColumn` item 中未 `remember`，每次重组重解 JSON | **P1-15** |
| N9 | **P1** / 中 | 布局与动画 | `MiuixGroupDetailScreen.kt:182-184, 218-222, 963-971, 1052` | 顶栏 `onSizeChanged` 反向写；圆点 `animateDpAsState` 组合读；`StackedScreenshotCard` 每帧新建 `BlurEffect` | **P1-7 / P1-13 / P1-19** |
| N10 | **P1** / 低 | 动画 | `HomeScreen.kt:267-286, 782-803` | 快捷菜单 3 个动画值与底栏/FAB 4 个 Padding 动画在 `HomeScreen` 顶层解包导致整页重组 | **P1-13** |
| N11 | **P1** / 中 | 布局与测量 | `IosLiquidGlassNavigationBar.kt:520-524, 615-616, 691` | `onSizeChanged` 写 `tabWidthPx`/`totalWidthPx` 反向写，`trailingAction` 动画期间整栏逐帧重组 | **P1-6** |
| N12 | **P1** / 中 | 状态与布局 | `SettingsAbout.kt:468-485, 514-540, 556-581, 896` | `MiuixAboutPage` 连续滚动进度组合期解包，滚动 0–176dp 每像素重组整页 | **P1-2** |
| N13 | **P1** / 低 | Lazy 布局 | `CaptureScreen.kt:254-258, 644, 675`、`MiuixCaptureScreen.kt:544, 595, 609, 647, 681, 728, 742, 771` | 多选模式顶层与 `items` 外层直接读 `selectedIds`/`selectedGroupIds`，勾选单卡触发全列表重组 | **P1-11** |
| N14 | **P1** / 低 | Lazy 布局 | `CaptureScreen` / `MiuixCaptureScreen` / `GroupDetailScreen` / `MiuixGroupDetailScreen` | Lazy item 内高频重复读 `CompositionLocal` 与 `viewModel()` | **P1-12** |
| N15 | **P1** / 低 | 布局与测量 | `MiuixGroupDetailScreen.kt:461, 1081`、`Md3eOrderDetailContent.kt:495`、`MiuixOrderDetailContent.kt:421`、`MiuixCaptureScreen.kt:287-298, 871-876` | 对称的 Lazy item 内 `BoxWithConstraints` 及 `MiuixCaptureScreen` 底部悬浮工具栏 `homeToolbarHeightPx` 反向写 | **P1-7 / P1-9** |
| N16 | **P1** / 低 | 自定义 Modifier | `CaptureScreen.kt:2125` | `Modifier.verticalScrollbar` 仍用旧版 `Modifier.composed` 挂在主 `LazyColumn` | **P1-21** |
| N17 | **P1** / 低 | 线程与 IO | `SettingsRecognition.kt:284, 365-370` | 下载成功后主线程调 `NpuSupport.detect`；`keyStore.get(provider)` 主线程加密读取 | **P1-17** |
| N18 | **P2** / 低 | 效果与生命周期 | `FullScreenImageViewer`、`AddOrderBottomSheet`、`PrivacyConsentDialog`、`SettingsNotificationApps`、`SettingsRecognition`、`MiuixCaptureScreen`、`SettingsPromptEditor` | 空 `onDispose` `DisposableEffect`、多处纯同步 `LaunchedEffect`、同 key 双 `LaunchedEffect` | **P2-2** |
| N19 | **P2** / 低 | 生命周期清理 | `MiuixVisualEffectsPolicy.kt:45-46, 223-245`、`CaptureScreen.kt:125-138`、`MiuixCaptureScreen.kt:315-322`、`SettingsScreen.kt:88, 130` | 死 pref 监听、两处空回调 `REFRESH_ORDERS` 广播、`previousPage` 只写未读 | **P2-2 / P2-4** |
| N20 | **P2** / 低 | 局部绘制/规范 | `IosLiquidGlassNavigationBar.kt:661-667`、`SettingsStorage.kt:1192-1200`、`PrivacyConsentDialog.kt:480-483, 661-673`、`OcrDebugComponents.kt:99`、`SettingsScreenshot.kt:126`、`SettingsSponsor.kt:135` | 静态空 `InnerShadow`、`StorageCleanupRow` 背景、隐私逐行 `Regex`、嵌套 `Canvas`、Shizuku 主线程、赞助页 MD3E 阻挡手势线 | **P1-17 / P1-20 / P2-6** |
| N21 | **P-Profile** | 启动 / 布局灰区 | `HyperNoteApp.kt:32-35`、`MiuixHomeScreen.kt:1263-1297` | 冷启动主线程 `NpuDeviceQuery.query()` 与 `MiuixHomeScreen` 底栏 `navigationBarMeasurement` 测量链 | **PP-12 / PP-13** |
