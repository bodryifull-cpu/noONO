package com.noono.app.data.app.rules

/**
 * Rule-based аналитический движок (БЕЗ ИИ). Чистые функции — юнит-тестируемы.
 *
 * Три инструмента:
 *  - [heatmap]     — тепловая карта «день недели × час» по epoch-событиям;
 *  - [associationRules] — ассоциативные правила по тегам срывов
 *                    («если A, то и B в ≥60% случаев, минимум 3 события»);
 *  - [wordFrequency]    — частотный анализ текста (без стоп-слов).
 */
object AnalyticsEngine {

    /** Тепловая карта: 7 строк (Пн..Вс) × 24 часа, значения — количество событий. */
    class Heatmap(val cells: Array<IntArray>) {
        init {
            require(cells.size == 7) { "heatmap must have 7 day rows" }
            require(cells.all { it.size == 24 }) { "each row must have 24 hour cells" }
        }

        fun dayRow(isoDayOfWeek: Int): IntArray = cells[(isoDayOfWeek - 1).coerceIn(0, 6)]
        fun max(): Int = cells.maxOf { row -> row.maxOrNull() ?: 0 }
    }

    /**
     * Собрать тепловую карту из epoch-событий.
     *
     * @param epochs epoch millis; пустой список → нулевая карта (не ошибка);
     * @param hourOfDay TZ-зависимый экстрактор часа (инжектится для тестов);
     * @param dayOfWeek ISO-экстрактор дня недели 1..7.
     */
    fun heatmap(
        epochs: List<Long>,
        hourOfDay: (Long) -> Int = { com.noono.app.data.app.repository.util.LocalDate.hourOfDay(it) },
        dayOfWeek: (Long) -> Int = { com.noono.app.data.app.repository.util.LocalDate.dayOfWeek(it) },
    ): Heatmap {
        val cells = Array(7) { IntArray(24) }
        for (epoch in epochs) {
            val day = (dayOfWeek(epoch) - 1).coerceIn(0, 6)
            val hour = hourOfDay(epoch).coerceIn(0, 23)
            cells[day][hour] += 1
        }
        return Heatmap(cells)
    }

    /** Ассоциативное правило: тег A статистически ведёт к тегу B. */
    data class AssociationRule(
        val antecedent: String,
        val consequent: String,
        /** Сколько срывов содержали оба тега. */
        val support: Int,
        /** Доля срывов с A, где встретился и B (0..1). */
        val confidence: Float,
    )

    /**
     * Ассоциативные правила по наборам тегов срывов.
     *
     * @param tagSets по одному набору тегов на срыв (уже нормализованы:
     *                lowercase, без пустых);
     * @param minSupport минимум событий с обоими тегами (по спецификации 2.7 — 3);
     * @param minConfidence минимальная доля (по спецификации — 0.6).
     */
    fun associationRules(
        tagSets: List<Set<String>>,
        minSupport: Int = 3,
        minConfidence: Float = 0.6f,
    ): List<AssociationRule> {
        if (tagSets.isEmpty() || minSupport <= 0) return emptyList()

        val tagCount = HashMap<String, Int>()
        for (tags in tagSets) {
            for (tag in tags) tagCount[tag] = (tagCount[tag] ?: 0) + 1
        }

        val rules = mutableListOf<AssociationRule>()
        val tags = tagCount.keys.toList()
        for (antecedent in tags) {
            val antecedentCount = tagCount.getValue(antecedent)
            if (antecedentCount <= 0) continue
            for (consequent in tags) {
                if (antecedent == consequent) continue
                // Число срывов с ОБОИМИ тегами — support правила.
                val both = tagSets.count { antecedent in it && consequent in it }
                if (both < minSupport) continue
                val confidence = both.toFloat() / antecedentCount.toFloat()
                if (confidence >= minConfidence) {
                    rules.add(AssociationRule(antecedent, consequent, both, confidence))
                }
            }
        }
        return rules.sortedWith(compareByDescending<AssociationRule> { it.confidence }.thenBy { it.support })
    }

    /** Русские стоп-слова для частотного анализа (малый практичный набор). */
    private val STOP_WORDS = setOf(
        "и", "в", "на", "с", "я", "не", "что", "это", "как", "а", "по", "от",
        "у", "о", "за", "до", "из", "но", "да", "он", "она", "они", "мы", "ты",
        "вы", "его", "ее", "их", "мой", "мне", "меня", "был", "была", "были",
        "есть", "было", "или", "для", "меня", "мне", "когда", "уже", "все",
        "бы", "так", "очень", "просто", "потом", "решил", "решила",
    )

    /**
     * Частотный анализ текста: топ-N слов (кириллица/латиница, ≥3 букв,
     * без стоп-слов). Токенизация — по не-буквам, без регулярок извне.
     */
    fun wordFrequency(texts: List<String>, topN: Int = 10): List<Pair<String, Int>> {
        if (texts.isEmpty() || topN <= 0) return emptyList()
        val counts = HashMap<String, Int>()
        for (text in texts) {
            val tokens = text.lowercase().split(Regex("[^a-zа-яё0-9]+"))
            for (token in tokens) {
                if (token.length < 3) continue
                if (token in STOP_WORDS) continue
                counts[token] = (counts[token] ?: 0) + 1
            }
        }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(topN)
            .map { it.key to it.value }
    }
}
