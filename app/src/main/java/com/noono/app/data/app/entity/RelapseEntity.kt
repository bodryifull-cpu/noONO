package com.noono.app.data.app.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Карточка срыва (КПТ ABC-дневник).
 *
 * Activator → Belief → Consequence в виде:
 *  - [tagsCsv]        — теги-триггеры (один или несколько, через запятую).
 *                       Например: «одиночество,скука,ночь».
 *  - [moodBefore]     — настроение ДО срыва (1..5).
 *  - [moodAfter]      — настроение ПОСЛЕ (1..5) — обычно падает, это данные,
 *                       а не повод для стыда.
 *  - [urgeIntensity]  — пиковая сила тяги (1..10).
 *  - [freeText]       — свободный текст «о чём думал» — для КПТ-анализа.
 *
 * Связи:
 *  - [dayId] → [DayEntity.date] (CASCADE при удалении дня удалит срыв — но это
 *             маловероятно: день со срывом не удаляется, а только редактируется).
 *  - [diaryEntryId] → [DiaryEntity.id] (SET NULL: если дневник удалён, ссылка обнуляется).
 *
 * Анти-стыд: тон при создании срыва в UI — «ранение в бою», см. README.
 *
 * Индексы:
 *  - по datetime — для сортировки ленты;
 *  - по day_id   — для запроса «все срывы этого дня».
 */
@Entity(
    tableName = "relapses",
    indices = [
        Index(value = ["datetime"]),
        Index(value = ["day_id"]),
        Index(value = ["day_id", "datetime"]),
    ],
    foreignKeys = [
        ForeignKey(
            entity = DayEntity::class,
            parentColumns = ["date"],
            childColumns = ["day_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = DiaryEntity::class,
            parentColumns = ["id"],
            childColumns = ["diary_entry_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
)
data class RelapseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** Epoch millis момента срыва. */
    @ColumnInfo(name = "datetime")
    val datetime: Long,

    /** FK → DayEntity.date. */
    @ColumnInfo(name = "day_id")
    val dayId: String,

    /** Теги-триггеры через запятую, в нижнем регистре. Например: «одиночество,скука». */
    @ColumnInfo(name = "tags_csv")
    val tagsCsv: String,

    /** Настроение до (1..5), nullable: не всегда заполняется. */
    @ColumnInfo(name = "mood_before")
    val moodBefore: Int? = null,

    /** Настроение после (1..5). */
    @ColumnInfo(name = "mood_after")
    val moodAfter: Int? = null,

    /** Сила тяги 1..10. */
    @ColumnInfo(name = "urge_intensity")
    val urgeIntensity: Int? = null,

    /** Свободный текст «о чём думал». */
    @ColumnInfo(name = "free_text")
    val freeText: String? = null,

    /** FK → DiaryEntity.id, nullable. */
    @ColumnInfo(name = "diary_entry_id")
    val diaryEntryId: Long? = null,
)
