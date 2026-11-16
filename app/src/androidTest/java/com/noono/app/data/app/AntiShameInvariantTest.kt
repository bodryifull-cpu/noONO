package com.noono.app.data.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.noono.app.data.app.entity.RelapseEntity
import com.noono.app.data.app.enums.DailyDeedType
import com.noono.app.data.app.enums.DayStatus
import com.noono.app.data.app.enums.KnightRank
import com.noono.app.data.app.enums.OrderTier
import com.noono.app.data.app.enums.OrderType
import com.noono.app.data.app.repository.DailyDeedRepository
import com.noono.app.data.app.repository.DayRepository
import com.noono.app.data.app.repository.KnightRankRepository
import com.noono.app.data.app.repository.OrderRepository
import com.noono.app.data.app.repository.RelapseRepository
import com.noono.app.data.app.repository.ValourRepository
import com.noono.app.data.app.repository.util.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Сквозной тест инварианта ФАЗЫ 1.2 (анти-стыд):
 * «срыв НЕ обнуляет Доблесть / ордена / ранг».
 *
 * Прогоняется на репозиториях поверх in-memory Room-базы:
 *  - in-memory БД не требует SQLCipher и не зависит от задачи шифрования;
 *  - репозитории конструируются вручную, без Hilt (@Inject constructor'ы);
 *  - kotlinx-coroutines уже доступен в androidTest classpath через main-зависимости.
 *
 * Проверяемые правила:
 *  - [ValourTotalEntity.totalValour] / [ValourTotalEntity.totalCleanDays] /
 *    [ValourTotalEntity.bestStreakDays] монотонны и не уменьшаются при срыве;
 *  - сбрасывается ТОЛЬКО [ValourTotalEntity.currentStreakStart] (метрика, не достижение);
 *  - [ValourTotalEntity.totalRelapses] честно увеличивается (аналитика, не стигма);
 *  - ордена не отзываются, ранг не понижается;
 *  - день получает статус [DayStatus.RELAPSE].
 */
@RunWith(AndroidJUnit4::class)
class AntiShameInvariantTest {

    private lateinit var db: AppDatabase

    private lateinit var valourRepository: ValourRepository
    private lateinit var dayRepository: DayRepository
    private lateinit var relapseRepository: RelapseRepository
    private lateinit var dailyDeedRepository: DailyDeedRepository
    private lateinit var orderRepository: OrderRepository
    private lateinit var knightRankRepository: KnightRankRepository

    @Before
    fun setUp() {
        runBlocking {
            val context: Context = ApplicationProvider.getApplicationContext()
            db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()

            // Конструкторы сверены с main-кодом (без Hilt):
            valourRepository = ValourRepository(db.valourDao())
            dayRepository = DayRepository(db.dayDao(), valourRepository)
            relapseRepository = RelapseRepository(db.relapseDao(), dayRepository)
            dailyDeedRepository = DailyDeedRepository(db.dailyDeedDao(), valourRepository, dayRepository)
            orderRepository = OrderRepository(db.orderDao())
            knightRankRepository = KnightRankRepository(db.knightRankDao(), valourRepository)

            // Сидирование single-row таблиц. Callback из AppDatabase.build() к
            // in-memory builder'у не подключён, поэтому используем get-or-create
            // репозиториев — иначе атомарные UPDATE DAO молча no-op на пустых таблицах.
            valourRepository.get()
            knightRankRepository.get()
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun relapse_doesNotReset_valour_orders_rank() = runBlocking {
        val today = LocalDate.today()

        // a. Два подвига: Утренняя клятва (+10) и Исповедь пера (+15) → всего +25 Доблести.
        assertTrue(dailyDeedRepository.complete(today, DailyDeedType.MORNING_OATH))
        assertTrue(dailyDeedRepository.complete(today, DailyDeedType.PEN_CONFESSION))

        // b. День помечен чистым → чистые дни и стрик.
        dayRepository.markClean(today)

        // c. Вручаем Орден Железной Воли (бронза).
        assertTrue(orderRepository.award(OrderType.IRON_WILL, OrderTier.BRONZE, progress = 3, target = 10))

        // d. Ранг Оруженосец (ручное повышение для сценария; порог — 500 Доблести).
        knightRankRepository.setRank(KnightRank.SQUIRE, 500)

        // Контрольная точка ДО срыва: сценарий накопил достижения корректно.
        val before = valourRepository.get()
        assertEquals("До срыва Доблесть должна быть 25", 25, before.totalValour)
        assertEquals("До срыва должен быть 1 чистый день", 1, before.totalCleanDays)
        assertEquals("До срыва лучший стрик должен быть 1", 1, before.bestStreakDays)
        assertEquals("До срыва стрик должен начинаться сегодня", today, before.currentStreakStart)

        // e. СРЫВ — фиксируем карточку срыва за сегодня.
        relapseRepository.insert(
            RelapseEntity(
                datetime = System.currentTimeMillis(),
                dayId = today,
                tagsCsv = "тест",
                moodBefore = 3,
                moodAfter = 1,
                urgeIntensity = 8,
            )
        )

        // f. Проверки инварианта ПОСЛЕ срыва.
        val after = valourRepository.get()

        // 1. Доблесть НЕ обнулилась.
        assertEquals("Доблесть не должна обнуляться при срыве", 25, after.totalValour)
        // 2. Чистые дни НЕ обнулились.
        assertEquals("Чистые дни не должны обнуляться при срыве", 1, after.totalCleanDays)
        // 3. Лучший стрик НЕ уменьшился.
        assertTrue("Лучший стрик не должен уменьшаться при срыве", after.bestStreakDays >= 1)
        // 4. Текущий стрик сброшен (это метрика, не достижение).
        assertNull("Текущий стрик должен сбрасываться при срыве", after.currentStreakStart)
        // 5. Счётчик срывов ведётся (для аналитики, без стигмы).
        assertEquals("Счётчик срывов должен увеличиться до 1", 1, after.totalRelapses)
        // 6. Орден НЕ отозван.
        val orders = orderRepository.loadCollection()
        assertTrue(
            "Орден IRON_WILL/BRONZE не должен быть отозван после срыва",
            orders.any { it.type == OrderType.IRON_WILL && it.tier == OrderTier.BRONZE },
        )
        // 7. Ранг НЕ понижен.
        assertEquals(
            "Ранг не должен понижаться при срыве",
            KnightRank.SQUIRE,
            knightRankRepository.get().currentRank,
        )
        // 8. День помечен как RELAPSE.
        assertEquals(
            "День срыва должен иметь статус RELAPSE",
            DayStatus.RELAPSE,
            dayRepository.getByDate(today)?.status,
        )
    }
}
