package com.Badnng.moe.ocr

/**
 * 取餐码 / 取件码候选的清洗与合法性判定（纯 Kotlin，便于单测）。
 *
 * 真实版面里码值经常被引号包住：「取单口令 “32.摇滚万岁”」「取件码“1-2-28028”」。
 * 早期实现只在两端裁剪冒号/逗号/句号，引号留在码值里会让整个候选被判成非法，
 * 于是同一个裁剪区只能退回一个裸数字（实测把「9」当成了码）。
 */
internal object PickupCodeNormalizer {

    /** 成对或单边出现都剥掉的包裹字符（中英文引号、书名号）。 */
    private val WRAP_QUOTE_CHARS = charArrayOf(
        '"', '＂', '\'', '’', '‘', '“', '”',
        '「', '」', '『', '』', '《', '》', '〈', '〉',
    )

    private val SLOGAN_LIKE = Regex("^[A-Za-z0-9]{1,6}[.．][\\u4e00-\\u9fa5A-Za-z0-9]{2,24}$")
    private val TIME_LIKE = Regex("^\\d{1,2}([::：]\\d{2})+$")
    private val DATE_LIKE = Regex("^\\d{4}[-/年]\\d{1,2}[-/月]?\\d{1,2}日?$")
    private val PHONE_LIKE = Regex("^1[3-9]\\d{9}$")

    fun isSloganLike(value: String): Boolean = SLOGAN_LIKE.matches(value)

    fun isAcceptableLength(value: String): Boolean =
        value.length <= 12 || (value.length <= 30 && isSloganLike(value))

    /**
     * 归一化并校验候选码值；非法返回 null。
     * 先剥掉包裹引号，再按原有的时间/日期/手机号/ slogan 规则过滤。
     */
    fun normalize(raw: String): String? {
        val value = raw.trim()
            .trim(':', '：', '，', ',', '.', '。', '#', '-', ' ')
            .trim(*WRAP_QUOTE_CHARS)
            .trim()
        if (value.isEmpty() || value.length > 30) return null
        if (value.any { it.isWhitespace() }) return null
        if (value.contains("小时") || value.contains("分钟") || value.contains("有效") ||
            value.contains("已使用") || value.contains("等待") || value.contains("请到") ||
            value.contains("门店") || value.contains("验券") || value.contains("大屏叫号")
        ) {
            return null
        }
        if (TIME_LIKE.matches(value) || DATE_LIKE.matches(value) || PHONE_LIKE.matches(value)) return null
        if (value.length == 4 && value.all { it.isDigit() } && value.toInt() in 1900..2099) return null
        if (value.all { it.isDigit() }) return value
        if (value.length < 3) return null
        if (value.all { it.isLetter() } && value.length <= 6) return null
        val hasChinese = value.any { it in '\u4e00'..'\u9fa5' }
        if (hasChinese && !isSloganLike(value)) return null
        if (value.length > 12 && !isSloganLike(value)) return null
        if (value.none { it.isLetterOrDigit() }) return null
        return value
    }
}

/** 裁剪区候选：code 为归一化后的码值；labeled 表示该候选紧邻定位词（前缀/同行证据）。 */
internal data class PickupCodeCandidate(
    val code: String,
    val confidence: Float,
    val labeled: Boolean,
)

/**
 * 从同一个裁剪区的候选里挑出最终码值。
 *
 * 1. 带定位词证据的候选最优先（「取件码7-5-5009」优先于同框的裸数字）；
 * 2. 否则剔除「1~2 位纯数字」的噪声（件数、角标、页码），避免它们压过真正的口令/码值；
 * 3. 全部候选都是短数字时才回退到置信度最高者（叫号页确实存在「取餐号 9」这种版面）。
 */
internal fun pickBestPickupCode(candidates: List<PickupCodeCandidate>): PickupCodeCandidate? {
    if (candidates.isEmpty()) return null
    candidates.filter { it.labeled }.maxByOrNull { it.confidence }?.let { return it }
    val meaningful = candidates.filterNot { candidate ->
        candidate.code.length <= 2 && candidate.code.all { it.isDigit() }
    }
    return (meaningful.ifEmpty { candidates }).maxByOrNull { it.confidence }
}
