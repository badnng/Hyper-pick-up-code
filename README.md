# Hyper Pick-up Code （澎湃记）🍴

**本项目采用 AI 辅助开发，由维护者负责代码审阅、功能测试及持续维护。**
<p align="left">
  <img src="https://img.shields.io/badge/Android-15%2B-3DDC84?style=flat&logo=android&logoColor=white" />
  <img src="./README/jetpack-compose.svg" alt="Jetpack Compose 1.13.0" />

  <img src="https://img.shields.io/github/stars/badnng/Hyper-pick-up-code?style=flat" />

  <img src="https://img.shields.io/github/forks/badnng/Hyper-pick-up-code?style=flat" />

  <img src="https://img.shields.io/github/downloads/badnng/Hyper-pick-up-code/total?style=flat" />

  <!-- Release 版本 -->
  <img src="https://img.shields.io/github/v/release/badnng/Hyper-pick-up-code?style=flat" />

  <!-- Build 状态（需要 GitHub Actions） -->
  <img src="https://img.shields.io/github/actions/workflow/status/badnng/Hyper-pick-up-code/Build%20and%20Release.yml?style&label=Build" />
</p>

> 🚀 快速 · 🔒 隐私 · ⚡ 离线  
> 一个专注于 **取餐码 / 取件码识别** 的高效 Android 生活工具

---

## 项目简介

**澎湃记** 是一款面向 Android 15 及更高版本的本地识别工具

从截图、分享图片、通知和文本中提取并管理外卖取餐码、快递取件码等信息

应用使用 PP-OCRv6 Tiny 与 ONNX Runtime 进行本地文字识别，并通过 ML Kit 处理条码内容

相比依赖云端识别的方案，本应用**完全本地运行**，具备：

-  更快的识别速度  
-  更高的隐私安全  
-  核心识别无需网络

虽然支持离线运行，但同时也支持了在线识别功能

需要 **同意使用协议** 才可开放在线功能


---

## App 内 UI 展示（Miuix）
<table>
  <tr>
    <td><img src="./README/1.png" width="200" alt="01"></td>
    <td><img src="./README/2.png" width="200" alt="02"></td>
    <td><img src="./README/3.png" width="200" alt="03"></td>
    <td><img src="./README/4.png" width="200" alt="04"></td>
  </tr>
  <tr>
    <td><img src="./README/5.png" width="200" alt="05"></td>
    <td><img src="./README/6.png" width="200" alt="06"></td>
    <td><img src="./README/7.png" width="200" alt="07"></td>
    <td><img src="./README/8.png" width="200" alt="08"></td>
  </tr>
  <tr>
    <td><img src="./README/9.png" width="200" alt="09"></td>
    <td><img src="./README/10.png" width="200" alt="10"></td>
    <td><img src="./README/11.png" width="200" alt="11"></td>
    <td><img src="./README/12.png" width="200" alt="12"></td>
  </tr>
</table>

---

### 运行要求

- Android 15+（API 35+）
- 64 位 ARM 设备（arm64-v8a）
- 部分截图方式需要 MediaProjection、Shizuku 或 Root 权限
- 通知、短信和无障碍触发方式需要用户单独授权

---

## 项目相关结构

详见 [AGENTS.md](./AGENTS.md)

## ✨ 核心特性

### 🔍 智能识别
- PP-OCRv6 Tiny 本地多语言文字识别
- ML Kit 条码与二维码扫描
- 自动提取取餐码、取件码和快递单号
- 支持从单张图片中识别多个号码
- App自己有一份内置规则并支持自定义识别规则

### 🔒 隐私优先
- 离线时所有数据仅在本地处理
- App自身 无论如何都不上传任何用户信息（Server Less），即便你同意了协议，同意协议后，整体的识别数据都会经过你同意的API端点进行处理，具体详见协议 5.4 传输路径和接收方 和 5.6 第三方的独立处理 一栏
- 无埋点 / 无追踪

### ⚡ 多入口触发
- 📸 截图识别
- 📤 分享识别
- ✂️ 划词识别
- 🔘 快捷开关（磁贴）
- 🔊 无障碍双音量键快捷触发
- 🔔 通知识别与应用范围管理
- 💬 短信识别

### 🖼️ 截图方式
- 系统 MediaProjection 截图
- Shizuku 特权截图
- Root 截图备用方案

### 🎨 现代 UI
- 默认使用 Miuix UI
- 可切换 Material 3 Expressive UI
- 两套 UI 使用各自的组件与配色设置
- 支持跟随系统、深浅色与莫奈取色
- Miuix 支持默认和 iOS-like 悬浮底栏
- 针对手机、大屏和折叠设备调整设置与底栏布局
- 首次启动提供完整的 OOBE 初始设置引导

### 📦 本地管理
- Room 本地数据库保存识别记录和分组
- 支持记录分组、完成状态和定时通知
- 支持数据备份、恢复、日志导出和空间清理

## 🙏 致谢

感谢以下开源项目及其贡献者：

- [Jetpack Compose](https://developer.android.com/jetpack/compose) - Android 声明式 UI 框架
- [Miuix](https://github.com/compose-miuix-ui/miuix) - Miuix UI 组件、效果与设计实现
- [HyperCeiler](https://github.com/ReChronoRain/HyperCeiler) - OOBE 视觉效果与动画实现参考，详细归属见 [NOTICE](./NOTICE)
- [PaddleOCR](https://github.com/PaddlePaddle/PaddleOCR) - PP-OCRv6 Tiny 模型与 Android 部署实现
- [Google ML Kit](https://developers.google.com/ml-kit) - 设备端条码识别
- [Shizuku](https://github.com/RikkaApps/Shizuku) - 系统 API 权限能力
- [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) - 液态玻璃与模糊效果参考
- [ZXing](https://github.com/zxing/zxing) - 二维码相关能力
- [Room](https://developer.android.com/training/data-storage/room) - 本地数据库
- [Coil](https://coil-kt.github.io/coil/) - Compose 图片加载
- [Melox](https://github.com/Inefy-03/Melox) - 存储空间柱状图UI相关实现

同时感谢所有提交反馈、规则和代码贡献的用户与开发者们

---

## 📄 开源许可

本项目当前整体以 [GNU Affero General Public License v3.0](./LICENSE)（AGPL-3.0-only）分发，允许使用、修改、赞助、收费服务及商业分发。

分发修改版，或通过网络向用户提供修改版功能时，必须依照 AGPL 提供对应源码并保留许可证与归属声明。

“澎湃记”、Hyper Note 及项目 Logo 用于标识官方项目。第三方修改版或商业分发版必须明确标注为非官方版本，不得暗示获得官方背书。

OOBE 中移植和改编的 HyperCeiler 内容详见 [NOTICE](./NOTICE)。

---

## ❤️ 赞助

感谢您使用我的项目，项目制作花费的时间精力很大
如果您觉得这个项目对您有帮助，欢迎赞助支持！🙏

**官方版本免费提供；赞助是自愿支持，不会购买专有授权。**

第三方可以依照 AGPL 进行商业使用和商业分发，但必须开放对应源码、保留归属信息并明确标注为非官方版本。

本项目采用 AI 辅助开发，由维护者负责代码审阅、功能测试及持续维护。

部分 UI 与动画参考来源见应用致谢和 [NOTICE](./NOTICE)。

<p align="center">
  <img src="./README/Alipay.jpg" width="30%" />
  <img src="./README/Wechat.png" width="50%" />
</p>
