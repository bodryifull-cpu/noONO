package com.noono.app.data.app.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Фиксация тяги (urge surfing / SOS-таймер).
 *
 * Используется для:
 *  - ежедневного подвига «Отражённый натиск» (+25 Доблести);
 *  - аналитики триггеров;
 *  - анти-стыд ленты «Ты попытался и удержался — +1 Орден Железной Воли».
 *
 * Поля:
 *  - [coped]            — справился (true) или сорвался (false).
 *  - [usedSos]          — использовал SOS-таймер (10–20 мин guided breathing).
 *  - [durationSeconds]  — длительность guided-таймера в секундах.
 *  - [triggerWord]      — что вызвало тягу (одно слово/фраза, для триггер-анализа).
 *
 * Связь с [DayEntity] через day_id.
 */
@Entity(
    tableName = "urges",
    indices = [
        Index(value = ["datetime"]),
        Index(value = ["day_id"]),
        Index(value = ["coped"]),
    ],
    foreignKeys = [
        ForeignKey(
            entity = DayEntity::class,
            parentColumns = ["date"],
            childColumns = ["day_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class UrgeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "datetime")
    val datetime: Long,

    @ColumnInfo(name = "day_id")
    val dayId: String,

    @ColumnInfo(name = "coped")
    val coped: Boolean,

    @ColumnInfo(name = "used_sos")
    val usedSos: Boolean = false,

    @ColumnInfo(name = "duration_seconds")
    val durationSeconds: Int? = null,

    @ColumnInfo(name = "trigger_word")
    val triggerWord: String? = null,
)
