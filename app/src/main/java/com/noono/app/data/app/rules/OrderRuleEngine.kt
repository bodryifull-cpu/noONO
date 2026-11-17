package com.noono.app.data.app.rules

import com.noono.app.data.app.entity.OrderEntity
import com.noono.app.data.app.entity.RelapseEntity
import com.noono.app.data.app.entity.ValourTotalEntity
import com.noono.app.data.app.enums.OrderTier
import com.noono.app.data.app.enums.OrderType
import com.noono.app.data.app.repository.DiaryRepository
import com.noono.app.data.app.repository.KnightRankRepository
import com.noono.app.data.app.repository.OrderRepository
import com.noono.app.data.app.repository.RelapseRepository
import com.noono.app.data.app.repository.SettingsRepository
import com.noono.app.data.app.repository.UrgeRepository
import com.noono.app.data.app.repository.ValourRepository
import com.noono.app.data.app.repository.util.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

/**
 * Прогресс одного ордена для UI.
 *
 * @property earned тиры, уже в коллекции;
 * @property progress текущее значение счётчика (тяги/дни/записи);
 * @property target порог СЛЕДУЮЩЕГО тира; null — все тиры получены.
 */
data class OrderProgress(
    val type: OrderType,
    val earned: Set<OrderTier>,
    val progress: Int,
    val target: Int?,
) {
    /** Доля пути к следующему тиру (0..1) для прогресс-бара. */
    val fraction: Float
        get() {
            val t = target ?: return 1f
            if (t <= 0) return 1f
            val prev = earned.maxByOrNull { tierRank(it) }?.let { tierRank(it) } ?: 0
            return (progress.toFloat() / t).coerceIn(0f, 1f)
        }

    private fun tierRank(tier: OrderTier): Int = when (tier) {
        OrderTier.BRONZE -> 1
        OrderTier.SILVER -> 2
        OrderTier.GOLD -> 3
        OrderTier.GRAND -> 4
    }
}

/**
 * Движок вручения орденов и повышения ранга (rule-based, БЕЗ ИИ).
 *
 * Подход — СОСТОЯНИЕ, а не события: после любого изменения valour_total
 * (а меняется оно при КАЖДОМ значимом событии: подвиг, чистый день,
 * отражённая тяга, срыв, запись дневника) движок пересчитывает прогресс
 * всех орденов из текущего состояния БД и вручает недостающие тиры.
 *
 * Свойства, дающие безопасность:
 *  - ИДЕМПОТЕНТНОСТЬ: повторный evaluate() ничего не задваивает —
 *    вручение идёт через UNIQUE(type, tier) IGNORE в OrderRepository;
 *  - НЕТ ПЕТЛИ: награждение не меняет valour_total, коллектор не реагирует
 *    на собственные записи;
 *  - ПОНИЖЕНИЙ НЕТ: тиры и ранг только растут (анти-стыд);
 *  - АТОМАРНОСТЬ: evaluate() сериализован — конкурентные события видят
 *    последнее состояние счётчиков.
 */
