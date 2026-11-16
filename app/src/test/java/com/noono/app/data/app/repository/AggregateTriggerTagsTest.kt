package com.noono.app.data.app.repository

import com.noono.app.data.app.dao.TriggerCount
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Тесты для чистой функции [RelapseRepository.aggregateTriggerTags].
 *
 * Покрывают:
 *  - агрегация одинаковых тегов;
 *  - нормализация (lowercase + trim);
 *  - ограничение topN;
 *  - пустые/битые значения;
 *  - сортировка по убыванию частоты.
 */
class AggregateTriggerTagsTest {

    @Test
    fun `aggregates by tag`() {
        val csv = listOf(
            "одиночество,скука",
            "одиночество,стресс",
            "одиночество",
            "скука",
        )
        val result = RelapseRepository.aggregateTriggerTags(csv, topN = 5)
        assertEquals(3, result.size)
        assertEquals(TriggerCount("одиночество", 3), result[0])
    }

    @Test
    fun `normalizes case and whitespace`() {
        val csv = listOf(
            "Одиночество, Скука",
            "  одиночество  ,СТРЕСС",
        )
        val result = RelapseRepository.aggregateTriggerTags(csv, topN = 5)
        assertEquals(TriggerCount("одиночество", 2), result[0])
        assertEquals(3, result.size)
    }

    @Test
    fun `limits to topN`() {
        val csv = listOf(
            "a,b,c,d,e,f,g",
            "h,i,j,k,l,m,n",
        )
        val result = RelapseRepository.aggregateTriggerTags(csv, topN = 3)
        assertEquals(3, result.size)
    }

    @Test
    fun `empty input returns empty`() {
        assertEquals(0, RelapseRepository.aggregateTriggerTags(emptyList()).size)
    }

    @Test
    fun `skips blank tags`() {
        val csv = listOf("a,,b, ,c")
        val result = RelapseRepository.aggregateTriggerTags(csv, topN = 10)
        assertEquals(3, result.size)
    }

    @Test
    fun `sorts by frequency descending`() {
        val csv = listOf(
            "rare,common,common",
            "common,rare",
            "epic",
        )
        val result = RelapseRepository.aggregateTriggerTags(csv, topN = 10)
        assertEquals(3, result.size)
        // common — 3, rare — 2, epic — 1
        assertEquals(TriggerCount("common", 3), result[0])
        assertEquals(TriggerCount("rare", 2), result[1])
        assertEquals(TriggerCount("epic", 1), result[2])
    }

    @Test
    fun `single tag returns single entry`() {
        val result = RelapseRepository.aggregateTriggerTags(listOf("alone,alone,alone"))
        assertEquals(1, result.size)
        assertEquals(TriggerCount("alone", 3), result[0])
    }
}
