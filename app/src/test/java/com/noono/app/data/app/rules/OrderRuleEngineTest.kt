package com.noono.app.data.app.rules

import com.noono.app.data.app.entity.RelapseEntity
import com.noono.app.data.app.entity.ValourTotalEntity
import com.noono.app.data.app.enums.OrderTier
import com.noono.app.data.app.enums.OrderType
import com.noono.app.data.app.repository.util.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты чистой логики [OrderRuleEngine] (без Room/андроида).
 *
 * Покрытие:
 *  - isNightHour — границы ночного окна;
 *  - tiersEarnedByProgress / nextTarget — пороги тиров;
 *  - progressFor — маппинг типов орденов на счётчики;
 *  - daysSinceNightRelapse — якоря: ночной срыв / дата старта / сегодня;
 *  - computeStreakDays — стрик из разных источников + игнор мусорных дат.
 */
class OrderRuleEngineTest {

    // --- isNightHour -----------------------------------------------------------

    @Test
    fun `night window is 23h-05h59`() {
        assertTrue(OrderRuleEngine.isNightHour(23))
        assertTrue(OrderRuleEngine.isNightHour(0))
        assertTrue(OrderRuleEngine.isNightHour(5))
        assertFalse(OrderRuleEngine.isNightHour(6))
        assertFalse(OrderRuleEngine.isNightHour(22))
        assertFalse(OrderRuleEngine.isNightHour(12))
    }

    // --- tiersEarnedByProgress / nextTarget ------------------------------------

    @Test
    fun `no tiers below bronze threshold`() {
        assertTrue(OrderRuleEngine.tiersEarnedByProgress(OrderType.IRON_WILL, 0).isEmpty())
        assertTrue(OrderRuleEngine.tiersEarnedByProgress(OrderType.IRON_WILL, 2).isEmpty())
    }

    @Test
    fun `tiers accumulate monotonically`() {
        assertEquals(
            listOf(OrderTier.BRONZE),
            OrderRuleEngine.tiersEarnedByProgress(OrderType.IRON_WILL, 3),
        )
        assertEquals(
            listOf(OrderTier.BRONZE, OrderTier.SILVER),
            OrderRuleEngine.tiersEarnedByProgress(OrderType.IRON_WILL, 10),
        )
        assertEquals(4, OrderRuleEngine.tiersEarnedByProgress(OrderType.IRON_WILL, 100).size)
    }

    @Test
    fun `nextTarget walks tiers then null`() {
        assertEquals(3, OrderRuleEngine.nextTarget(OrderType.IRON_WILL, 0))
        assertEquals(10, OrderRuleEngine.nextTarget(OrderType.IRON_WILL, 3))
        assertEquals(100, OrderRuleEngine.nextTarget(OrderType.IRON_WILL, 30))
        assertNull(OrderRuleEngine.nextTarget(OrderType.IRON_WILL, 100))
    }

    // --- progressFor -----------------------------------------------------------

    private fun valour(totalClean: Int = 0, relapses: Int = 0) = ValourTotalEntity(
        totalCleanDays = totalClean,
        totalRelapses = relapses,
    )

    @Test
    fun `progressFor maps order types to counters`() {
        val v = valour(totalClean = 42, relapses = 2)
        assertEquals(7, OrderRuleEngine.progressFor(OrderType.IRON_WILL, 7, 0, v, 0, 0))
        assertEquals(9, OrderRuleEngine.progressFor(OrderType.NIGHT_WATCH, 0, 0, v, 0, 9))
        assertEquals(15, OrderRuleEngine.progressFor(OrderType.CHRONICLER, 0, 15, v, 0, 0))
        assertEquals(21, OrderRuleEngine.progressFor(OrderType.STEADFASTNESS, 0, 0, v, 21, 0))
        assertEquals(2, OrderRuleEngine.progressFor(OrderType.REVIVED, 0, 0, v, 0, 0))
        assertEquals(42, OrderRuleEngine.progressFor(OrderType.GRAND_MASTER, 0, 0, v, 0, 0))
    }

    @Test
    fun `progressFor coerces negatives to zero`() {
        val v = valour()
        assertEquals(0, OrderRuleEngine.progressFor(OrderType.IRON_WILL, -5, 0, v, 0, 0))
    }

    // --- daysSinceNightRelapse -------------------------------------------------

    /** Epoch для локального часа дня заданной даты — TZ-независимая конструкция. */
    private fun atHour(date: String, hour: Int): Long =
        LocalDate.toEpochStartOfDay(date) + hour * 3_600_000L

    private fun relapse(date: String, hour: Int) = RelapseEntity(
        datetime = atHour(date, hour),
        dayId = date,
        tagsCsv = "test",
    )

    @Test
    fun `daysSinceNightRelapse zero without data`() {
        assertEquals(0, OrderRuleEngine.daysSinceNightRelapse(emptyList(), null, "2026-06-20"))
    }

    @Test
    fun `daysSinceNightRelapse counts from startDate when no night relapse`() {
        // start 15-е, сегодня 20-е: daysBetween=6, минус день самого якоря = 5.
        assertEquals(
            5,
            OrderRuleEngine.daysSinceNightRelapse(emptyList(), "2026-06-15", "2026-06-20"),
        )
    }

    @Test
    fun `daysSinceNightRelapse ignores day-time relapses`() {
        val dayTimeOnly = listOf(relapse("2026-06-17", 14))
        assertEquals(
            5,
            OrderRuleEngine.daysSinceNightRelapse(dayTimeOnly, "2026-06-15", "2026-06-20"),
        )
    }

    @Test
    fun `daysSinceNightRelapse anchors on last night relapse`() {
        val relapses = listOf(
            relapse("2026-06-17", 23), // ночной 17-го
            relapse("2026-06-18", 14), // дневной позже — не якорь
        )
        // Ночь 17-го → чистые дни: 18, 19, 20 = 3.
        assertEquals(3, OrderRuleEngine.daysSinceNightRelapse(relapses, "2026-01-01", "2026-06-20"))
    }

    @Test
    fun `daysSinceNightRelapse rejects invalid startDate`() {
        assertEquals(
            0,
            OrderRuleEngine.daysSinceNightRelapse(emptyList(), "not-a-date", "2026-06-20"),
        )
    }

    // --- computeStreakDays -----------------------------------------------------

    @Test
    fun `streak from currentStreakStart wins`() {
        val v = ValourTotalEntity(currentStreakStart = "2026-06-10")
        assertEquals(11, OrderRuleEngine.computeStreakDays(v, "2026-01-01", "2026-06-20"))
    }

    @Test
    fun `streak falls back to days after last relapse`() {
        val v = ValourTotalEntity(lastRelapseDate = "2026-06-17")
        // Срыв 17-го → чистых после: 18,19,20 = 3.
        assertEquals(3, OrderRuleEngine.computeStreakDays(v, "2026-01-01", "2026-06-20"))
    }

    @Test
    fun `streak falls back to startDate`() {
        val v = ValourTotalEntity()
        assertEquals(6, OrderRuleEngine.computeStreakDays(v, "2026-06-15", "2026-06-20"))
    }

    @Test
    fun `streak ignores invalid stored dates`() {
        val v = ValourTotalEntity(currentStreakStart = "garbage", lastRelapseDate = "2026-99-99")
        assertEquals(6, OrderRuleEngine.computeStreakDays(v, "2026-06-15", "2026-06-20"))
        assertEquals(0, OrderRuleEngine.computeStreakDays(v, null, "2026-06-20"))
    }
}
