# 骁龙 8E6 / 8EE6 的 PP-OCRv6 Tiny 转换与基准

PP-OCRv6 Tiny 的 det 模型检测文本区域，rec 模型识别检测到的文字。NPU 检测图使用固定输入 `x [1,3,2688,1216]`，输出 `fetch_name_0 [1,1,2688,1216]`，输入输出均为 float32。以下算量使用该输入尺寸直接计算原始 det 图。rec CPU 路径使用原始动态宽度 ONNX。

## V85 模型产物

8E6（SM8950）和 8EE6（SM8975）都使用 Hexagon V85，按架构加载同一份 [V85 检测模型](../qnn-runtime/V85/det_ctx.onnx)。共享模型使用高通 QAIRT 2.51.0.260929 从原始 det 编译，代表 SoC 为 SM8950。用户反馈共用方式实测正常。[高通 SoC 支持表](https://docs.qualcomm.com/nav/home/QNN_general_overview.html?product=924033590759186372)

| 分发文件 | 编译目标 | 模型体积 | 相对原始 det |
|---|---|---:|---:|
| `V85/det_ctx.onnx` | SM8950（SoC ID 113） | 4,342,140 B | 2.44 倍 |

模型的 SHA-256 为 `5f37d3decc7b89baa5ecdd0a5ecd7b4809fc771d909a013c446c1d8e56f144e3`。`onnx.checker` 校验通过。外层为一个 `com.microsoft::EPContext` 节点，内嵌普通 QNN context，格式版本 `4.0.6`，由 SDK `v2.51.0.260929181845` 生成。高通 utility 验证了 V85 和 float32 输入输出。[ONNX Runtime EPContext 规范](https://onnxruntime.ai/docs/execution-providers/EP-Context-Design.html)

设备端存到 `filesDir/models/npu/ctx/85/det_ctx.onnx`。QAIRT 2.51 主机侧库来自 `General/` 根目录，Stub 与 Skel 来自 `V85/`。分发路径与复现步骤见 [QNN Runtime 产物说明](../qnn-runtime/README.md)。

## 原模型与算子

源文件位于 `app/src/main/assets/models/ppocrv6_tiny/`。参数元素数为 ONNX initializer 的形状乘积之和。这两个文件的 initializer 均为 float32。

| 原模型 | 文件体积 | ONNX 节点数 | 算子类型数 | initializer 数 | 参数元素数 |
|---|---:|---:|---:|---:|---:|
| `det/inference.onnx` | 1,780,590 B | 242 | 14 | 169 | 428,420 |
| `rec/inference.onnx` | 4,462,639 B | 219 | 16 | 120 | 1,104,524 |

- det 的 SHA-256 为 `193bab7a04fca699a6c82e6abb5b81bdb28177f0abd4062552b04908dafb19f8`。
- rec 的 SHA-256 为 `9ef676d6ed3c88256a2d92c640c44f25b0c40947e111b14b8be8f594091563e6`。

| 模型 | 算子与节点数 |
|---|---|
| det | `Conv` 83 · `Mul` 39 · `Add` 36 · `Relu` 20 · `HardSigmoid` 13 · `Div` 13 · `Erf` 13 · `GlobalAveragePool` 8 · `Resize` 6 · `ReduceMean` 5 · `Concat` 2 · `ConvTranspose` 2 · `MaxPool` 1 · `Sigmoid` 1 |
| rec | `Identity` 58 · `Add` 52 · `Conv` 37 · `Mul` 25 · `Div` 10 · `Erf` 10 · `HardSigmoid` 5 · `BatchNormalization` 4 · `ReduceMean` 3 · `Relu` 3 · `Squeeze` 3 · `Transpose` 3 · `Unsqueeze` 2 · `MatMul` 2 · `AveragePool` 1 · `Softmax` 1 |

用 ONNX 1.22.0 将输入代入 `onnx.shape_inference.infer_shapes`。对 `Conv` 用输出元素数乘每个滤波器的权重数，对 `ConvTranspose` 用输入元素数乘每个输入通道对应的权重数，对 `MatMul` 用输出元素数乘收缩维度。表中只统计这三类的理论乘加，1 MAC 按 2 FLOPs 折算。

| 模型输入 | 输出 | Conv MAC | ConvTranspose MAC | MatMul MAC | 合计 MAC |
|---|---|---:|---:|---:|---:|
| det `1×3×2688×1216` | `1×1×2688×1216` | 10,308,808,320 | 261,488,640 | 0 | 10,570,296,960 |
| rec `1×3×48×320` | `1×40×6906` | 161,870,720 | 0 | 22,611,200 | 184,481,920 |
| rec `1×3×48×640` | `1×80×6906` | 323,722,880 | 0 | 45,222,400 | 368,945,280 |
| rec `1×3×48×1280` | `1×160×6906` | 647,427,200 | 0 | 90,444,800 | 737,872,000 |

det 的这部分算量为 **10.570 GMAC / 21.141 GFLOPs**，输出概率图占 13,074,432 B。rec 宽度为 1280 时，输出占 4,419,840 B。

## QAIRT 2.51 DLC 转换基线

用原始 det ONNX 和相同的固定输入，以 QAIRT 2.51.0.260929 独立复跑了 DLC 转换。转换期间 `qairt-converter` 对中间表示报告 11,560,277,468 MAC 和 427,620 参数。导出后 `qairt-dlc-info --input_dlc det_fp32.dlc --save det_dlc.csv` 统计到 **190 节点、10 类算子、413,269 参数、11,581M MAC/次**。两种口径对应转换阶段及导出后的图，工具的 MAC 汇总还计入部分激活等运算。HTP 图最终化时可能继续融合与拆分节点。EPContext 在 ONNX 外层显示为一个节点，实际图保存在内嵌的 QNN context 中。

| DLC 层 | 节点数 | DLC 层 | 节点数 |
|---|---:|---|---:|
| `Conv2d` | 66 | `DepthWiseConv2d` | 17 |
| `ElementWiseNeuron` | 47 | `Eltwise_Binary` | 34 |
| `Pool` | 9 | `Resize` | 6 |
| `Reduce` | 5 | `Concat` | 2 |
| `Transpose` | 2 | `TransposeConv2d` | 2 |

用相同的 `[1,3,2688,1216]` 输入，比较原 ONNX 的 ONNX Runtime CPU 输出与 DLC 的 QAIRT 2.51 CPU 输出。噪声输入用 NumPy `default_rng(2026).uniform(-1, 1, size=shape).astype("<f4")`。文字输入用 Pillow 生成 1216×2688 浅灰底、12 张白色卡片及微软雅黑订单示例，字号覆盖 20–65 px，按应用的 RGB 均值和标准差归一化。每行都比较 3,268,608 个概率值。

| 固定输入 | 平均绝对差 | 最大绝对差 | 概率阈值 0.2 的前景 IoU |
|---|---:|---:|---:|
| 随机噪声 | 3.825×10⁻⁷ | 1.839×10⁻⁴ | 双方均无前景 |
| 合成订单文字 | 1.640×10⁻⁵ | 1.844×10⁻² | 99.9811%（55 / 3,268,608 像素的二值结果不同） |

复测时保存连续的 NCHW float32 张量为 `input_x.raw`，在 `input_list.txt` 写入 `x:=input_x.raw`，再执行 `qairt-net-run --use_cpu --input_dlc det_fp32.dlc --input_list input_list.txt --output_dir out --num_inferences 1`。把 `out/Result_0/fetch_name_0.raw` 读成 float32，与同一输入的原 ONNX 输出比较。以上是转换中间产物的 CPU 数值基线。

## 原模型 CPU 性能

Windows 11、AMD Ryzen 5 5600、ONNX Runtime 1.27.0 的 CPUExecutionProvider，4 个算子内线程，启用全部图优化。每个尺寸使用同一个 float32 随机输入，预热 5 次，再计时 30 次 `session.run()`。表中的主机实测包括推理调用及输出返回，图像预处理、后处理和建会话耗时另计。

| 原模型输入 | P50 | P95 |
|---|---:|---:|
| det `1×3×2688×1216` | 870.52 ms | 2,328.03 ms |
| rec `1×3×48×320` | 3.54 ms | 5.90 ms |
| rec `1×3×48×640` | 8.31 ms | 14.50 ms |
| rec `1×3×48×1280` | 20.96 ms | 45.64 ms |

目标真机的对照在同一设备上跑 CPU 和严格 HTP。记录型号、系统和 QAIRT 版本，用相同的固定输入比较 det 概率误差和阈值掩码 IoU，同时用同一批带标注的截图比较检测框、文字与取餐码或快递单号命中率。冷启动单列会话创建耗时，预热后的统计同时记录 det 推理和完整 OCR 的 P50/P95。应用已有分阶段耗时日志，`backend=NPU strict=true` 可确认检测图完整下沉。
