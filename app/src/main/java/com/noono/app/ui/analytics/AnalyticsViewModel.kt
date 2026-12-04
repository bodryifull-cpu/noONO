package com.noono.app.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.noono.app.data.app.dao.TriggerCount
import com.noono.app.data.app.repository.DayRepository
import com.noono.app.data.app.repository.RelapseRepository
import com.noono.app.data.app.repository.UrgeRepository
import com.noono.app.data.app.repository.util.LocalDate
import com.noono.app.data.app.rules.AnalyticsEngine
import com.noono.app.data.app.rules.AnalyticsEngine.AssociationRule
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Одна неделя динамики: метка + доля чистых дней (0..1). */
data class WeekBar(
    val label: String,
    val cleanFraction: Float,
    val cleanDays: Int,
    val totalDays: Int,
)

/**
 * Состояние аналитики (rule-based, БЕЗ ИИ — всё считается локально).
 *
 * @property topTriggers топ-теги срывов за всё время;
 * @property heatmap тепловая карта «день недели × час» (срывы + тяги, 90 дней);
 * @property weekBars последние 8 недель — доля чистых дней;
 * @property rules ассоциативные правила (≥3 событий, ≥60%);
 * @property topWords частотный анализ текстов срывов.
 */
data class AnalyticsUiState(
    val topTriggers: List<TriggerCount> = emptyList(),
    val heatmap: AnalyticsEngine.Heatmap? = null,
    val weekBars: List<WeekBar> = emptyList(),
    val rules: List<AssociationRule> = emptyList(),
    val topWords: List<Pair<String, Int>> = emptyList(),
    /** Сколько попыток пробить щит зафиксировано (журнал AccessAttempt). */
    val shieldAttempts: Int = 0,
    /** Топ доменов, которые дозор отбивал. */
    val topBlockedDomains: List<Pair<String, Int>> = emptyList(),
    val hasData: Boolean = false,
)

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    relapseRepository: RelapseRepository,
    urgeRepository: UrgeRepository,
    dayRepository: DayRepository,
    blockerDao: com.noono.app.data.blocker.BlockerDao,
) : ViewModel() {

    val uiState: StateFlow<AnalyticsUiState> = combine(
        relapseRepository.observeAll(),
        urgeRepository.observeAll(),
        dayRepository.observeAll(),
        blockerDao.observeRecent(500),
    ) { relapses, urges, days, attempts ->
        buildState(relapses, urges, days, attempts)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AnalyticsUiState(),
    )

    private fun buildState(
        relapses: List<com.noono.app.data.app.entity.RelapseEntity>,
        urges: List<com.noono.app.data.app.entity.UrgeEntity>,
        days: List<com.noono.app.data.app.entity.DayEntity>,
        attempts: List<com.noono.app.data.blocker.AccessAttemptEntity>,
    ): AnalyticsUiState {
        val now = System.currentTimeMillis()
        val windowStart = now - WINDOW_MILLIS

        val windowRelapses = relapses.filter { it.datetime >= windowStart }
        val windowUrges = urges.filter { it.datetime >= windowStart }

        // Тепловая карта: срывы (вес 2) + тяги (вес 1) — ранения «горячее».
        val heatEvents = windowRelapses.flatMap { listOf(it.datetime, it.datetime) } +
            windowUrges.map { it.datetime }
        val heatmap = AnalyticsEngine.heatmap(heatEvents)

        // Топ-триггеры: агрегация через боевую проверенную функцию репозитория.
        val topTriggers = RelapseRepository.aggregateTriggerTags(
            relapses.map { it.tagsCsv },
            topN = 8,
        )

        // Ассоциативные правила по наборам тегов срывов (мин. 3 события, 60%).
        val tagSets = relapses
            .map { csv ->
                csv.tagsCsv.split(',')
                    .map { it.trim().lowercase() }
                    .filter { it.isNotBlank() && it != "sos_overflow" }
                    .toSet()
            }
            .filter { it.isNotEmpty() }
        val rules = AnalyticsEngine.associationRules(tagSets)

        // Частотный анализ текстов срывов (без стоп-слов).
        val topWords = AnalyticsEngine.wordFrequency(
            relapses.mapNotNull { it.freeText },
            topN = 12,
        )

        // Журнал щита (3.2): топ доменов, которые дозор отбивал.
        val blockedAttempts = attempts.filter { it.blocked }
        val topBlockedDomains = blockedAttempts
            .groupingBy { it.domain }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(8)
            .map { it.key to it.value }

        return AnalyticsUiState(
            topTriggers = topTriggers,
            heatmap = heatmap,
            weekBars = buildWeekBars(days),
            rules = rules,
            topWords = topWords,
            shieldAttempts = blockedAttempts.size,
            topBlockedDomains = topBlockedDomains,
            hasData = relapses.isNotEmpty() || urges.isNotEmpty() || days.isNotEmpty() ||
                blockedAttempts.isNotEmpty(),
        )
    }

    /** Последние 8 недель (Пн-вс): доля чистых дней среди отмеченных. */
    private fun buildWeekBars(
        days: List<com.noono.app.data.app.entity.DayEntity>,
    ): List<WeekBar> {
        if (days.isEmpty()) return emptyList()
        // Группируем по понедельнику недели.
        val byWeek = HashMap<String, MutableList<com.noono.app.data.app.entity.DayEntity>>()
        for (day in days) {
            val monday = mondayOf(day.date)
            byWeek.getOrPut(monday) { mutableListOf() }.add(day)
        }
        return byWeek.entries
            .sortedBy { it.key }
            .takeLast(WEEKS)
            .map { (monday, weekDays) ->
                val clean = weekDays.count {
                    it.status == com.noono.app.data.app.enums.DayStatus.CLEAN ||
                        it.status == com.noono.app.data.app.enums.DayStatus.URGE_WON
                }
                val total = weekDays.size.coerceAtLeast(1)
                WeekBar(
                    label = monday.substring(5), // MM-dd
                    cleanFraction = clean.toFloat() / total,
                    cleanDays = clean,
                    totalDays = weekDays.size,
                )
            }
    }

    /** Понедельник недели для даты YYYY-MM-DD (TZ-безопасно, через epoch). */
    private fun mondayOf(date: String): String {
        if (!LocalDate.isValid(date)) return date
        val start = LocalDate.toEpochStartOfDay(date)
        val isoDay = LocalDate.dayOfWeek(start) // 1=Пн..7=Вс
        val shiftBack = isoDay - 1
        return if (shiftBack == 0) date else LocalDate.shift(date, -shiftBack)
    }

    companion object {
        private const val WINDOW_MILLIS = 90L * 24 * 60 * 60 * 1000
        private const val WEEKS = 8
    }
}
