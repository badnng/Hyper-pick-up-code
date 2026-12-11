package com.Badnng.moe.ui.component

import com.Badnng.moe.helper.BrandIconResolver
import com.Badnng.moe.rules.BrandFeatureMatcher
import com.Badnng.moe.rules.BrandFeatureRule
import com.Badnng.moe.rules.BrandFeatureWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class RuleCenterLazyKeysTest {
    @Test
    fun iconMappingKeysStayStableWhenKeywordsChangeOrEarlierRowsAreRemoved() {
        val first = BrandIconResolver.IconMapping("/icons/a.png", "甲")
        val second = BrandIconResolver.IconMapping("/icons/b.png", "乙")
        val before = customIconMappingKeys(listOf(first, second))

        val afterKeywordEdit = customIconMappingKeys(listOf(second.copy(keywords = "乙,丙")))
        val afterEarlierRemoval = customIconMappingKeys(listOf(second))

        assertEquals(before[1], afterKeywordEdit.single())
        assertEquals(before[1], afterEarlierRemoval.single())
    }

    @Test
    fun blankIconDraftsGetUniqueIndexBasedKeys() {
        val keys = customIconMappingKeys(
            listOf(
                BrandIconResolver.IconMapping("", ""),
                BrandIconResolver.IconMapping("", ""),
                BrandIconResolver.IconMapping("/icons/a.png", ""),
            ),
        )

        assertEquals(listOf("draft:0", "draft:1", "path:/icons/a.png"), keys)
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun duplicateIconPathsStillProduceUniqueKeys() {
        val keys = customIconMappingKeys(
            listOf(
                BrandIconResolver.IconMapping("/icons/same.png", "甲"),
                BrandIconResolver.IconMapping("/icons/same.png", "乙"),
            ),
        )

        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun duplicateNormalizedBrandNamesKeepTheFirstRule() {
        val first = BrandFeatureRule(name = " 瑞幸 咖啡 ", words = listOf(BrandFeatureWord("生椰")))
        val second = BrandFeatureRule(name = "瑞幸咖啡", words = listOf(BrandFeatureWord("拿铁")))

        val rules = buildBrandFeatureRuleMap(listOf(first, second))

        assertEquals(1, rules.size)
        assertSame(first, rules[BrandFeatureMatcher.normalize("瑞幸咖啡")])
    }
}
