package com.Badnng.moe.recognition

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

data class PickupLocationGroup(
    val id: String,
    val name: String,
    val aliases: List<String> = emptyList(),
)

data class ResolvedPickupLocation(
    val canonicalLocation: String?,
    val rawLocation: String?,
)

data class LocationMergeSuggestion(
    val suggestedName: String,
    val candidateAddresses: List<String>,
    val reason: String,
)

data class LocationUndoSnapshot(
    val groupsJson: String,
    val legacyLocations: String,
    val previousOrderLocations: Map<String, String?>,
)

object PickupLocationGroupStore {
    const val GROUPS_KEY = "custom_pickup_location_groups"
    const val LEGACY_KEY = RecognitionPickupLocationPolicy.SETTINGS_KEY
    const val MAX_GROUPS = 50

    fun load(context: Context): List<PickupLocationGroup> =
        load(context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE))

    fun load(prefs: SharedPreferences): List<PickupLocationGroup> {
        val rawJson = prefs.getString(GROUPS_KEY, null)
        if (!rawJson.isNullOrBlank()) {
            return decodeGroups(rawJson)
        }
        val legacy = prefs.getString(LEGACY_KEY, "").orEmpty()
        return migrateFromLegacy(legacy)
    }

    fun save(context: Context, groups: List<PickupLocationGroup>): List<PickupLocationGroup> =
        save(context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE), groups)

    fun save(prefs: SharedPreferences, groups: List<PickupLocationGroup>): List<PickupLocationGroup> {
        val normalized = normalizeGroups(groups)
        prefs.edit()
            .putString(GROUPS_KEY, encodeGroups(normalized))
            .putString(LEGACY_KEY, normalized.joinToString(",") { it.name })
            .apply()
        return normalized
    }

    fun snapshot(prefs: SharedPreferences, previousOrderLocations: Map<String, String?> = emptyMap()): LocationUndoSnapshot =
        LocationUndoSnapshot(
            groupsJson = prefs.getString(GROUPS_KEY, "").orEmpty(),
            legacyLocations = prefs.getString(LEGACY_KEY, "").orEmpty(),
            previousOrderLocations = previousOrderLocations,
        )

    fun restoreSnapshot(prefs: SharedPreferences, snapshot: LocationUndoSnapshot): List<PickupLocationGroup> {
        val editor = prefs.edit()
        if (snapshot.groupsJson.isBlank()) {
            editor.remove(GROUPS_KEY)
        } else {
            editor.putString(GROUPS_KEY, snapshot.groupsJson)
        }
        if (snapshot.legacyLocations.isBlank()) {
            editor.remove(LEGACY_KEY)
        } else {
            editor.putString(LEGACY_KEY, snapshot.legacyLocations)
        }
        editor.apply()
        return load(prefs)
    }

    fun migrateFromLegacy(legacyLocations: String): List<PickupLocationGroup> =
        legacyLocations.split(',')
            .map(String::trim)
            .filter(String::isNotBlank)
            .distinctBy { it.lowercase(Locale.ROOT) }
            .take(MAX_GROUPS)
            .mapIndexed { index, name ->
                PickupLocationGroup(
                    id = "legacy-$index-${name.hashCode()}",
                    name = name,
                    aliases = emptyList(),
                )
            }

    fun encodeGroups(groups: List<PickupLocationGroup>): String =
        JSONArray().apply {
            normalizeGroups(groups).forEach { group ->
                put(JSONObject().apply {
                    put("id", group.id)
                    put("name", group.name)
                    put("aliases", JSONArray(group.aliases))
                })
            }
        }.toString()

    fun decodeGroups(json: String): List<PickupLocationGroup> {
        if (json.isBlank()) return emptyList()
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val decoded = buildList {
            for (index in 0 until array.length()) {
                val obj = array.optJSONObject(index) ?: continue
                val name = obj.optString("name").trim()
                if (name.isBlank()) continue
                val id = obj.optString("id").trim().ifBlank { UUID.randomUUID().toString() }
                val aliasesJson = obj.optJSONArray("aliases")
                val aliases = buildList {
                    if (aliasesJson != null) {
                        for (aliasIdx in 0 until aliasesJson.length()) {
                            val alias = aliasesJson.optString(aliasIdx).trim()
                            if (alias.isNotBlank()) add(alias)
                        }
                    }
                }
                add(PickupLocationGroup(id = id, name = name, aliases = aliases))
            }
        }
        return normalizeGroups(decoded)
    }

    fun normalizeGroups(groups: List<PickupLocationGroup>): List<PickupLocationGroup> {
        val seenNames = HashSet<String>()
        return buildList {
            for (group in groups) {
                val cleanName = group.name.trim()
                if (cleanName.isBlank()) continue
                val nameKey = cleanName.lowercase(Locale.ROOT)
                if (!seenNames.add(nameKey)) continue
                val seenAliases = HashSet<String>().apply { add(nameKey) }
                val cleanAliases = buildList {
                    for (alias in group.aliases) {
                        val trimmed = alias.trim()
                        if (trimmed.isBlank()) continue
                        if (seenAliases.add(trimmed.lowercase(Locale.ROOT))) add(trimmed)
                    }
                }
                add(
                    PickupLocationGroup(
                        id = group.id.trim().ifBlank { UUID.randomUUID().toString() },
                        name = cleanName,
                        aliases = cleanAliases,
                    ),
                )
                if (size >= MAX_GROUPS) break
            }
        }
    }

    fun addGroup(
        groups: List<PickupLocationGroup>,
        name: String,
        aliases: List<String> = emptyList(),
        id: String = UUID.randomUUID().toString(),
    ): List<PickupLocationGroup> {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return groups
        if (groups.any { it.name.equals(cleanName, ignoreCase = true) }) return groups
        if (groups.size >= MAX_GROUPS) return groups
        return normalizeGroups(groups + PickupLocationGroup(id = id, name = cleanName, aliases = aliases))
    }

    fun renameGroup(
        groups: List<PickupLocationGroup>,
        groupId: String,
        newName: String,
        keepOldNameAsAlias: Boolean = false,
    ): List<PickupLocationGroup> {
        val cleanName = newName.trim()
        if (cleanName.isBlank()) return groups
        if (groups.any { it.id != groupId && it.name.equals(cleanName, ignoreCase = true) }) {
            return groups
        }
        return normalizeGroups(
            groups.map { group ->
                if (group.id != groupId) {
                    group
                } else {
                    val updatedAliases = buildList {
                        addAll(group.aliases.filterNot { it.equals(cleanName, ignoreCase = true) })
                        if (keepOldNameAsAlias && !group.name.equals(cleanName, ignoreCase = true)) {
                            add(group.name)
                        }
                    }
                    group.copy(name = cleanName, aliases = updatedAliases)
                }
            },
        )
    }

    fun deleteGroup(groups: List<PickupLocationGroup>, groupId: String): List<PickupLocationGroup> =
        groups.filterNot { it.id == groupId }

    fun addAlias(groups: List<PickupLocationGroup>, groupId: String, alias: String): List<PickupLocationGroup> {
        val cleanAlias = alias.trim()
        if (cleanAlias.isBlank()) return groups
        return normalizeGroups(
            groups.map { group ->
                if (group.id == groupId) {
                    group.copy(aliases = group.aliases + cleanAlias)
                } else {
                    // 同一别名只属于一个地点组，避免冲突
                    group.copy(aliases = group.aliases.filterNot { it.equals(cleanAlias, ignoreCase = true) })
                }
            },
        )
    }

    fun removeAlias(groups: List<PickupLocationGroup>, groupId: String, alias: String): List<PickupLocationGroup> =
        normalizeGroups(
            groups.map { group ->
                if (group.id == groupId) {
                    group.copy(aliases = group.aliases.filterNot { it.equals(alias.trim(), ignoreCase = true) })
                } else {
                    group
                }
            },
        )

    fun splitAliasToNewGroup(
        groups: List<PickupLocationGroup>,
        sourceGroupId: String,
        alias: String,
        newGroupName: String = alias,
        newGroupId: String = UUID.randomUUID().toString(),
    ): List<PickupLocationGroup> {
        val cleanAlias = alias.trim()
        val cleanName = newGroupName.trim().ifBlank { cleanAlias }
        if (cleanAlias.isBlank() || cleanName.isBlank()) return groups
        if (groups.size >= MAX_GROUPS) return groups
        if (groups.any { it.name.equals(cleanName, ignoreCase = true) }) return groups
        val withoutAlias = removeAlias(groups, sourceGroupId, cleanAlias)
        val newAliases = if (cleanName.equals(cleanAlias, ignoreCase = true)) emptyList() else listOf(cleanAlias)
        return addGroup(withoutAlias, name = cleanName, aliases = newAliases, id = newGroupId)
    }

    fun mergeGroups(
        groups: List<PickupLocationGroup>,
        sourceGroupId: String,
        targetGroupId: String,
    ): List<PickupLocationGroup> {
        if (sourceGroupId == targetGroupId) return groups
        val source = groups.firstOrNull { it.id == sourceGroupId } ?: return groups
        val target = groups.firstOrNull { it.id == targetGroupId } ?: return groups
        val mergedAliases = target.aliases + source.name + source.aliases
        return normalizeGroups(
            groups.mapNotNull { group ->
                when (group.id) {
                    sourceGroupId -> null
                    targetGroupId -> target.copy(aliases = mergedAliases)
                    else -> group
                }
            },
        )
    }
}

