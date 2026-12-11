# 澎湃记 Compose 性能优化｜真机自测清单

> 当前状态：**代码已全部写入工作区，未提交**。主控只做了离线编译与 JVM 单测，**没有连接手机、没有安装 APK、没有跑 Macrobenchmark / Perfetto**。本清单由你实测后，才能把对应项从「代码已改」改成「已验收」。

## 0. 主控已完成的离线验证

- `:app:compileDebugKotlin`：通过
- `:app:compileDebugAndroidTestKotlin`：通过（含基准种子）
- `:baselineprofile:compileNonMinifiedReleaseJavaWithJavac`：通过
- `:app:testDebugUnitTest`：181 个测试，179 通过；仅以下 **2 个既有失败**，与本次优化无关：
  - `OcrReadingOrderTest.removesRecognitionResultsBelowNinetyThreePercent`
  - `SimpleRuleTemplateCompilerTest.ambiguousPickupLabelUsesFoodContextButExplicitParcelLabelStaysExpress`

---

## 1. 先跑基础安装与冒烟

```bash
./gradlew installDebug
```

依次检查：

- [ ] 冷启动不卡在 OOBE / 隐私弹层；首次安装按正常流程同意后即可进主页。
- [ ] MD3E 与 Miuix 各启动一次，主页、详情、设置、关于、存储、规则中心都能打开。
- [ ] 深浅色、纯黑、Monet 开关切换后配色不异常。
- [ ] 每个页面底部手势线仍沉浸，没有被外层 padding 挡住。

---

## 2. 0A 固定数据与 Baseline Profile

手机打开 USB 调试并连接后执行。

### 2.1 写入固定种子

```bash
./gradlew :app:connectedDebugAndroidTest -P android.testInstrumentationRunnerArguments.benchmarkFixtureAction=seed
```

预期：120 条独立订单 + 12 个分组 × 4 条成员订单；`auto_group_enabled=false`；OOBE 记为已完成。重复执行 seed 应幂等，不再出现 `UNIQUE constraint failed: orders.id`。

### 2.2 跑基准 / 生成 Baseline Profile

```bash
# 跑 baselineprofile 模块全部测试（含启动与列表滚动场景）
./gradlew :baselineprofile:connectedNonMinifiedReleaseAndroidTest

# 只跑 Baseline Profile 生成器时使用
./gradlew :baselineprofile:connectedNonMinifiedReleaseAndroidTest -P android.testInstrumentationRunnerArguments.class=com.Badnng.moe.baselineprofile.BaselineProfileGenerator

# 收集生成结果
./gradlew :baselineprofile:collectNonMinifiedReleaseBaselineProfile
```

- [ ] 记录启动、列表滚动等场景的耗时与帧数据；首轮先 dry-run，正式对比再按方案跑 10 次。
- [ ] 确认生成应用自己的 `baseline-prof.txt`，而不是只跑完测试没有产物。
- [ ] QuickView 场景如需补测，必须走通知栏端到端或新增 benchmark-only alias；`OrderQuickViewActivity` 是 `exported=false`，不能直接外部启动。

### 2.3 清理种子（只删基准数据）

```bash
./gradlew :app:connectedDebugAndroidTest -P android.testInstrumentationRunnerArguments.benchmarkFixtureAction=cleanup
```

- [ ] 只删除 `compose-benchmark-order-*`、基准分组与 `filesDir/compose-benchmark`，真实用户订单不受影响。

---

## 3. 主屏 / 导航（MD3E + Miuix）

### 列表与多选

- [ ] 长列表快速滚动、滚动到底/回顶，卡片不闪、不错位；自定义滚动条位置、宽度、圆角、透明度与旧版一致。
- [ ] 多选进入/退出、全选、取消全选、完成、删除、合并为组都正常；勾选时只有相关卡片/选择栏更新，不整屏闪动。
- [ ] `contentType` 加入后，订单/订单组/表头/空态/占位项没有复用错乱。

### Miuix 底部悬浮工具栏

- [ ] 待取页短列表、长列表、滚动到底、工具栏随滚动隐藏/显示、编辑模式切换时，最后一个订单都不会被工具栏挡住。
- [ ] `useFloatingNavBar` 开/关、详情返回、横竖屏/小窗下底部留白无跳变（首帧可能使用回退高度，随后应稳定）。

### 二维码

- [ ] MD3E、Miuix、通知栏 QuickView 三处二维码都能生成并被扫码识别。
- [ ] 首次打开未命中缓存时只有同尺寸占位，不出现白框或布局跳动；第二次打开应第 0 帧直出。
- [ ] 200px QuickView 与 512px 主页二维码互不覆盖缓存。

### 定时通知

