package com.noono.app.system.riskwindow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты чистой логики риск-окна (ФАЗА 3.4).
 */
class RiskWindowTest {

    // --- isActive ----------------------------------------------------------------

    @Test
    fun `ordinary window start to end exclusive`() {
        assertTrue(RiskWindow.isActive(9, 9, 18))
        assertTrue(RiskWindow.isActive(17, 9, 18))
        assertFalse(RiskWindow.isActive(18, 9, 18)) // конец не включается
        assertFalse(RiskWindow.isActive(8, 9, 18))
    }

    @Test
    fun `overnight window crosses midnight`() {
        assertTrue(RiskWindow.isActive(22, 22, 2))
        assertTrue(RiskWindow.isActive(23, 22, 2))
        assertTrue(RiskWindow.isActive(0, 22, 2))
        assertTrue(RiskWindow.isActive(1, 22, 2))
        assertFalse(RiskWindow.isActive(2, 22, 2))
        assertFalse(RiskWindow.isActive(12, 22, 2))
    }

    @Test
    fun `start equals end means disabled`() {
        for (h in 0..23) {
            assertFalse(RiskWindow.isActive(h, 10, 10))
        }
    }

    @Test
    fun `out of range hours are clamped safely`() {
        assertFalse(RiskWindow.isActive(-5, 9, 18))
        assertFalse(RiskWindow.isActive(99, 9, 18)) // клампится в 23 — вне окна 9..18
        assertTrue(RiskWindow.isActive(99, 20, 2)) // 23 в окне 20..02 — да
    }

    // --- suggestWindow -------------------------------------------------------------

    @Test
    fun `null when not enough data`() {
        val histogram = IntArray(24)
        histogram[23] = 2 // сумма 2 < 3
        assertNull(RiskWindow.suggestWindow(histogram))
    }

    @Test
    fun `picks 3-hour window with max events`() {
        val histogram = IntArray(24)
        histogram[23] = 5
        histogram[0] = 4
        histogram[1] = 3
        val (start, end) = RiskWindow.suggestWindow(histogram)!!
        // Лучшее окно из 3 часов накрывает 23,0,1 → старт в 22 или 23.
        assertTrue(start == 22 || start == 23)
        assertEquals((start + 3) % 24, end)
    }

    @Test
    fun `suggestion window wraps around midnight`() {
        val histogram = IntArray(24)
        histogram[22] = 3
        histogram[23] = 3
        histogram[0] = 3
        val (start, end) = RiskWindow.suggestWindow(histogram)!!
        assertEquals(22, start)
        assertEquals(1, end)
    }

    @Test
    fun `invalid histogram size returns null`() {
        assertNull(RiskWindow.suggestWindow(IntArray(10) { 5 }))
    }
}
