package com.noono.app.data.app.enums

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Контрактные тесты: гарантируем, что награды за подвиги НЕ меняются
 * случайно (иначе сломается баланс «Доблести» в уже выпущенных версиях).
 *
 * Эти числа — часть пользовательского опыта. Если их нужно поменять —
 * меняйте осознанно и через миграцию данных в v2.
 */
class DailyDeedTypeTest {

    @Test
    fun `MORNING_OATH awards 10 valour`() {
        assertEquals(10, DailyDeedType.MORNING_OATH.valour)
    }

    @Test
    fun `REPELLED_ASSAULT awards 25 valour - highest single deed`() {
        assertEquals(25, DailyDeedType.REPELLED_ASSAULT.valour)
    }

    @Test
    fun `PEN_CONFESSION awards 15 valour`() {
        assertEquals(15, DailyDeedType.PEN_CONFESSION.valour)
    }

    @Test
    fun `MIND_PATROL awards 20 valour`() {
        assertEquals(20, DailyDeedType.MIND_PATROL.valour)
    }

    @Test
    fun `NIGHT_GUARD awards 30 valour - bonus for night safety`() {
        assertEquals(30, DailyDeedType.NIGHT_GUARD.valour)
    }

    @Test
    fun `all valour values are positive`() {
        for (type in DailyDeedType.values()) {
            assertTrue("${type.name} has non-positive valour", type.valour > 0)
        }
    }

    @Test
    fun `max single day valour is achievable (10 + 25 + 15 + 20 + 30 = 100)`() {
        val max = DailyDeedType.values().sumOf { it.valour }
        assertEquals(100, max)
    }
}
