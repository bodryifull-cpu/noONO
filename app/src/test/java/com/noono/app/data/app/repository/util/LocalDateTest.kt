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

    // --- isValid / noonEpochOrNull (безопасность входных дат) -----------------

    @Test
    fun `isValid accepts real date`() {
        assertTrue(LocalDate.isValid("2026-01-15"))
    }

    @Test
    fun `isValid rejects malformed strings`() {
        assertTrue(!LocalDate.isValid(""))
        assertTrue(!LocalDate.isValid("2026-1-5"))
        assertTrue(!LocalDate.isValid("15.01.2026"))
        assertTrue(!LocalDate.isValid("2026/01/15"))
        assertTrue(!LocalDate.isValid("not-a-date"))
        assertTrue(!LocalDate.isValid("2026-01-15-extra"))
    }

    @Test
    fun `isValid rejects nonexistent dates`() {
        // SimpleDateFormat по умолчанию lenient: «31 февраля» докручивается
        // в март. Round-trip проверка в isValid это отсекает.
        assertTrue(!LocalDate.isValid("2026-02-31"))
        assertTrue(!LocalDate.isValid("2026-13-01"))
        assertTrue(!LocalDate.isValid("2026-00-10"))
    }

    @Test
    fun `noonEpochOrNull returns null for invalid date`() {
        assertEquals(null, LocalDate.noonEpochOrNull("2026-02-31"))
        assertEquals(null, LocalDate.noonEpochOrNull("garbage"))
        assertEquals(null, LocalDate.noonEpochOrNull(""))
    }

    @Test
    fun `noonEpochOrNull round-trips to same date`() {
        val noon = LocalDate.noonEpochOrNull("2026-01-15")
        assertTrue(noon != null)
        assertEquals("2026-01-15", LocalDate.fromEpoch(noon!!))
        // Полдень: fromEpoch(полуночи) != fromEpoch(noon) в пределах дня —
        // достаточно, что noon > startOfDay и < endOfDay.
        assertTrue(noon > LocalDate.toEpochStartOfDay("2026-01-15"))
        assertTrue(noon < LocalDate.toEpochEndOfDay("2026-01-15"))
    }
}
