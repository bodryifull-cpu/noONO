package com.noono.app.system.reminder

import com.noono.app.data.app.repository.util.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты чистой логики [CheckinReminderScheduler.nextTriggerMillis].
 * Эпохи строятся через [LocalDate] в локальном TZ — детерминированно.
 */
class CheckinReminderSchedulerTest {

    /** Полдень локального дня — удобная опорная точка. */
    private fun noonOf(date: String): Long = LocalDate.toEpochStartOfDay(date) + 12 * 3_600_000L

    @Test
    fun `null for malformed time`() {
        assertNull(CheckinReminderScheduler.nextTriggerMillis("abc"))
        assertNull(CheckinReminderScheduler.nextTriggerMillis("25:00"))
        assertNull(CheckinReminderScheduler.nextTriggerMillis("20:60"))
        assertNull(CheckinReminderScheduler.nextTriggerMillis("2:00"))
        assertNull(CheckinReminderScheduler.nextTriggerMillis(""))
    }

    @Test
    fun `same day when time is in future`() {
        val today = LocalDate.today()
        val now = noonOf(today) // 12:00
        val trigger = CheckinReminderScheduler.nextTriggerMillis("20:00", now)
        assertTrue(trigger != null)
        // 20:00 того же дня > 12:00.
        assertEquals(LocalDate.fromEpoch(trigger!!), today)
        assertTrue(trigger > now)
    }

    @Test
    fun `next day when time already passed`() {
        val today = LocalDate.today()
        val now = noonOf(today) // 12:00
        val trigger = CheckinReminderScheduler.nextTriggerMillis("08:00", now)!!
        // 08:00 уже прошло → завтра.
        assertEquals(LocalDate.shift(today, 1), LocalDate.fromEpoch(trigger))
        assertTrue(trigger > now)
    }

    @Test
    fun `boundary minute 2359 is accepted`() {
        val today = LocalDate.today()
        val now = LocalDate.toEpochStartOfDay(today) // 00:00
        val trigger = CheckinReminderScheduler.nextTriggerMillis("23:59", now)!!
        assertEquals(today, LocalDate.fromEpoch(trigger))
    }
}