object PickupLocationAliasResolver {
    fun resolve(
        context: Context,
        rawText: String,
        recognizedLocation: String?,
    ): ResolvedPickupLocation {
        val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val groups = PickupLocationGroupStore.load(prefs)
        val legacy = prefs.getString(PickupLocationGroupStore.LEGACY_KEY, "").orEmpty()
        return resolve(
            rawText = rawText,
            recognizedLocation = recognizedLocation,
            groups = groups,
            legacyConfiguredLocations = legacy,
        )
    }

    fun resolve(
        rawText: String,
        recognizedLocation: String?,
        groups: List<PickupLocationGroup>,
        legacyConfiguredLocations: String = "",
    ): ResolvedPickupLocation {
        val rawClean = sanitizeLocation(recognizedLocation)
        if (groups.isEmpty()) {
            val legacyMatch = if (legacyConfiguredLocations.isNotBlank()) {
                RecognitionPickupLocationPolicy.resolve(
                    text = rawText,
                    configuredLocations = legacyConfiguredLocations,
                    recognizedLocation = rawClean,
                )
            } else {
                rawClean
            }
            return ResolvedPickupLocation(
                canonicalLocation = sanitizeLocation(legacyMatch),
                rawLocation = rawClean,
            )
        }

        val candidates = buildCandidates(groups)
        val normalizedRecognized = rawClean?.let(::normalizeForMatch).orEmpty()
        if (normalizedRecognized.isNotEmpty()) {
            val matchedByRecognized = candidates.firstOrNull { candidate ->
                normalizedRecognized.contains(candidate.normalizedTerm)
            }
            if (matchedByRecognized != null) {
                return ResolvedPickupLocation(
                    canonicalLocation = matchedByRecognized.groupName,
                    rawLocation = rawClean,
                )
            }
        }

        val normalizedText = normalizeForMatch(rawText)
        if (normalizedText.isNotEmpty()) {
            val matchedByText = candidates.firstOrNull { candidate ->
                normalizedText.contains(candidate.normalizedTerm)
            }
            if (matchedByText != null) {
                return ResolvedPickupLocation(
                    canonicalLocation = matchedByText.groupName,
                    rawLocation = rawClean,
                )
            }
        }

        return ResolvedPickupLocation(
            canonicalLocation = rawClean,
            rawLocation = rawClean,
        )
    }