- [ ] 给订单/订单组设置定时后按钮立即变为已定时；取消后恢复。
- [ ] 到点触发 `ACTION_SCHEDULED_NOTIFICATION_FIRED` 后，只更新对应卡片。
- [ ] 在定时状态扫描尚未完成时快速设置/取消，最终状态不被旧扫描覆盖（`scheduledSyncVersion` 防竞态）。
- [ ] P0-3 专项：55–59 分、23:55–23:59 设置 5 分钟后提醒，时/分与跨日进位正确。

### 预测返回与顶栏

- [ ] 主页、规则页、设置页预测返回时缩放/位移/圆角/1dp 边框跟手；MD3E 与 Miuix 边框透明度语义保持原样。
- [ ] 顶栏滚动背景随 `overlappedFraction` 渐变，文字/图标颜色不回退，折叠过程无跳动。
- [ ] Miuix 顶栏返回按钮在滚动 0.18–0.52 区间不整页重组；玻璃底座出现/消失与旧版一致。
- [ ] 液态导航栏拖拽、按下、选中指示胶囊与内部镜像 Row 位置正确。

---

## 4. 详情 / 图片 / 设置

### 详情与组详情

- [ ] 自定义品牌图标首帧不闪；保存/删除自定义图标后，`iconRevision` 能触发刷新。
- [ ] 截图比例在冷缓存时可能有一次回退后修正；确认不会持续跳动、不会被裁错。
- [ ] 订单详情、组详情单图在竖屏/横屏/小窗/大字号下尺寸与旧版一致。
- [ ] 打开详情不再提前导出 Keystore/构建诊断报告；点「复制诊断报告」后内容完整。
- [ ] 修改系统时区/语言后，订单时间按调用时区与 Locale 显示。
- [ ] `MiuixGroupScreenshotStack` 的 `BoxWithConstraints` 是**有意保留**，重点回归堆叠滑动与缩放。

### 关于页（P1-2）

- [ ] Miuix 关于页滚动 0–176dp：只有微型顶栏标题颜色渐变，整页不逐像素重组。
- [ ] 滚到底部无整屏空白、无 reserve item 造成的异常；头部折叠能完整走完。
- [ ] 版本号淡出后点击阈值仍正确；返回按钮不随标题一起淡出。

### 存储圆柱（P0-2 Step 1 + Step 2）

- [ ] 从首段按住拖到末段不断触；跨段选择、水平拖动中断、点击空白清空选中均正常。
- [ ] 扫描态 `p=0` 的薄圆盘、`p=0→1` 升起动画、`p=1` 各段比例与最小段高和旧版截图一致。
- [ ] 选中引导线端点始终指向图例圆点；页面滚动后仍贴合。
- [ ] 图例位置、选中 alpha 动画、深浅色/MD3E/Miuix 渐变观感一致。
- [ ] Perfetto 确认填充与 alpha 动画期间不逐帧重组、不每帧新建 Path/Brush。

### 其它设置

- [ ] 隐私文档首次打开即有正文，不等弹层展开才开始读文件。
- [ ] 赞助页图片正常显示，底部手势线不被 `windowInsetsPadding` 挡住。
- [ ] 规则中心自定义图标增删改后缓存正确失效；通知应用图标后台加载且列表不卡。
- [ ] NPU 检测、Keystore 读取期间主线程不卡；开关状态与错误提示正常。
- [ ] Prompt 编辑器输入后切后台/强杀不丢字（150ms 防抖 + ON_PAUSE flush）。

---

## 5. 四路识别回归（必须覆盖）

按 **识屏 / 分享图片 / 文本选择 / 手动导入** 四种触发方式，分别覆盖：

- [ ] 在线识别与离线识别；
- [ ] MD3E 与 Miuix；
- [ ] 餐饮取餐码、快递单号、多码截图、无有效码截图；
- [ ] 手动导入 4000×3000 大图时主线程无明显卡顿，临时 Bitmap 能回收；
- [ ] 识别后端优先级、结果顺序、去重、字段映射与保存路径与旧版一致。

---

## 6. 需要补 Profile 证据才能验收的项

- [ ] Layout Inspector：关于页滚动、顶栏返回按钮、主屏多选、存储圆柱填充期间的重组范围。
- [ ] Perfetto：手动导入大图、详情首帧、列表快速滚动、存储圆柱动画。
- [ ] Macrobenchmark：启动与主列表滚动，优化前后同设备、同种子、同场景对比。
- [ ] PP 项（含 `StackedScreenshotCard` BlurEffect 复用）必须先有 Profile 证据再立项，不得凭推测标收益。

测完后把失败项按「页面 / UI 模式 / 操作步骤 / 预期 / 实际 / 截图或 Trace」记录，我再按项返工。
