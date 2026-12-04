package com.noono.app.system.riskwindow

/**
 * Чистая логика риск-окна (ФАЗА 3.4): активно ли окно в данный час.
 *
 * Окно может переходить через полночь (например, 22:00–02:00) —
 * типичный «опасный» промежуток.
 */
object RiskWindow {

    /**
     * Активно ли риск-окно в час [hour] (0..23).
     *
     * @param startHour час начала (0..23)
     * @param endHour час конца (0..23, НЕ включается)
     *
     * Примеры:
     *  - isActive(23, 22, 2) == true  (окно через полночь)
     *  - isActive(1, 22, 2)  == true
     *  - isActive(3, 22, 2)  == false
     *  - isActive(12, 9, 18) == true  (обычное окно)
     *  - start == end → окно выключено (false)
     */
    fun isActive(hour: Int, startHour: Int, endHour: Int): Boolean {
        val h = hour.coerceIn(0, 23)
        val s = startHour.coerceIn(0, 23)
        val e = endHour.coerceIn(0, 23)
        if (s == e) return false
        return if (s < e) {
            h in s until e
        } else {
            // Окно через полночь: [s..23] ∪ [0..e)
            h >= s || h < e
        }
    }

    /**
     * Предложить риск-окно по гистограмме активности (связка 2.7 → 3.4).
     *
     * Берём 3-часовое окно с максимальной суммой событий. Возвращает
     * (start, end) или null, если данных мало (< [minEvents]) — предлагать
     * окно по шуму нельзя.
     */
    fun suggestWindow(hourHistogram: IntArray, minEvents: Int = 3): Pair<Int, Int>? {
        if (hourHistogram.size != 24) return null
        if (hourHistogram.sum() < minEvents) return null
        var bestStart = 0
        var bestSum = -1
        for (start in 0..23) {
            val sum = (0 until 3).sumOf { hourHistogram[(start + it) % 24] }
            if (sum > bestSum) {
                bestSum = sum
                bestStart = start
            }
        }
        return bestStart to (bestStart + 3) % 24
    }
}
