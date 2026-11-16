package com.noono.app.data.app.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты [AnalyticsEngine] (чистая JVM-логика, БЕЗ ИИ).
 */
class AnalyticsEngineTest {

    // --- heatmap ---------------------------------------------------------------

    @Test
    fun `heatmap empty input gives zero map`() {
        val heatmap = AnalyticsEngine.heatmap(emptyList())
        assertEquals(0, heatmap.max())
    }

    @Test
    fun `heatmap counts events into day-hour cells`() {
        // Детерминированные экстракторы (без TZ-зависимости).
        val heatmap = AnalyticsEngine.heatmap(
            epochs = listOf(0L, 0L, 1L),
            hourOfDay = { 10 },
            dayOfWeek = { if (it == 0L) 1 else 3 }, // Пн, Пн, Ср
        )
        assertEquals(2, heatmap.cells[0][10])
        assertEquals(1, heatmap.cells[2][10])
        assertEquals(2, heatmap.max())
    }

    @Test
    fun `heatmap clamps out-of-range day and hour`() {
        val heatmap = AnalyticsEngine.heatmap(
            epochs = listOf(0L),
            hourOfDay = { 99 },
            dayOfWeek = { 0 }, // ниже ISO-диапазона
        )
        assertEquals(1, heatmap.max()) // не падает, клампится
    }

    // --- associationRules --------------------------------------------------------

    @Test
    fun `no rules on empty data`() {
        assertTrue(AnalyticsEngine.associationRules(emptyList()).isEmpty())
    }

    @Test
    fun `rule appears above support and confidence`() {
        // 4 срыва: во всех 4 есть «ночь», в 3 из них также «телефон в кровати».
        val tagSets = listOf(
            setOf("ночь", "телефон в кровати"),
            setOf("ночь", "телефон в кровати"),
            setOf("ночь", "телефон в кровати"),
            setOf("ночь", "скука"),
        )
        val rules = AnalyticsEngine.associationRules(tagSets, minSupport = 3, minConfidence = 0.6f)
        val rule = rules.firstOrNull {
            it.antecedent == "ночь" && it.consequent == "телефон в кровати"
        }
        assertTrue(rule != null)
        assertEquals(3, rule!!.support)
        assertEquals(0.75f, rule.confidence, 0.001f)
    }

    @Test
    fun `low confidence produces no rule`() {
        val tagSets = listOf(
            setOf("a", "b"),
            setOf("a", "c"),
            setOf("a", "d"),
            setOf("a", "e"),
        )
        // «a» есть в 4, но ни один consequent не достигает 60%.
        assertTrue(
            AnalyticsEngine.associationRules(tagSets, minSupport = 3, minConfidence = 0.6f).isEmpty(),
        )
    }

    @Test
    fun `self rules are excluded`() {
        val tagSets = listOf(setOf("x"), setOf("x"), setOf("x"))
        val rules = AnalyticsEngine.associationRules(tagSets, minSupport = 1, minConfidence = 0.5f)
        assertTrue(rules.none { it.antecedent == it.consequent })
    }

    // --- wordFrequency ------------------------------------------------------------

    @Test
    fun `wordFrequency drops stop words and short tokens`() {
        val top = AnalyticsEngine.wordFrequency(listOf("я и он устал устал от работы"), topN = 5)
        assertTrue(top.none { it.first == "я" })
        assertTrue(top.none { it.first == "и" })
        assertEquals("устал", top.first().first)
        assertEquals(2, top.first().second)
    }

    @Test
    fun `wordFrequency sorts by count then alphabetically`() {
        val top = AnalyticsEngine.wordFrequency(listOf("банан яблоко банан яблоко банан"), topN = 2)
        assertEquals(listOf("банан" to 3, "яблоко" to 2), top)
    }

    @Test
    fun `wordFrequency empty input`() {
        assertTrue(AnalyticsEngine.wordFrequency(emptyList()).isEmpty())
    }
}
