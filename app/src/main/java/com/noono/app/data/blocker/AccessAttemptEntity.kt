package com.noono.app.data.blocker

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Запись о попытке доступа к домену.
 *
 * Зачем:
 *  1. UX: пользователь видит «пытался открыть pornhub.com в 23:14 — заблокировано».
 *  2. Аналитика триггеров: попытка обхода = сигнал «опасное время/место».
 *  3. Анти-стыд лента: «Ты попытался и удержался — +1 Орден Железной Воли».
 *
 * blocked:
 *  - true  — домен был в блэклисте, отдали NXDOMAIN
 *  - false — пропустили, но зафиксировали (для будущей аналитики «какие домены
 *    ищутся из приложений» — без отправки наружу)
 *
 * INDEX по (timestamp, blocked) ускоряет запрос «покажи попытки за сегодня».
 */
@Entity(
    tableName = "access_attempts",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["blocked"]),
        Index(value = ["timestamp", "blocked"]),
    ],
)
data class AccessAttemptEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** Домен, на который пытались зайти. */
    @ColumnInfo(name = "domain")
    val domain: String,

    /** Epoch millis. */
    @ColumnInfo(name = "timestamp")
    val timestamp: Long,

    /** Заблокировано или пропущено. */
    @ColumnInfo(name = "blocked")
    val blocked: Boolean,

    /** Тип DNS-запроса (A=1, AAAA=28). Сохраняем, чтобы понимать поведение. */
    @ColumnInfo(name = "query_type")
    val queryType: Int,
)