    private fun buildCandidates(groups: List<PickupLocationGroup>): List<MatchCandidate> =
        groups.flatMap { group ->
            (listOf(group.name) + group.aliases).mapNotNull { term ->
                val normalized = normalizeForMatch(term)
                if (normalized.isEmpty()) null else MatchCandidate(group.name, normalized)
            }
        }.sortedWith(
            compareByDescending<MatchCandidate> { it.normalizedTerm.length }
                .thenBy { it.groupName },
        )

    private fun sanitizeLocation(value: String?): String? = value
        ?.trim()
        ?.takeIf { it.isNotBlank() && it.any(Char::isLetterOrDigit) }

    internal fun normalizeForMatch(value: String): String =
        value.filterNot(Char::isWhitespace).lowercase(Locale.ROOT)

    private data class MatchCandidate(
        val groupName: String,
        val normalizedTerm: String,
    )
}

object PickupLocationSuggestionEngine {
    private val noiseTokens = listOf(
        "菜鸟驿站",
        "妈妈驿站",
        "兔喜生活",
        "兔喜超市",
        "丰巢快递柜",
        "丰巢智能柜",
        "丰巢柜",
        "中通快递",
        "圆通速递",
        "申通快递",
        "韵达快递",
        "极兔速递",
        "顺丰速运",
        "京东快递",
        "智能快递柜",
        "快递柜",
        "智能柜",
        "自提柜",
        "自提点",
        "代收点",
        "取件点",
        "取餐点",
        "便利店",
        "菜鸟",
        "丰巢",
        "兔喜",
        "驿站",
        "门店",
        "分店",
        "超市",
    ).sortedByDescending { it.length }

    private const val DICE_THRESHOLD = 0.45
    private const val MIN_SHARED_MEANINGFUL_CHARS = 2

