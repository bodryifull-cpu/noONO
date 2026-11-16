package com.noono.app.data.app.repository

import com.noono.app.data.app.dao.OrderDao
import com.noono.app.data.app.entity.OrderEntity
import com.noono.app.data.app.enums.OrderTier
import com.noono.app.data.app.enums.OrderType
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Репозиторий для орденов.
 *
 * Анти-стыд: ордена НЕ отзываются. Метод [award] идемпотентен — если орден
 * этого типа и тира уже есть, ничего не происходит (UNIQUE(type, tier)).
 *
 * Проверка условий выдачи (например, «7 дней без ночного срыва» для NIGHT_WATCH)
 * выполняется в OrderRuleEngine (см. README v1.0). Здесь — только CRUD.
 */
@Singleton
class OrderRepository @Inject constructor(
    private val orderDao: OrderDao,
) {

    /**
     * Вручить орден. Если такой (type, tier) уже есть — no-op (вернёт false).
     *
     * @return true, если орден был добавлен в коллекцию.
     */
    suspend fun award(type: OrderType, tier: OrderTier, progress: Int, target: Int): Boolean {
        val order = OrderEntity(
            type = type,
            tier = tier,
            awardedAt = System.currentTimeMillis(),
            motto = type.motto,
            progress = progress,
            target = target,
            retained = true,
        )
        val id = orderDao.insert(order)
        return id != -1L
    }

    /** Коллекция орденов (отсортирована по свежести). */
    fun observeCollection(): Flow<List<OrderEntity>> = orderDao.observeCollection()

    suspend fun loadCollection(): List<OrderEntity> = orderDao.loadCollection()

    /** Лента вручений за период. */
    suspend fun loadRecentAwards(beforeEpoch: Long, limit: Int): List<OrderEntity> =
        orderDao.loadRecentAwards(beforeEpoch, limit)

    suspend fun highestTierForType(type: OrderType): OrderTier? =
        orderDao.highestTierForType(type)

    suspend fun countByType(type: OrderType): Int = orderDao.countByType(type)

    suspend fun loadAll(): List<OrderEntity> = orderDao.loadAll()

    suspend fun deleteAll() {
        orderDao.deleteAll()
    }
}
