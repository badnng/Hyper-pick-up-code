# AGENTS.md

## 工作约束

- 使用中文交流。只修改请求范围内的功能，不顺带重构；除非用户明确要求，不自动编译、安装或运行完整构建。
- 本地 `GRADLE_USER_HOME` 固定为 `D:\GradleCache`。严禁在仓库内新建缓存目录、临时克隆或临时脚本；临时文件放仓库外并及时清理。
- 依赖版本统一改 `gradle/libs.versions.toml`。`app/libs/` 下的 ONNX Runtime QNN、OpenCV、Xiaomi Wearable AAR 是实际构建输入，不要擅自替换成 Maven 版本。

## 项目边界与识别链路

- 主源码在 `app/src/main/java/com/Badnng/moe`（包名中的 `Badnng` 大小写不能改）。`:app` 是 Android 应用；`:baselineprofile` 只是需要连接设备的 Baseline Profile 生成模块。
- `app/wear` 是独立的 Vela/npm 手表工程，不是 Gradle 模块。仓库根的 `package.json` 是占位文件，不要在根目录用 `npm test` 代替测试。
- Android 入口为 `HyperNoteApp` 与 `activity/MainActivity.kt`。截图、分享/导入图片、划词、通知、短信最终都经 `recognition/RecognitionRouter.kt` 选择在线或离线识别，并保留在线失败后的离线回退及诊断元数据。
- 新增关键词或正则优先改 `app/src/main/assets/default_rules.json`；只有 JSON 规则表达不了时才改规则引擎。识别逻辑变更须检查上述全部触发方式，不能只验证识屏，并补充 `app/src/test/.../rules` 或 `recognition` 下的聚焦测试。
- Room 实体、迁移都在 `data/db/`。改 schema 必须递增 `@Database.version`、在 `OrderDatabase.getDatabase()` 注册迁移，并扩展 `OrderDatabaseMigrationTest`；新增列/表使用 `PRAGMA table_info()` 等存在性检查，保证重复迁移不崩溃。`OrderEntity.groupId` 必须保持 `Long?`，与 `OrderGroup.id: Long` 一致。

## 构建与聚焦验证

需要 JDK 21 和 Android SDK `platforms;android-37.2`（`compileSdk = 37`、`compileSdkMinor = 2`）；应用仅支持 Android 15+ / arm64-v8a。CI 的 APK 签名校验固定使用 Build Tools 36.1.0。

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
./gradlew :app:testDebugUnitTest
./gradlew :app:testDebugUnitTest --tests "com.Badnng.moe.rules.LuckinQrRuleTest"
./gradlew :app:connectedDebugAndroidTest
python -B -m unittest discover -s .github/scripts -p 'test_*.py'
```

- JVM 测试依赖 `app/build.gradle.kts` 中真实的 `org.json:json`；不要移除它，否则协议解析测试会撞 Android SDK 的 “not mocked” 桩。
- 仪器化测试需要已连接的 Android 15+ arm64 设备，NPU/QNN 用例需要真机。严禁调用 `NpuLibLoader.clear()` 制造缺资源场景（会删除用户真机已下载的 QNN 运行时）；JUnit 4 测试方法使用块体，不要写 `= runBlocking { ... }` 而意外返回非 `Unit`。
- 本地签名读取 `local.properties` 的 `key.store.path`、`key.store.password`、`key.alias`、`key.alias.password`，或环境变量 `KEY_STORE_PATH`、`STORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`。没有 keystore 时 Release 构建保持未签名。
- Release 开启 R8 与资源压缩。`app/proguard-rules.pro` 中 ML Kit、PaddleOCR、ONNX Runtime、OpenCV、Xiaomi Wearable 及 Widget 反射入口的 keep 规则是运行时要求，不能当作冗余规则清理。

## Compose / Miuix 红线

- 跨 MD3E/Miuix 共享的组件通过 `LocalAppUi.current` 调用；扩展 `AppUi` 时必须同时实现 `miuixAppUi` 和 `md3eAppUi`。Miuix 已是独立实现，不是 MD3E fallback；共享页面不要写死其中一套组件。
- 背景采样使用 `rememberMiuixBackdrop()` / `MiuixPageBackdropBox`，保留其 RenderEffect、RuntimeShader 和降级判断。`layerBackdrop(backdrop)` 与消费同一 backdrop 的 `textureBlur`/玻璃浮层不得处于同一采样子树；遮罩、底栏等应作为采样内容的兄弟节点，避免递归渲染。
- `GlassBottomSheet` 保留 `Modifier.miuixBottomSheetBlurTracker()`，由 layout 阶段写入 `BlurState.progress`，卸载自动清零。不要改回手工 `Animatable` + `snapshotFlow` 同步，也不要在 `onDismissFinished` 重复调用 `BlurState.hide()`；`MainActivity` 的 Widget `OPEN_HOME` 兜底是唯一额外 `hide()`。
- 透明度/颜色动画使用 `defaultEffectsSpec`，尺寸/位置动画使用 `defaultSpatialSpec`，不要按 Kotlin 泛型机械互换。交互反馈沿用 `haptic_enabled` 偏好和 `HapticFeedbackType.LongPress`；按钮圆角统一 15.dp。
- 每页保持手势线沉浸。若底部被挡住，先移除外层 `Column` 上覆盖导航栏区域的 `windowInsetsPadding`，把底部 inset 放进 `LazyColumn` 的 `contentPadding` 或末尾 Spacer。除非用户要求，不顺带调整大屏/折叠屏适配。
- `CorePalette` 的混淆字段含义固定为 `a1`=primary、`a2`=secondary、`a3`=tertiary、`n1`=neutral、`n2`=neutralVariant。

## 手表端 `app/wear`

修改前先读 `app/wear/doc/.claude/CLAUDE.md` 和 `app/wear/doc/.claude/rules/vela-platform.md`（该 doc 目录为本机生成且被 Git 忽略，若存在）。硬约束：只用 Vela 白名单组件与 `@system` API，API 须在 `src/manifest.json` 的 `features` 声明；禁止第三方应用框架/库，构建只用 aiot-toolkit；`.ux` 模板仅一个根节点；API 调用处理 `fail`；`onDestroy` 清理定时器和监听；CSS 仅扁平 class 选择器且页面不能横向溢出。

```bash
cd app/wear
npm ci
npm run build
npm run release
```

`npm run lint` 会对 `src/` 的 `.ux`/`.js` 执行 ESLint `--fix`，不是只读检查。正式发布 RPK 需要 Git 忽略的 `sign/release/certificate.pem` 与 `private.pem`；手机与手表包名/签名必须一致。

## CI 与发布

- `.github/workflows/CI.yml` 和 tag 发布共用 `.github/actions/build-android-release/action.yml`。交付包链路只运行 Python 脚本测试和 `:app:assembleRelease`，不运行 Android 单元测试，也不存在可依赖的 `testReleaseUnitTest` 步骤；相关改动需在本地做聚焦验证。
- `.github/workflows/Build and Release.yml` 仅在推送 `v*` tag 时发布 APK + 手表 RPK。发布前递增 `app/build.gradle.kts` 的 `versionCode`；不要移动或覆盖已发布 tag。
- tag 后缀决定更新通道：`-Dev`、`-alpha`、`-beta`、`-rc`、`-preview` → Dev；`-DevUI` → DevUI；其余 → Stable（同时更新 Dev）。`Stable.json`、`Dev.json`、`DevUI.json` 由 `.github/scripts/build_metadata.py` 在 Release 附件发布成功后更新，CI 普通构建不写这些文件。
