package com.Badnng.moe.rules

import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SimpleRuleRepositoryMigrationTest {
    private val appContext = InstrumentationRegistry.getInstrumentation().targetContext
    private val testFilesDir = Files.createTempDirectory(appContext.cacheDir.toPath(), "simple-rules-test-").toFile()
    private val testContext = object : ContextWrapper(appContext) {
        override fun getFilesDir(): File = testFilesDir
    }
    private val repository = SimpleRuleRepository(testContext)
    private val rulesDir = File(testFilesDir, "rules")
    private val ruleFile = File(rulesDir, "simple_rules_v4.json")
    private val legacyRuleFile = File(rulesDir, "local_custom_rules.json")
    private val legacyJson = """{"schema_version":2,"description":"旧版自定义规则"}"""

    @After
    fun removeTestFiles() {
        testFilesDir.deleteRecursively()
    }

    @Test
    fun newInstallLoadsAndPersistsAllBuiltInTemplates() = runBlocking {
        val pack = repository.load()

        assertBuiltInTemplates(pack)
        assertTrue(ruleFile.isFile)
        assertEquals(pack, SimpleRuleRepository(testContext).load())

        withRestoredRuntime {
            SimpleRuleRuntime.replace(pack)
            val sources = listOf(SimpleRuleSource.SMS, SimpleRuleSource.NOTIFICATION, SimpleRuleSource.TEXT)
            val examples = listOf(
                Triple("取件码 5-5-2531", "5-5-2531", "builtin-express-t1"),
                Triple("取餐号 A123", "A123", "builtin-food-t2"),
                Triple("取茶码 018", "018", "builtin-drink-t1"),
            )
            for (source in sources) {
                for ((text, code, templateId) in examples) {
                    val match = SimpleRuleRuntime.recognizeCurrent(text, source).single()
                    assertEquals("${source.name}: $text", code, match.code)
                    assertEquals(templateId, match.templateRuleId)
                }
            }
        }
    }

    @Test
    fun upgradingAnEmptyVersionFourPackRestoresBuiltInTemplatesOnce() = runBlocking {
        ruleFile.writeText(SimpleRulePack.empty().toJson().toString())
        val legacyMarker = File(rulesDir, ".simple_rules_v4_migrated").apply { writeText("4") }

        val repaired = repository.load()

        assertBuiltInTemplates(repaired)
        assertFalse(legacyMarker.exists())
        assertEquals(repaired, SimpleRuleRepository(testContext).load())
    }

    @Test
    fun upgradingFromLegacyRulesSeedsTemplatesAndKeepsTheLegacyFile() = runBlocking {
        legacyRuleFile.writeText(legacyJson)

        assertBuiltInTemplates(repository.load())
        assertEquals(legacyJson, legacyRuleFile.readText())
    }

    @Test
    fun upgradingKeepsSavedTemplatesAndLegacyRuleFilesWithoutAMarker() = runBlocking {
        val savedPack = SimpleRulePack(
            brands = listOf(
                SimpleBrandRule(
                    id = "my-courier",
                    name = "我的快递",
                    category = SimpleRuleCategory.EXPRESS,
                    templates = listOf(SimpleTemplateRule(template = "领取码{{code:digits:4}}")),
                ),
            ),
        )
        val savedJson = savedPack.toJson().toString()
        ruleFile.writeText(savedJson)
        legacyRuleFile.writeText(legacyJson)

        assertEquals(savedPack, repository.load())
        assertEquals(savedJson, ruleFile.readText())
        assertEquals(legacyJson, legacyRuleFile.readText())
    }

    @Test
    fun clearingTemplatesAfterInitializationStaysEmptyOnReload() = runBlocking {
        withRestoredRuntime {
            val pack = repository.load()
            repository.save(pack.copy(brands = emptyList()))

            assertTrue(SimpleRuleRepository(testContext).load().brands.isEmpty())
        }
    }

    private suspend fun withRestoredRuntime(test: suspend () -> Unit) {
        val originalRuntimePack = SimpleRuleRuntime.ensureLoaded(appContext)
        try {
            test()
        } finally {
            SimpleRuleRuntime.replace(originalRuntimePack)
        }
    }

    private fun assertBuiltInTemplates(pack: SimpleRulePack) {
        assertEquals(3, pack.brands.size)
        assertEquals(
            mapOf(SimpleRuleCategory.EXPRESS to 3, SimpleRuleCategory.FOOD to 3, SimpleRuleCategory.DRINK to 2),
            pack.brands.associate { it.category to it.templates.size },
        )
    }
}
