package com.noono.app.system.hardmode

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты генератора «Битвы за щит».
 *
 * Проверяем инварианты, критичные для механики:
 *  - ответ всегда совпадает с выражением (иначе челлендж нечестный);
 *  - вычитание без отрицательных результатов;
 *  - уровни соответствуют заявленной сложности;
 *  - битва из трёх примеров с ростом сложности.
 */
class MathChallengeTest {

    /** Извлечь числа из текста примера (числа разделены пробелами и знаком). */
    private fun numbersOf(text: String): List<Int> =
        text.split(" ", "−", "+", "×")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { it.toInt() }

    @Test
    fun `answer always matches the expression`() {
        val random = Random(42)
        repeat(200) { i ->
            val p = MathChallenge.generate(level = i % 3, random = random)
            val nums = numbersOf(p.text)
            val expected = when {
                "+" in p.text -> nums[0] + nums[1]
                "−" in p.text -> nums[0] - nums[1]
                "×" in p.text -> nums[0] * nums[1]
                else -> error("unknown op in ${p.text}")
            }
            assertEquals("пример '${p.text}'", expected, p.answer)
        }
    }

    @Test
    fun `subtraction never produces negative answers`() {
        val random = Random(7)
        repeat(200) { i ->
            val p = MathChallenge.generate(level = i % 2, random = random)
            assertTrue("'${p.text}' = ${p.answer}", p.answer >= 0)
        }
    }

    @Test
    fun `level zero uses two-digit numbers`() {
        val random = Random(1)
        repeat(50) {
            val p = MathChallenge.generate(level = 0, random = random)
            assertTrue(numbersOf(p.text).all { it in 11..99 })
        }
    }

    @Test
    fun `level one uses three-digit numbers`() {
        val random = Random(2)
        repeat(50) {
            val p = MathChallenge.generate(level = 1, random = random)
            assertTrue(numbersOf(p.text).all { it in 101..999 })
        }
    }

    @Test
    fun `level two is multiplication with bounded factors`() {
        val random = Random(3)
        repeat(50) {
            val p = MathChallenge.generate(level = 2, random = random)
            assertTrue("×" in p.text)
            val nums = numbersOf(p.text)
            assertTrue(nums[0] in 3..29 && nums[1] in 3..29)
        }
    }

    @Test
    fun `battle has three problems with rising levels`() {
        val battle = MathChallenge.generateBattle(Random(5))
        assertEquals(MathChallenge.BATTLE_SIZE, battle.size)
        // Первый — двузначные, второй — трёхзначные, третий — умножение.
        assertTrue(numbersOf(battle[0].text).all { it in 11..99 })
        assertTrue(numbersOf(battle[1].text).all { it in 101..999 })
        assertTrue("×" in battle[2].text)
    }

    @Test
    fun `out-of-range level is clamped safely`() {
        val random = Random(9)
        val low = MathChallenge.generate(level = -5, random = random)
        val high = MathChallenge.generate(level = 99, random = random)
        assertTrue(numbersOf(low.text).all { it in 11..99 })
        assertTrue("×" in high.text)
    }
}
