# QNN Runtime 产物说明（PP-OCRv6 Tiny det）

PP-OCRv6 Tiny det 的固定输入为 `x [1,3,2688,1216]`，输出为 `fetch_name_0 [1,1,2688,1216]`，均为 float32。所有运行库统一使用 QAIRT SDK **2.51.0.260929**。V68–V81 的模型由 QAIRT 2.50 编译，V85 的模型由 QAIRT 2.51 编译。

---

## 1. 目录结构

```
qnn-runtime/
├── General/                      # QAIRT 2.51 通用主机侧库
│   ├── libQnnHtp.so
│   └── libQnnSystem.so
├── V68/  det_ctx.onnx  libQnnHtpV68Skel.so  libQnnHtpV68Stub.so
├── V69/  det_ctx.onnx  libQnnHtpV69Skel.so  libQnnHtpV69Stub.so
├── V73/  det_ctx.onnx  libQnnHtpV73Skel.so  libQnnHtpV73Stub.so
├── V75/  det_ctx.onnx  libQnnHtpV75Skel.so  libQnnHtpV75Stub.so
├── V79/  det_ctx.onnx  libQnnHtpV79Skel.so  libQnnHtpV79Stub.so
├── V81/  det_ctx.onnx  libQnnHtpV81Skel.so  libQnnHtpV81Stub.so
└── V85/  det_ctx.onnx  libQnnHtpV85Skel.so  libQnnHtpV85Stub.so
```

设备端在 `filesDir/npu_libs/arm64-v8a/` 平铺四个 `.so`。主机侧库从 `General/` 根目录取，Stub 与 Skel 从本机 `V<arch>/` 取。`libQnnHtp.so` 为 4,158,224 B，`libQnnSystem.so` 为 4,125,232 B。

模型按 HTP 架构分发，存入 `filesDir/models/npu/ctx/<arch>/det_ctx.onnx`。骁龙 8 Elite Gen 6（SM8950）和骁龙 8 Elite Extreme Gen 6（SM8975）共用 `V85/det_ctx.onnx`。

