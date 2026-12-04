package com.noono.app.system.hardmode

import kotlin.random.Random

/**
 * Генератор математических примеров для «Битвы за щит» (rule-based, офлайн).
 *
 * Задача челленджа — создать «трение» на 30–60 секунд: пик тяги за это
 * время спадает, а счёт переключает мозг в рациональный режим. Поэтому
 * примеры должны быть решаемыми, но не мгновенными.
 *
 * Три уровня (по номеру примера в битве):
 *  0 — сложение/вычитание двузначных;
 *  1 — сложение/вычитание трёхзначных;
 *  2 — умножение однозначного на двузначное.
 */
object MathChallenge {

    data class Problem(
        val text: String,
        val answer: Int,
    )

    /** Количество примеров в одной битве. */
    const val BATTLE_SIZE = 3

    /** Время на один пример, секунд. */
    const val SECONDS_PER_PROBLEM = 20

    /** Сгенерировать один пример уровня [level] (0..2, клампится). */
    fun generate(level: Int, random: Random = Random): Problem {
        return when (level.coerceIn(0, 2)) {
            0 -> addSub(random, min = 11, max = 99)
            1 -> addSub(random, min = 101, max = 999)
            else -> multiply(random)
        }
    }

    /** Набор примеров на битву: сложность растёт к финалу. */
    fun generateBattle(random: Random = Random): List<Problem> =
        List(BATTLE_SIZE) { i -> generate(level = i, random = random) }

    private fun addSub(random: Random, min: Int, max: Int): Problem {
        val a = random.nextInt(min, max + 1)
        val b = random.nextInt(min, max + 1)
        return if (random.nextBoolean()) {
            Problem("$a + $b", a + b)
        } else {
            // Вычитание без отрицательных ответов: большее минус меньшее.
            val hi = maxOf(a, b)
            val lo = minOf(a, b)
            Problem("$hi − $lo", hi - lo)
        }
    }

    private fun multiply(random: Random): Problem {
        val a = random.nextInt(3, 10) // 3..9
        val b = random.nextInt(11, 30) // 11..29
        // Порядок множителей случайный, чтобы пример не читался шаблонно.
        return if (random.nextBoolean()) {
            Problem("$a × $b", a * b)
        } else {
            Problem("$b × $a", a * b)
        }
    }
}
