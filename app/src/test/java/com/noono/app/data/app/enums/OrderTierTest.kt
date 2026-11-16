package com.noono.app.data.app.enums

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Тесты для [OrderTier.forProgress] — вычисление ДОСТИГНУТОГО тира по прогрессу.
 *
 * Семантика: тир = максимальный порог, который покрыт прогрессом
 * (progress >= threshold). Между порогами остаётся предыдущий тир.
 * IRON_WILL: bronze=3, silver=10, gold=30, grand=100.
 */
class OrderTierTest {

    @Test
    fun `bronze at minimum threshold`() {
        val t = OrderType.IRON_WILL.thresholds
        assertEquals(OrderTier.BRONZE, OrderTier.forProgress(OrderType.IRON_WILL, t.bronze))
    }

    @Test
    fun `bronze holds between bronze and silver`() {
        val t = OrderType.IRON_WILL.thresholds
        // 4 (bronze+1) — ещё БРОНЗА, серебро только с 10.
        assertEquals(OrderTier.BRONZE, OrderTier.forProgress(OrderType.IRON_WILL, t.bronze + 1))
        assertEquals(OrderTier.SILVER, OrderTier.forProgress(OrderType.IRON_WILL, t.silver))
    }

    @Test
    fun `silver holds between silver and gold`() {
        val t = OrderType.IRON_WILL.thresholds
        assertEquals(OrderTier.SILVER, OrderTier.forProgress(OrderType.IRON_WILL, t.silver + 1))
        assertEquals(OrderTier.GOLD, OrderTier.forProgress(OrderType.IRON_WILL, t.gold))
    }

    @Test
    fun `grand at maximum threshold`() {
        val t = OrderType.IRON_WILL.thresholds
        assertEquals(OrderTier.GRAND, OrderTier.forProgress(OrderType.IRON_WILL, t.grand))
        assertEquals(OrderTier.GRAND, OrderTier.forProgress(OrderType.IRON_WILL, t.grand * 2))
    }
}
