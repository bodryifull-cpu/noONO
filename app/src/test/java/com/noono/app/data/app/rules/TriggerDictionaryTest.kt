package com.noono.app.data.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты [TriggerDictionary] — словаря авто-тегов (rule-based).
 */
class TriggerDictionaryTest {

    @Test
    fun `empty text gives no tags`() {
        assertTrue(TriggerDictionary.tagsFor("").isEmpty())
        assertTrue(TriggerDictionary.tagsFor("   ").isEmpty())
    }

    @Test
    fun `keyword match is case-insensitive`() {
        val tags = TriggerDictionary.tagsFor("Сегодня была ужасная Скука")
        assertTrue("скука" in tags)
    }

    @Test
    fun `multiple triggers found in one text`() {
        val tags = TriggerDictionary.tagsFor("Устал после работы, вечером скука")
        assertTrue("усталость" in tags)
        assertTrue("скука" in tags)
    }

    @Test
    fun `unrelated text gives no tags`() {
        assertTrue(TriggerDictionary.tagsFor("погода сегодня отличная").isEmpty())
    }

    @Test
    fun `limit caps result size`() {
        val text = TriggerDictionary.allTags.joinToString(", ") { "много $it" }
        // Словарь больше лимита → сработает ограничение.
        assertTrue(TriggerDictionary.tagsFor(text, limit = 2).size <= 2)
    }

    @Test
    fun `known tags cover preset used in relapse card`() {
        // Ключевые теги пресета карточки срыва должны распознаваться словарём.
        val sample = "ночью листал соцсети в кровати, было одиноко"
        val tags = TriggerDictionary.tagsFor(sample)
        assertTrue(tags.containsAll(listOf("ночь", "соцсети", "одиночество")))
    }
}
