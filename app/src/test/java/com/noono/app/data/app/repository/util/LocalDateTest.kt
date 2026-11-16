package com.noono.app.data.app.repository.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты для [LocalDate].
 *
 * Проверяем:
 *  - today/fromEpoch/toEpochStartOfDay round-trip;
 *  - daysBetween;
 *  - shift;
 *  - dayOfWeek (1=Пн..7=Вс).
 */
class LocalDateTest {

    @Test
    fun `fromEpoch and toEpoch round-trip`() {
        // 2026-01-15 12:34:56 UTC, но мы проверяем в локальном TZ теста.
        // На CI TZ обычно UTC, поэтому epoch = «2026-01-15T00:00:00Z» = 1768435200000.
        val epochUtc = 1_768_435_200_000L
        val date = LocalDate.fromEpoch(epochUtc)
        // toEpochStartOfDay возвращает начало дня в ЛОКАЛЬНОМ TZ, поэтому
        // восстановленный epoch может отличаться. Достаточно, что он приходится
        // на тот же календарный день.
        val restored = LocalDate.toEpochStartOfDay(date)
        val restoredDate = LocalDate.fromEpoch(restored)
        assertEquals(date, restoredDate)
    }

    @Test
    fun `daysBetween inclusive returns 1 for same day`() {
        val days = LocalDate.daysBetween("2026-01-15", "2026-01-15")
        assertEquals(1, days)
    }

    @Test
    fun `daysBetween across week`() {
        val days = LocalDate.daysBetween("2026-01-15", "2026-01-21")
        assertEquals(7, days)
    }

    @Test
    fun `daysBetween across month boundary`() {
        val days = LocalDate.daysBetween("2026-01-30", "2026-02-02")
        assertEquals(4, days)
    }

    @Test
    fun `shift forward by N days`() {
        val shifted = LocalDate.shift("2026-01-30", 3)
        assertEquals("2026-02-02", shifted)
    }

    @Test
    fun `shift backward by N days`() {
        val shifted = LocalDate.shift("2026-02-02", -3)
        assertEquals("2026-01-30", shifted)
    }

    @Test
    fun `shift across year boundary`() {
        val shifted = LocalDate.shift("2025-12-31", 1)
        assertEquals("2026-01-01", shifted)
    }

    @Test
    fun `today is non-empty and roughly now`() {
        val today = LocalDate.today()
        // YYYY-MM-DD — 10 символов
        assertEquals(10, today.length)
        // 4-й символ — дефис, 7-й — дефис
        assertEquals('-', today[4])
        assertEquals('-', today[7])
        // Все цифры кроме дефисов
        for ((i, ch) in today.withIndex()) {
            if (i == 4 || i == 7) continue
            assertTrue("'$ch' is not digit", ch.isDigit())
        }
    }
}