运行库来自高通 SDK 的 `lib/aarch64-android/` 和 `lib/hexagon-v<arch>/unsigned/`，原样供澎湃记运行时加载，适用 SDK 中的 Qualcomm AI Stack License。各模型的算子、计算量和基准见 [V85 模型对比](../docs/npu-v85-models.md)。[高通 SoC 支持表](https://docs.qualcomm.com/nav/home/QNN_general_overview.html?product=924033590759186372) [QAIRT SDK 下载页](https://softwarecenter.qualcomm.com/catalog/item/Qualcomm_AI_Runtime_Community?osArch=Any&osType=All&version=2.51.0.260929)

---

## 2. 各架构的 ctx 与体积

| 架构 | 代表 SoC | soc_id | det_ctx.onnx | Skel | Stub |
|---|---|---|---|---|---|
| V68 | SM8350 / SA8295 | 39 | 4,365,238 B | 12,984,164 B | 795,168 B |
| V69 | SM8450 | 36 | 4,365,238 B | 13,027,556 B | 795,168 B |
| V73 | SM8550 | 43 | 3,869,622 B | 13,018,320 B | 802,632 B |
| V75 | SM8650 | 57 | 3,869,622 B | 12,997,844 B | 802,632 B |
| V79 | SM8750 | 69 | 3,709,878 B | 13,215,784 B | 802,632 B |
| V81 | SM8850 | 87 | 3,963,830 B | 14,198,532 B | 827,056 B |
| V85 | SM8950 | 113 | 4,342,140 B | 14,049,836 B | 875,568 B |

QAIRT 2.51 的 `qnn-context-binary-utility` 已成功解析七份现有 ctx，并确认各自的 `dspArch`。外层 ONNX 结构及固定 float32 输入输出也已校验。

---

## 3. 版本绑定（关键约束）

高通说明 QNN context 可由生成时使用的 QAIRT 版本和更新版本读取。本仓库的 V68–V81 模型沿用 QAIRT 2.50 产物，全部设备下载配套的 QAIRT 2.51 运行库。2.51 的桌面工具已验证模型可解析，整图 HTP 执行仍需在对应设备上验证。[高通兼容性说明](https://workbench.aihub.qualcomm.com/docs/hub/api.html#qualcomm-ai-engine-direct-options)

升级后的应用会按新长度校验运行库。已有合格模型可复用，旧版运行库可从设置中的 NPU 开关重新下载。仍校验 2.50 文件大小的旧 APK，在 `Dev` 下载源切换后需要升级应用才能首次下载或重新下载运行库。

### 历史真机记录

| 组合 | 结果 |
|---|---|
| ctx 2.50 (blob 4.0.5) + 运行库 2.42 | ✗ `Failed to create context from binary. Error code: 5000` |
| ctx 2.50 (blob 4.0.5) + 运行库 **2.50** | ✓ `backend=NPU strict=true` |
| ctx 2.42 (blob 3.3.4) + 运行库 2.42 | ✓ `backend=NPU strict=true` |

错误码 `5000` 对应 `QNN_MIN_ERROR_CONTEXT`（`QnnCommon.h:81`）。

---

## 4. 数值一致性（与 demo 实测对齐）

- **精度语义**：QNN HTP 要求图 IO 为 **float32**，内部自动以 fp16 数学执行、输出转回 float32
  （官方文档：`QNN HTP Precision`，`QNN_HTP_GRAPH_CONFIG_OPTION_PRECISION` 自 2.35 起废弃）。
  本 ctx 的 `x` / `fetch_name_0` 均为 `QNN_DATATYPE_FLOAT_32`，与 demo 端侧编译产物一致。
  转换时**没有**传 `--float_bitwidth 16`——若传了会得到 `FLOAT_16` 的图 IO，与 app 的 float32 输入不匹配。
- **逐元素比对**（同一输入，demo 原生 ctx vs 本离线 ctx，均在真机 HTP 上执行）：

  | 指标 | 数值 |
  |---|---|
  | 输出元素总数 | 3,268,608 |
  | 完全相等 | 3,268,600（**99.9998%**） |
  | 最大绝对差 | 0.000488281308 = **恰好 1 个 fp16 ULP（2⁻¹¹）** |
  | 平均绝对差 | 1.2e-09 |

  残余差异来自 fp16 加法结合序，硬件决定、不可消除。

---

## 5. QAIRT 2.50 历史真机验证（小米 houji / SM8650 / HTP v75）

使用当时的 2.50 运行库和 `V75/det_ctx.onnx` 启动 demo 后的记录如下。

```
NpuSupport: ADSP_LIBRARY_PATH -> /data/user/0/com.paddle.ocr.demo/files/npu_libs/arm64-v8a
ORTSessionManager: [det] 以缓存的 context 作为模型加载:.../det_b141f13a1e53_ctx.onnx
adsprpc: Successfully opened file .../npu_libs/arm64-v8a/./libQnnHtpV75Skel.so
adsprpc: remote_handle64_open: ... file:///libQnnHtpV75Skel.so?qnn_2_50_0_skel_handle_invoke ... domain 3
ORTSessionManager: 会话就绪 backend=NPU strict=true detShape=1, 3, 2688, 1216 耗时=363ms
                   note=NPU(HTP v75,仅 det 在 HTP 上;rec 留在 CPU 以保精度与速度)
```

`strict=true` 表示 `session.disable_cpu_ep_fallback=1` 下整图仍落在 HTP——零算子回落 CPU。

---

## 6. V68–V81 EPContext 外壳结构

`det_ctx.onnx` 是标准 ORT **EPContext** 模型，结构逐字段复刻真机产物：

```
ir_version = 13
graph.input  = x            float32 [1,3,2688,1216]
graph.output = fetch_name_0 float32 [1,1,2688,1216]
单节点 EPContext (domain=com.microsoft)
  main_context      = 1
  source            = 'QNNExecutionProvider'
  embed_mode        = 1
  max_size          = 0
  ep_cache_context  = <裸 context binary>
  partition_name    = 节点名
  ep_sdk_version    = 'v2.50.0.260828221209'
```

ORT 侧无需改代码：`libQnnSystem.so` 负责读取，加载方式与 demo 原有 ctx 完全相同。

---

## 7. 16 KB 页对齐

| 文件 | LOAD 对齐 |
|---|---|
| `libQnnHtp.so`、`libQnnSystem.so`、全部 `*Stub.so` | `0x4000` ✓ |
| 全部 `*Skel.so` | `0x1000` ⚠ |

Skel 由 **DSP 进程**（`cdsprpcd`）按路径打开，不经过 app 链接器，`0x1000` 无影响。

---

## 8. V68–V81 复现命令

```powershell
# 1) onnx -> DLC（保持 float32，勿加 --float_bitwidth 16）
python <SDK>/bin/x86_64-windows-msvc/qairt-converter `
  --input_network det.onnx --output_path det_fp32.dlc `
  --export_format DLC_DEFAULT -d x 1,3,2688,1216

# 2) DLC -> context binary（按 SoC 指定，dsp_arch 与 soc_id 同时给）
#    config: { "graphs":[{"graph_names":["det_fp32"]}],
#              "devices":[{"dsp_arch":"v75","soc_id":57}] }
qnn-context-binary-generator.exe `
  --backend <SDK>/lib/x86_64-windows-msvc/QnnHtp.dll `
  --dlc_path det_fp32.dlc --binary_file ctx_v75 `
  --config_file be_cfg.json --output_dir out

# 3) 校验真实架构
qnn-context-binary-utility.exe --context_binary ctx_v75.bin --json_file info.json

# 4) 封装 EPContext（脚本已备）
python wrap_epctx.py
```

关键坑：`soc_id` **会覆盖** `dsp_arch`，两者必须属于同一架构，否则产物 `dspArch` 与预期不符
（例如 v68 配 SM8550=43 会得到 v73）。转换脚本与校验脚本见 `D:\qairt\build\`。

## 9. V85 复现命令

在 Windows x64 的 QAIRT 2.51 Python 环境中运行。`$sdk` 指向解压后的 SDK 根目录，`$work` 是工作区外的临时目录，命令从仓库根目录执行。共享模型以 SM8950（SoC ID `113`）为编译目标。[高通主机离线编译指南](https://github.com/qualcomm/qai-appbuilder/blob/main/tools/skills/qai-runner-skill/references/host_context_binary_gen.md)

```powershell
. "$sdk/bin/envsetup.ps1"
$bin = Join-Path $sdk 'bin/x86_64-windows-msvc'
$lib = Join-Path $sdk 'lib/x86_64-windows-msvc'
$source = 'app/src/main/assets/models/ppocrv6_tiny/det/inference.onnx'
$dlc = Join-Path $work 'det_fp32.dlc'
python "$bin/qairt-converter" --input_network $source --output_path $dlc `
  --export_format DLC_DEFAULT --source_model_input_shape x '1,3,2688,1216'

$htpConfig = Join-Path $work 'htp-v85.json'
$backendConfig = Join-Path $work 'backend-v85.json'
@{ devices = @(@{ soc_model = 113 }) } |
    ConvertTo-Json -Depth 4 | Set-Content $htpConfig -Encoding ascii
@{ backend_extensions = @{
    shared_library_path = Join-Path $lib 'QnnHtpNetRunExtensions.dll'
    config_file_path = $htpConfig
} } | ConvertTo-Json -Depth 4 | Set-Content $backendConfig -Encoding ascii

& "$bin/qnn-context-binary-generator.exe" --backend "$lib/QnnHtp.dll" `
  --dlc_path $dlc --binary_file SM8950 --config_file $backendConfig --output_dir $work
& "$bin/qnn-context-binary-utility.exe" --context_binary "$work/SM8950.bin" `
  --json_file "$work/SM8950.json"
```

高通编译器按 `soc_model` 推导 `dspArch=85`。用 utility 生成的 JSON 核对 SoC ID、图名 `det_fp32` 和张量信息，再用 ONNX Runtime 包装工具的 `generate_wrapper_onnx_file` 内嵌 context。外层为 IR 13、标准 opset 14 和 `com.microsoft` opset 1，`embed_mode=1`、`source=QNNExecutionProvider`、`main_context=1`、`partition_name=det_fp32`、`max_size=0`，输入输出保持 float32。校验外层 ONNX 和内嵌字节后，存到 `V85/det_ctx.onnx`。[ONNX Runtime 包装工具](https://github.com/microsoft/onnxruntime/blob/main/onnxruntime/python/tools/qnn/gen_qnn_ctx_onnx_model.py)
