package com.noono.app.data.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.noono.app.data.app.entity.RelapseEntity
import com.noono.app.data.app.enums.DailyDeedType
import com.noono.app.data.app.enums.DayStatus
import com.noono.app.data.app.enums.OrderTier
import com.noono.app.data.app.enums.OrderType
import com.noono.app.data.app.repository.DailyDeedRepository
import com.noono.app.data.app.repository.DayRepository
import com.noono.app.data.app.repository.DiaryRepository
import com.noono.app.data.app.repository.KnightRankRepository
import com.noono.app.data.app.repository.OrderRepository
import com.noono.app.data.app.repository.RelapseRepository
import com.noono.app.data.app.repository.SettingsRepository
import com.noono.app.data.app.repository.UrgeRepository
import com.noono.app.data.app.repository.ValourRepository
import com.noono.app.data.app.repository.util.LocalDate
import com.noono.app.data.app.rules.OrderRuleEngine
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Инструментальные тесты БЕЗОПАСНОСТИ репозиториев (in-memory Room, без Hilt).
 *
 * Покрывают регрессионные инварианты срезов 2.2–2.8:
 *  - запись дневника начисляет «Исповедь пером» РОВНО ОДИН раз за день;
 *  - дозаполнение ПРОШЛОГО ранения НЕ обнуляет действующий стрик
 *    и НЕ двигает last_relapse_date назад;
 *  - срыв «в будущее» отклоняется (insert → -1, день не создаётся);
 *  - дозаполнение прошлого чистого дня НЕ запускает стрик задним числом;
 *  - OrderRuleEngine вручает Железную Волю (бронза) после 3 отражённых тяг.
 */
@RunWith(AndroidJUnit4::class)
class RepositorySafetyTest {

    private lateinit var db: AppDatabase

    private lateinit var valourRepository: ValourRepository
    private lateinit var dayRepository: DayRepository
    private lateinit var relapseRepository: RelapseRepository
    private lateinit var dailyDeedRepository: DailyDeedRepository
    private lateinit var diaryRepository: DiaryRepository
    private lateinit var urgeRepository: UrgeRepository
    private lateinit var orderRepository: OrderRepository
    private lateinit var knightRankRepository: KnightRankRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var orderRuleEngine: OrderRuleEngine

    @Before
    fun setUp() {
        runBlocking {
            val context: Context = ApplicationProvider.getApplicationContext()
            db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()

            valourRepository = ValourRepository(db.valourDao())
            dayRepository = DayRepository(db.dayDao(), valourRepository)
            relapseRepository = RelapseRepository(db.relapseDao(), dayRepository)
            dailyDeedRepository = DailyDeedRepository(db.dailyDeedDao(), valourRepository, dayRepository)
            diaryRepository = DiaryRepository(db.diaryDao(), valourRepository, dayRepository, dailyDeedRepository)
            urgeRepository = UrgeRepository(db.urgeDao(), dayRepository, valourRepository, relapseRepository)
            orderRepository = OrderRepository(db.orderDao())
            knightRankRepository = KnightRankRepository(db.knightRankDao(), valourRepository)
            settingsRepository = SettingsRepository(db.settingsDao())
            orderRuleEngine = OrderRuleEngine(
                valourRepository = valourRepository,
                urgeRepository = urgeRepository,
                diaryRepository = diaryRepository,
                relapseRepository = relapseRepository,
                orderRepository = orderRepository,
                knightRankRepository = knightRankRepository,
                settingsRepository = settingsRepository,
            )

            // get-or-create single-row таблиц (callback из AppDatabase.build()
            // к in-memory builder'у не подключён).
            valourRepository.get()
            knightRankRepository.get()
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun noon(date: String): Long = LocalDate.toEpochStartOfDay(date) + 12 * 3_600_000L

    // --- 2.4: Исповедь пером ----------------------------------------------------

    @Test
    fun diaryEntryAwardsConfessionExactlyOnce(): Unit = runBlocking {
        val today = LocalDate.today()

        diaryRepository.newEntry("первая запись")
        val afterFirst = dailyDeedRepository.loadForDate(today)
        val confession = afterFirst.firstOrNull { it.type == DailyDeedType.PEN_CONFESSION }
        assertTrue("подвиг должен быть выполнен", confession?.completed == true)
        assertEquals(DailyDeedType.PEN_CONFESSION.valour, confession?.valourAwarded)
        val valourAfterFirst = valourRepository.get().totalValour

        // Вторая запись в тот же день — Доблесть за подвиг НЕ задваивается.
        diaryRepository.newEntry("вторая запись")
        assertEquals(valourAfterFirst, valourRepository.get().totalValour)
        assertEquals(2, diaryRepository.totalCount())
    }

    // --- 2.2: дозаполнение прошлого не роняет стрик ------------------------------

    @Test
    fun pastRelapseDoesNotResetCurrentStreak(): Unit = runBlocking {
        val today = LocalDate.today()
        val past = LocalDate.shift(today, -5)

        dayRepository.markClean(today) // стрик идёт: start = today
        relapseRepository.insert(
            RelapseEntity(datetime = noon(past), dayId = past, tagsCsv = "скука"),
        )

        val valour = valourRepository.get()
        assertEquals("прошлый срыв не обнуляет текущий стрик", today, valour.currentStreakStart)
        assertEquals(1, valour.totalRelapses)
        assertEquals("last_relapse_date не уезжает в прошлое", past, valour.lastRelapseDate)
        assertEquals(DayStatus.RELAPSE, dayRepository.getByDate(past)?.status)
        assertEquals(DayStatus.CLEAN, dayRepository.getByDate(today)?.status)
    }

    @Test
    fun futureRelapseIsRejected(): Unit = runBlocking {
        val future = LocalDate.shift(LocalDate.today(), 1)

        val id = relapseRepository.insert(
            RelapseEntity(datetime = noon(future), dayId = future, tagsCsv = "x"),
        )
        assertEquals(-1L, id)
        assertNull("день из будущего не создаётся", dayRepository.getByDate(future))
    }

    @Test
    fun pastCleanDayDoesNotStartStreakBackdated(): Unit = runBlocking {
        val past = LocalDate.shift(LocalDate.today(), -3)

        dayRepository.markClean(past)
        assertNull(
            "дозаполнение прошлого не запускает стрик задним числом",
            valourRepository.get().currentStreakStart,
        )
    }

    // --- 2.6: движок вручает ордена ----------------------------------------------

    @Test
    fun engineAwardsIronWillBronzeAfterThreeUrges(): Unit = runBlocking {
        repeat(3) {
            urgeRepository.record(datetime = System.currentTimeMillis(), coped = true)
        }
        orderRuleEngine.evaluate()

        assertEquals(
            OrderTier.BRONZE,
            orderRepository.highestTierForType(OrderType.IRON_WILL),
        )
        // Повторный evaluate идемпотентен — без дублей.
        orderRuleEngine.evaluate()
        assertEquals(1, orderRepository.countByType(OrderType.IRON_WILL))
    }
}