@Singleton
class OrderRuleEngine @Inject constructor(
    private val valourRepository: ValourRepository,
    private val urgeRepository: UrgeRepository,
    private val diaryRepository: DiaryRepository,
    private val relapseRepository: RelapseRepository,
    private val orderRepository: OrderRepository,
    private val knightRankRepository: KnightRankRepository,
    private val settingsRepository: SettingsRepository,
) {

    /** Актуальный прогресс всех орденов — реактивно для UI (Home, Зал Славы). */
    private val _progress = MutableStateFlow<List<OrderProgress>>(emptyList())
    val progress: StateFlow<List<OrderProgress>> = _progress.asStateFlow()

    /**
     * События «орден вручён». Горячий SharedFlow: церемония показывается
     * глобально (поверх любого экрана) сразу после награждения, а не при
     * входе в Зал Славы. extraBufferCapacity — вручения редки, потерь быть
     * не должно даже если UI занят.
     */
    private val _newAwards = MutableSharedFlow<OrderEntity>(extraBufferCapacity = 8)
    val newAwards: SharedFlow<OrderEntity> = _newAwards.asSharedFlow()

    /**
     * Запустить авто-пересчёт: любое изменение valour_total → evaluate().
     * Вызывать один раз из Application.onCreate.
     */
    fun start(scope: CoroutineScope) {
        scope.launch(Dispatchers.Default) {
            valourRepository.observe()
                .distinctUntilChanged()
                .collect { evaluate() }
        }
    }

    /** Сериализация evaluate(): конкурентные события ждут, а не пересекаются. */
    private val evaluateMutex = kotlinx.coroutines.sync.Mutex()

    /**
     * Пересчитать прогресс, вручить новые тиры, повысить ранг.
     * Идемпотентно, безопасно для конкурентного вызова.
     */
    suspend fun evaluate() = evaluateMutex.withLock {
        doEvaluate()
    }

    private suspend fun doEvaluate() {
        val today = LocalDate.today()
        val valour = valourRepository.get()
        val settings = settingsRepository.get()

        val urgesWon = urgeRepository.countWon()
        val diaryCount = diaryRepository.totalCount()
        // Ограниченное окно сканирования: night-определение не нуждается
        // в истории глубже последних N срывов.
        val relapses = relapseRepository.loadRecent(NIGHT_SCAN_LIMIT)
        val streakDays = computeStreakDays(valour, settings.startDate, today)
        val daysSinceNightRelapse = daysSinceNightRelapse(relapses, settings.startDate, today)

        var awarded: Set<Pair<OrderType, OrderTier>> =
            orderRepository.loadCollection().map { it.type to it.tier }.toSet()

        val result = OrderType.entries.map { type ->
            val p = progressFor(type, urgesWon, diaryCount, valour, streakDays, daysSinceNightRelapse)
            // Вручаем всё, чего заслужен прогресс, но ещё нет в коллекции.
            awarded += awardEarnedTiers(type, p, awarded)
            OrderProgress(
                type = type,
                earned = awarded.filter { it.first == type }.map { it.second }.toSet(),
                progress = p,
                target = nextTarget(type, p),
            )
        }
        _progress.value = result

        // Ранг пересчитываем ПОСЛЕ вручений — по финальной Доблести.
        knightRankRepository.reevaluateAfterValourChange()
    }

    // --- Вручение --------------------------------------------------------------

    private suspend fun awardEarnedTiers(
        type: OrderType,
        progress: Int,
        already: Set<Pair<OrderType, OrderTier>>,
    ): Set<Pair<OrderType, OrderTier>> {
        val newly = linkedSetOf<Pair<OrderType, OrderTier>>()
        val thresholds = type.thresholds
        val tiers = listOf(
            OrderTier.BRONZE to thresholds.bronze,
            OrderTier.SILVER to thresholds.silver,
            OrderTier.GOLD to thresholds.gold,
            OrderTier.GRAND to thresholds.grand,
        )
        for ((tier, threshold) in tiers) {
            if (progress < threshold) break // тиры упорядочены по возрастанию
            val key = type to tier
            if (key in already) continue
            // target для записи — порог следующего тира (для отображения x/target).
            val target = tiers.firstOrNull { it.second > threshold }?.second ?: threshold
            // UNIQUE(type, tier) + IGNORE — вторая линия защиты от гонок.
            val inserted = orderRepository.award(type, tier, progress = progress, target = target)
            if (inserted) {
                newly.add(key)
                _newAwards.tryEmit(
                    com.noono.app.data.app.entity.OrderEntity(
                        type = type,
                        tier = tier,
                        awardedAt = System.currentTimeMillis(),
                        motto = type.motto,
                        progress = progress,
                        target = target,
                        retained = true,
                    )
                )
            }
        }
        return newly
    }

    // --- Чистая логика (юнит-тестируемая) --------------------------------------

    companion object {

        /** Сколько последних срывов сканируем на предмет «ночных». */
        const val NIGHT_SCAN_LIMIT = 1_000

        /** Ночь для Ночного Дозора: 23:00–05:59 локального времени. */
        fun isNightHour(hourOfDay: Int): Boolean = hourOfDay == 23 || hourOfDay in 0..5

        /** Все тиры, которые заслужены при данном прогрессе (без throws — в отличие от OrderTier.forProgress). */
        fun tiersEarnedByProgress(type: OrderType, progress: Int): List<OrderTier> {
            val t = type.thresholds
            return buildList {
                if (progress >= t.bronze) add(OrderTier.BRONZE)
                if (progress >= t.silver) add(OrderTier.SILVER)
                if (progress >= t.gold) add(OrderTier.GOLD)
                if (progress >= t.grand) add(OrderTier.GRAND)
            }
        }

        /** Порог следующего неполученного тира; null — все получены. */
        fun nextTarget(type: OrderType, progress: Int): Int? {
            val t = type.thresholds
            return when {
                progress < t.bronze -> t.bronze
                progress < t.silver -> t.silver
                progress < t.gold -> t.gold
                progress < t.grand -> t.grand
                else -> null
            }
        }

        /**
         * Прогресс ордена по его типу.
         *
         * @param daysSinceNightRelapse дней без ночного срыва (NIGHT_WATCH);
         *        вычисляется снаружи, здесь только маппинг.
         */
        fun progressFor(
            type: OrderType,
            urgesWon: Int,
            diaryCount: Int,
            valour: ValourTotalEntity,
            streakDays: Int,
            daysSinceNightRelapse: Int,
        ): Int = when (type) {
            OrderType.IRON_WILL -> urgesWon.coerceAtLeast(0)
            OrderType.NIGHT_WATCH -> daysSinceNightRelapse.coerceAtLeast(0)
            OrderType.CHRONICLER -> diaryCount.coerceAtLeast(0)
            OrderType.STEADFASTNESS -> streakDays.coerceAtLeast(0)
            // REVIVED: «вернулся после срыва» — число возвратов равно числу срывов.
            OrderType.REVIVED -> valour.totalRelapses.coerceAtLeast(0)
            OrderType.GRAND_MASTER -> valour.totalCleanDays.coerceAtLeast(0)
        }

        /** Дней без ночного срыва: от дня после последнего ночного до сегодня. */
        fun daysSinceNightRelapse(
            relapses: List<RelapseEntity>,
            startDate: String?,
            today: String,
        ): Int {
            val lastNight = relapses
                .asSequence()
                .map { it.datetime }
                .filter { isNightHour(LocalDate.hourOfDay(it)) }
                .maxOrNull()
            val anchorDate = when {
                lastNight != null -> LocalDate.fromEpoch(lastNight)
                startDate != null && LocalDate.isValid(startDate) -> startDate
                else -> today
            }
            if (anchorDate >= today) return 0
            return LocalDate.daysBetween(anchorDate, today) - 1
        }

        /** Текущий стрик в днях (та же логика, что на главном экране). */
        fun computeStreakDays(
            valour: ValourTotalEntity,
            startDate: String?,
            today: String,
        ): Int {
            val streakStart = valour.currentStreakStart
            val lastRelapse = valour.lastRelapseDate
            return when {
                streakStart != null && LocalDate.isValid(streakStart) ->
                    LocalDate.daysBetween(streakStart, today)
                lastRelapse != null && LocalDate.isValid(lastRelapse) ->
                    (LocalDate.daysBetween(lastRelapse, today) - 1).coerceAtLeast(0)
                startDate != null && LocalDate.isValid(startDate) ->
                    LocalDate.daysBetween(startDate, today)
                else -> 0
            }
        }
    }
}