    fun suggestMerges(
        existingAddresses: Iterable<String>,
        existingGroups: List<PickupLocationGroup>,
    ): List<LocationMergeSuggestion> {
        val ungrouped = collectUngroupedAddresses(existingAddresses, existingGroups)
        if (ungrouped.size < 2) return emptyList()

        val items = ungrouped.mapNotNull { address ->
            val meaningful = stripNoise(address)
            if (meaningful.length < MIN_SHARED_MEANINGFUL_CHARS) null else AddressFeature(address, meaningful, bigrams(meaningful))
        }
        if (items.size < 2) return emptyList()

        val adjacency = Array(items.size) { mutableListOf<Int>() }
        for (i in items.indices) {
            for (j in i + 1 until items.size) {
                if (areSimilar(items[i], items[j])) {
                    adjacency[i].add(j)
                    adjacency[j].add(i)
                }
            }
        }

        val visited = BooleanArray(items.size)
        val suggestions = mutableListOf<LocationMergeSuggestion>()
        for (start in items.indices) {
            if (visited[start]) continue
            val component = mutableListOf<Int>()
            val queue = ArrayDeque<Int>()
            queue.add(start)
            visited[start] = true
            while (queue.isNotEmpty()) {
                val curr = queue.removeFirst()
                component.add(curr)
                for (next in adjacency[curr]) {
                    if (!visited[next]) {
                        visited[next] = true
                        queue.add(next)
                    }
                }
            }
            if (component.size < 2) continue

            val clusterFeatures = component.map { items[it] }
            val candidates = clusterFeatures.map { it.original }
            val common = longestCommonSubstringAcrossAll(clusterFeatures.map { it.meaningful })
            val suggestedName = common.takeIf { it.length >= 2 }
                ?: clusterFeatures.minByOrNull { it.meaningful.length }?.meaningful
                ?: candidates.first()
            val reason = if (common.length >= 2) {
                "共享地点特征「$common」（${candidates.size} 个相近地址）"
            } else {
                "检测到 ${candidates.size} 个高相似地址"
            }
            suggestions.add(
                LocationMergeSuggestion(
                    suggestedName = suggestedName,
                    candidateAddresses = candidates,
                    reason = reason,
                ),
            )
        }
        return suggestions
    }

    fun collectUngroupedAddresses(
        existingAddresses: Iterable<String>,
        existingGroups: List<PickupLocationGroup>,
    ): List<String> {
        val seen = HashSet<String>()
        val result = mutableListOf<String>()
        for (raw in existingAddresses) {
            val clean = raw.trim()
            if (clean.isBlank() || !clean.any(Char::isLetterOrDigit)) continue
            val key = PickupLocationAliasResolver.normalizeForMatch(clean)
            if (!seen.add(key)) continue
            val isCovered = existingGroups.any { group ->
                (listOf(group.name) + group.aliases).any { term ->
                    val termKey = PickupLocationAliasResolver.normalizeForMatch(term)
                    termKey.isNotEmpty() && (key == termKey || key.contains(termKey))
                }
            }
            if (!isCovered) result.add(clean)
        }
        return result
    }

    internal fun stripNoise(address: String): String {
        var cleaned = address
            .trim()
            .lowercase(Locale.ROOT)
            .filter { it.isLetterOrDigit() }
        for (token in noiseTokens) {
            cleaned = cleaned.replace(token.lowercase(Locale.ROOT), "")
        }
        return cleaned
    }

    private fun areSimilar(a: AddressFeature, b: AddressFeature): Boolean {
        val sharedChars = sharedCharacterCount(a.meaningful, b.meaningful)
        if (sharedChars < MIN_SHARED_MEANINGFUL_CHARS) return false
        if (a.meaningful.contains(b.meaningful) || b.meaningful.contains(a.meaningful)) {
            return true
        }
        if (a.bigrams.isEmpty() || b.bigrams.isEmpty()) return false
        val intersection = a.bigrams.intersect(b.bigrams).size
        val dice = (2.0 * intersection) / (a.bigrams.size + b.bigrams.size)
        return dice >= DICE_THRESHOLD
    }

    private fun sharedCharacterCount(a: String, b: String): Int {
        val bCounts = HashMap<Char, Int>()
        b.forEach { ch -> bCounts[ch] = (bCounts[ch] ?: 0) + 1 }
        var shared = 0
        for (ch in a) {
            val count = bCounts[ch] ?: 0
            if (count > 0) {
                shared++
                bCounts[ch] = count - 1
            }
        }
        return shared
    }

    private fun bigrams(value: String): Set<String> {
        if (value.length < 2) return emptySet()
        return buildSet {
            for (i in 0 until value.length - 1) {
                add(value.substring(i, i + 2))
            }
        }
    }

    private fun longestCommonSubstringAcrossAll(strings: List<String>): String {
        val first = strings.firstOrNull() ?: return ""
        var best = ""
        for (start in first.indices) {
            for (end in start + 2..first.length) {
                val sub = first.substring(start, end)
                if (sub.length > best.length && strings.all { it.contains(sub) }) {
                    best = sub
                }
            }
        }
        return best
    }

    private data class AddressFeature(
        val original: String,
        val meaningful: String,
        val bigrams: Set<String>,
    )
}
