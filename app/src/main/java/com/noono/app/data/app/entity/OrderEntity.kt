package com.noono.app.data.app.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.noono.app.data.app.enums.OrderTier
import com.noono.app.data.app.enums.OrderType

/**
 * Награждённый орден.
 *
 * Анти-стыд: орден НИКОГДА не отбирается (retained = true по умолчанию).
 * Даже если пользователь сорвался и потерял стрик — ордена за прошлые
 * достижения остаются у него. Это сознательное решение, чтобы избежать
 * «наказания за срыв».
 *
 * Одна запись = один орден одного тира. Прогресс к следующему тиру
 * хранится в [progress] / [target]. При выдаче нового тира создаётся новая запись.
 *
 * Атрибуты:
 *  - [awardedAt]  — epoch millis.
 *  - [motto]      — девиз ордена (на момент выдачи).
 *  - [progress]   — текущее значение счётчика (отражённых тяг / дней стрика / etc).
 *  - [target]     — целевое значение для следующего тира.
 *  - [retained]   — true, если орден в коллекции (по умолчанию).
 */
@Entity(
    tableName = "orders",
    indices = [
        Index(value = ["type"]),
        Index(value = ["type", "tier"], unique = true),
        Index(value = ["awarded_at"]),
    ],
)
data class OrderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "type")
    val type: OrderType,

    @ColumnInfo(name = "tier")
    val tier: OrderTier,

    @ColumnInfo(name = "awarded_at")
    val awardedAt: Long,

    @ColumnInfo(name = "motto")
    val motto: String,

    @ColumnInfo(name = "progress")
    val progress: Int,

    @ColumnInfo(name = "target")
    val target: Int,

    @ColumnInfo(name = "retained")
    val retained: Boolean = true,
)
