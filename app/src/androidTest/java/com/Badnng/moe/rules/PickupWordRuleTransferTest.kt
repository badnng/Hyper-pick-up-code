package com.Badnng.moe.rules

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.Badnng.moe.recognition.PickupLocationGroupStore
import com.Badnng.moe.recognition.RecognitionBlockedWordsPreferences
import com.Badnng.moe.recognition.RecognitionPickupLocationPolicy
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PickupWordRuleTransferTest {
    private val appContext = InstrumentationRegistry.getInstrumentation().targetContext
    private val testFilesDir = Files.createTempDirectory(appContext.cacheDir.toPath(), "word-rule-transfer-").toFile()
    private val preferencesName = testFilesDir.name
    private val testContext = object : ContextWrapper(appContext) {
        override fun getApplicationContext(): Context = this

        override fun getFilesDir(): File = testFilesDir

        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            check(name == "settings")
            return appContext.getSharedPreferences(preferencesName, mode)
        }
    }
    private val preferences = testContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val repository = PickupWordRuleRepository(testContext)
    private val ruleFile = File(testFilesDir, "rules/pickup_word_rules.json")

    @After
    fun removeTestData() {
        preferences.edit().clear().commit()
        appContext.deleteSharedPreferences(preferencesName)
        testFilesDir.deleteRecursively()
    }

    @Test
    fun exportedRulesRestoreCustomSettingsAndVocabulary() = runBlocking {
        val locations = listOf("北门驿站", "东区快递柜")
        val blockedWords = listOf("广告,推广", "已被领取")
        setCustomSettings(locations, blockedWords)
        repository.save(PickupWordRulePack(name = "我的词汇规则"))
        val originalPack = repository.load()

        val portableRules = repository.exportJson()
        val exported = JSONObject(portableRules)
        assertEquals(1, exported.getInt("schema_version"))
        assertEquals(locations, exported.getJSONArray("custom_pickup_locations").strings())
        assertEquals(blockedWords, exported.getJSONArray("recognition_blocked_words").strings())

        setCustomSettings(listOf("本机驿站"), listOf("本机屏蔽词"))
        repository.save(PickupWordRulePack(name = "本机规则"))

        assertEquals(originalPack, repository.importJson(portableRules).getOrThrow())
        assertEquals(originalPack, repository.load())
        assertCustomSettings(locations, blockedWords)
        val stored = JSONObject(ruleFile.readText())
        assertFalse(stored.has("custom_pickup_locations"))
        assertFalse(stored.has("recognition_blocked_words"))
    }

    @Test
    fun legacyRulesImportWhileKeepingBothLocalSettings() = runBlocking {
        val locations = listOf("本机驿站")
        val blockedWords = listOf("本机屏蔽词")
        setCustomSettings(locations, blockedWords)
        val legacy = """
            {
              "schema_version": 1,
              "name": "旧版规则",
              "food_keywords": [{"id":"legacy-word","word":"旧定位词","enabled":true}]
            }
        """.trimIndent()

        val imported = repository.importJson(legacy).getOrThrow()

        assertEquals("旧版规则", repository.load().name)
        assertEquals(listOf("旧定位词"), imported.enabledWords(WordType.FOOD))
        assertCustomSettings(locations, blockedWords)
    }

    @Test
    fun onlyPresentEmptyArraysClearTheirSettings() = runBlocking {
        val locations = listOf("本机驿站")
        val blockedWords = listOf("本机屏蔽词")
        setCustomSettings(locations, blockedWords)

        repository.importJson("""{"schema_version":1,"recognition_blocked_words":[]}""").getOrThrow()
        assertCustomSettings(locations, emptyList())

        RecognitionBlockedWordsPreferences.save(testContext, blockedWords)
        repository.importJson("""{"schema_version":1,"custom_pickup_locations":[]}""").getOrThrow()
        assertCustomSettings(emptyList(), blockedWords)
    }

    @Test
    fun invalidOptionalFieldsLeaveRulesAndSettingsIntact() = runBlocking {
        val locations = listOf("本机驿站")
        val blockedWords = listOf("本机屏蔽词")
        setCustomSettings(locations, blockedWords)
        val originalPack = repository.load()
        val invalidRules = listOf(
            """{"schema_version":1,"name":"不应写入","custom_pickup_locations":["新驿站"],"recognition_blocked_words":"非法"}""",
            """{"schema_version":1,"name":"不应写入","custom_pickup_locations":[123],"recognition_blocked_words":["新屏蔽词"]}""",
        )

        for (rules in invalidRules) {
            assertTrue(repository.importJson(rules).isFailure)
            assertEquals(originalPack, repository.load())
            assertCustomSettings(locations, blockedWords)
        }
    }

    @Test
    fun preferenceCommitFailureRollsBackSettingsAndKeepsTheOriginalRules() = runBlocking {
        val locations = listOf("本机驿站")
        val blockedWords = listOf("本机屏蔽词")
        setCustomSettings(locations, blockedWords)
        repository.save(PickupWordRulePack(name = "本机规则"))
        val originalRules = ruleFile.readText()
        var commitAttempts = 0
        val failingPreferences = object : SharedPreferences by preferences {
            override fun edit(): SharedPreferences.Editor {
                val editor = preferences.edit()
                return object : SharedPreferences.Editor by editor {
                    override fun putString(key: String, value: String?): SharedPreferences.Editor {
                        editor.putString(key, value)
                        return this
                    }

                    override fun commit(): Boolean {
                        val committed = editor.commit()
                        commitAttempts++
                        // 模拟提交报告失败时，内存中的偏好值已改变。
                        return committed && commitAttempts > 1
                    }
                }
            }
        }
        val failingContext = object : ContextWrapper(testContext) {
            override fun getApplicationContext(): Context = this

            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = failingPreferences
        }
        val importResult = PickupWordRuleRepository(failingContext).importJson(
            """
                {
                  "schema_version": 1,
                  "name": "不应写入",
                  "custom_pickup_locations": ["新驿站"],
                  "recognition_blocked_words": ["新屏蔽词"]
                }
            """.trimIndent(),
        )

        assertTrue(importResult.isFailure)
        assertEquals(2, commitAttempts)
        assertEquals(originalRules, ruleFile.readText())
        assertCustomSettings(locations, blockedWords)
    }

    private fun setCustomSettings(locations: List<String>, blockedWords: List<String>) {
        RecognitionBlockedWordsPreferences.save(testContext, blockedWords)
        val groups = PickupLocationGroupStore.migrateFromLegacy(locations.joinToString(","))
        assertTrue(
            preferences.edit()
                .putString(RecognitionPickupLocationPolicy.SETTINGS_KEY, locations.joinToString(","))
                .putString(PickupLocationGroupStore.GROUPS_KEY, PickupLocationGroupStore.encodeGroups(groups))
                .commit(),
        )
    }

    private fun assertCustomSettings(locations: List<String>, blockedWords: List<String>) {
        assertEquals(
            locations.joinToString(","),
            preferences.getString(RecognitionPickupLocationPolicy.SETTINGS_KEY, null).orEmpty(),
        )
        val groups = PickupLocationGroupStore.load(testContext)
        assertEquals(locations, groups.map { it.name })
        assertTrue(groups.all { it.aliases.isEmpty() })
        assertEquals(blockedWords, RecognitionBlockedWordsPreferences.load(testContext))
    }

    private fun JSONArray.strings(): List<String> = List(length()) { getString(it) }
}
