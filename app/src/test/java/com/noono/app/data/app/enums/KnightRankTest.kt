package com.noono.app.data.app.enums

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Тесты для [KnightRank].
 *
 * Проверяем:
 *  - монотонная прогрессия по minValour;
 *  - forValour() возвращает правильный ранг по Доблести;
 *  - next: переходы только вперёд, для GRAND_MASTER — null;
 *  - fromString безопасный.
 */
class KnightRankTest {

    @Test
    fun `forValour returns NEWCOMER for zero`() {
        assertEquals(KnightRank.NEWCOMER, KnightRank.forValour(0))
    }

    @Test
    fun `forValour returns SQUIRE at threshold`() {
        assertEquals(KnightRank.SQUIRE, KnightRank.forValour(KnightRank.SQUIRE.minValour))
    }

    @Test
    fun `forValour returns SQUIRE just below KNIGHT threshold`() {
        assertEquals(KnightRank.SQUIRE, KnightRank.forValour(KnightRank.KNIGHT.minValour - 1))
    }

    @Test
    fun `forValour returns KNIGHT at threshold`() {
        assertEquals(KnightRank.KNIGHT, KnightRank.forValour(KnightRank.KNIGHT.minValour))
    }

    @Test
    fun `forValour returns COMMANDER at threshold`() {
        assertEquals(KnightRank.COMMANDER, KnightRank.forValour(KnightRank.COMMANDER.minValour))
    }

    @Test
    fun `forValour returns GRAND_MASTER at threshold`() {
        assertEquals(KnightRank.GRAND_MASTER, KnightRank.forValour(KnightRank.GRAND_MASTER.minValour))
    }

    @Test
    fun `forValour returns GRAND_MASTER for huge values`() {
        assertEquals(KnightRank.GRAND_MASTER, KnightRank.forValour(1_000_000))
    }

    @Test
    fun `forValour handles negative by returning NEWCOMER`() {
        // Защита от переполнения / ошибок: отрицательная Доблесть = NEWCOMER.
        assertEquals(KnightRank.NEWCOMER, KnightRank.forValour(-100))
    }

    @Test
    fun `next progression`() {
        assertEquals(KnightRank.SQUIRE, KnightRank.NEWCOMER.next)
        assertEquals(KnightRank.KNIGHT, KnightRank.SQUIRE.next)
        assertEquals(KnightRank.COMMANDER, KnightRank.KNIGHT.next)
        assertEquals(KnightRank.GRAND_MASTER, KnightRank.COMMANDER.next)
        assertNull(KnightRank.GRAND_MASTER.next)
    }

    @Test
    fun `fromString parses valid values`() {
        assertEquals(KnightRank.NEWCOMER, KnightRank.fromString("NEWCOMER"))
        assertEquals(KnightRank.GRAND_MASTER, KnightRank.fromString("GRAND_MASTER"))
    }

    @Test
    fun `fromString returns null for invalid or null`() {
        assertNull(KnightRank.fromString("INVALID"))
        assertNull(KnightRank.fromString(null))
        assertNull(KnightRank.fromString(""))
    }
}
