package com.Badnng.moe.ui.miuix

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.toImageVector
import java.util.concurrent.ConcurrentHashMap

private data class SymbolIconKey(
    val symbol: VariableSymbol,
    val weight: Float,
    val size: Dp,
)

private val symbolIconCache = ConcurrentHashMap<SymbolIconKey, ImageVector>()

/**
 * 把 miuix 0.9.5-rc06 的可变符号图标 [VariableSymbol] 物化为 [ImageVector]。
 *
 * 0.9.5-rc03 起 `miuix-icons` / `miuix-glass-icons` 被移除，图标改为
 * `MiuixIcons.Symbol.*`（[VariableSymbol]，按字重连续可变）。旧版图标是库内静态
 * [ImageVector]，而 [toImageVector] 每次调用都会重建路径，因此这里按
 * (symbol, weight, size) 缓存，保持与旧静态图标一致的分配行为。
 *
 * @param weight 字重，默认 [SymbolWeights.Regular]（旧 `MiuixIcons.Regular.*` 的默认字重）。
 * @param size 图标默认边长；旧 `miuix-icons` 为 `24.dp`，旧 `miuix-glass-icons` 为 `28.dp`。
 */
fun VariableSymbol.vector(
    weight: Float = SymbolWeights.Regular,
    size: Dp = 24.dp,
): ImageVector = symbolIconCache.getOrPut(SymbolIconKey(this, weight, size)) {
    toImageVector(weight = weight, defaultSize = size)
}
