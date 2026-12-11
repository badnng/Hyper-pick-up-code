package com.Badnng.moe.recognition

import java.util.Locale

enum class RecognitionTextSource {
    General,
    Sms,
    Notification;

    /**
     * 自定义屏蔽词只作用于短信与通知。
     * 划词/通用文本（[General]）不受屏蔽词影响——用户明确要求取消这条限制；
     * 图片路径仍按「区域」屏蔽：区域内出现屏蔽词即不框选、不二次识别。
     */
    val supportsCustomBlocking: Boolean
        get() = this == Sms || this == Notification
}

object RecognitionPromptPolicy {
    fun resolve(defaultPrompt: String, customPrompt: String?): String =
        customPrompt?.takeIf { it.isNotBlank() } ?: defaultPrompt

    fun shouldPersist(prompt: String, defaultPrompt: String): Boolean =
        prompt.isNotBlank() && prompt != defaultPrompt
}

object RecognitionPickupLocationPolicy {
    const val SETTINGS_KEY = "custom_pickup_locations"
    const val MAX_LOCATIONS = 50

    fun keywords(configuredLocations: String): List<String> = configuredLocations.split(',')
        .map(String::trim)
        .filter(String::isNotBlank)
        .distinct()

    fun resolve(text: String, configuredLocations: String, recognizedLocation: String?): String? {
        val normalizedText = text.filterNot(Char::isWhitespace)
        return configuredLocations.split(',')
            .map(String::trim)
            .firstOrNull { keyword ->
                keyword.isNotBlank() && normalizedText.contains(keyword.filterNot(Char::isWhitespace))
            }
            ?: recognizedLocation
    }
}

object RecognitionBlockedWordsPolicy {
    const val MAX_WORDS = 100

    fun normalize(words: Iterable<String>): List<String> {
        val seen = HashSet<String>()
        return buildList {
            for (word in words) {
                val normalized = word.trim()
                if (normalized.isEmpty()) continue
                val comparisonKey = normalized.lowercase(Locale.ROOT)
                if (seen.add(comparisonKey)) add(normalized)
                if (size == MAX_WORDS) break
            }
        }
    }

    fun firstMatch(text: String, words: Iterable<String>): String? =
        normalize(words).firstOrNull { word -> text.contains(word, ignoreCase = true) }

    /**
     * 判断文本是否命中屏蔽词。传入的词表必须已 [normalize]，
     * 用于逐行/逐区域扫描，避免每行都重新归一化。
     */
    fun containsAny(text: String, normalizedWords: List<String>): Boolean =
        normalizedWords.any { word -> text.contains(word, ignoreCase = true) }
}
