package com.noono.app.data.app.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.noono.app.data.app.enums.DayStatus

/**
 * Запись на один календарный день.
 *
 * Ключ — строковая дата «YYYY-MM-DD» (в часовом поясе устройства).
 * Это даёт:
 *  - естественную сортировку (ISO 8601);
 *  - быстрый lookup по дате;
 *  - отсутствие сюрпризов с таймзонами (мы всегда работаем с локальной датой).
 *
 * Поля:
 *  - [status]      — итоговое состояние дня (см. [DayStatus]).
 *  - [checkinMood] — утреннее настроение 1..5 (nullable: не каждое утро отмечается).
 *  - [note]        — короткая заметка (например, «был трудный день на работе»).
 *  - [isFrozen]    — «заморожен» ли день (hard mode / поездка — не учитывается
 *                    в стрике, но и не считается срывом).
 *
 * Индексы:
 *  - по status — для группировки в аналитике «количество срывов за период».
 */
@Entity(
    tableName = "days",
    indices = [Index(value = ["status"])],
)
data class DayEntity(
    @PrimaryKey
    @ColumnInfo(name = "date")
    val date: String, // «YYYY-MM-DD»

    @ColumnInfo(name = "status")
    val status: DayStatus = DayStatus.EMPTY,

    @ColumnInfo(name = "checkin_mood")
    val checkinMood: Int? = null,

    @ColumnInfo(name = "note")
    val note: String? = null,

    @ColumnInfo(name = "is_frozen")
    val isFrozen: Boolean = false,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
)
