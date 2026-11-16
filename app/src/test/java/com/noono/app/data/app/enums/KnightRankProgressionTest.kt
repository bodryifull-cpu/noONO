package com.noono.app.data.app.enums

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Контрактные тесты: гарантируем, что пороги рангов достижимы и логически
 * согласованы с суммарной Доблестью от подвигов.
 *
 * Если все 5 подвигов делать каждый день:
 *  100 доблести/день × 5 дней = 500 → SQUIRE
 *  100 × 20 дней = 2000 → KNIGHT
 *  100 × 50 дней = 5000 → COMMANDER
 *  100 × 150 дней = 15000 → GRAND_MASTER
 *
 * Это соразмерно: ~5 дней до Оруженосца, ~20 до Рыцаря, ~50 до Командора,
 * ~150 дней до Гранд-мастера.
 */
class KnightRankProgressionTest {

    @Test
    fun `thresholds are monotonically increasing`() {
        val ranks = KnightRank.values()
        for (i in 1 until ranks.size) {
            assertTrue(
                "${ranks[i - 1]} (${ranks[i - 1].minValour}) must be < ${ranks[i]} (${ranks[i].minValour})",
                ranks[i - 1].minValour < ranks[i].minValour,
            )
        }
    }

    @Test
    fun `SQUIRE achievable in ~5 days of perfect deeds`() {
        val daysToSquire = Math.ceil(KnightRank.SQUIRE.minValour / 100.0).toInt()
        assertTrue("SQUIRE should be reachable within a week", daysToSquire <= 7)
    }

    @Test
    fun `KNIGHT achievable in ~3 weeks of perfect deeds`() {
        val daysToKnight = Math.ceil(KnightRank.KNIGHT.minValour / 100.0).toInt()
        assertTrue("KNIGHT should be reachable within a month", daysToKnight <= 31)
    }

    @Test
    fun `COMMANDER achievable in ~2 months of perfect deeds`() {
        val daysToCommander = Math.ceil(KnightRank.COMMANDER.minValour / 100.0).toInt()
        assertTrue("COMMANDER should be reachable within 2 months", daysToCommander <= 75)
    }

    @Test
    fun `GRAND_MASTER achievable in ~5 months of perfect deeds`() {
        val daysToGrandMaster = Math.ceil(KnightRank.GRAND_MASTER.minValour / 100.0).toInt()
        assertTrue(
            "GRAND_MASTER should be reachable within ~6 months",
            daysToGrandMaster <= 200,
        )
    }

    @Test
    fun `all ranks have a non-empty motto and displayName`() {
        for (rank in KnightRank.values()) {
            assertTrue("${rank.name} has empty motto", rank.motto.isNotBlank())
            assertTrue("${rank.name} has empty displayName", rank.displayName.isNotBlank())
            assertTrue("${rank.name} has empty symbol", rank.symbol.isNotBlank())
        }
    }
}
