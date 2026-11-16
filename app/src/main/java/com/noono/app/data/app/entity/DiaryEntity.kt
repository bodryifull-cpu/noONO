package com.noono.app.data.app.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Запись в дневнике.
 *
 * Может быть:
 *  - самостоятельной (просто запись мыслей);
 *  - привязанной к срыву (relatedRelapseId);
 *  - привязанной к тяге (relatedUrgeId).
 *
 * Rule-based движок (см. README v1.0) заполняет:
 *  - [autoTagsCsv] — предположения движка, какие теги подходят.
 *  - [userTagsCsv] — подтверждённые пользователем теги (он мог отредактировать).
 *
 * Научная основа: дневник + автотеги = реализация Urge Surfing + Relapse
 * Prevention (Marlatt): фиксация паттернов «когда, где, что чувствовал».
 *
 * Индекс по (datetime DESC) для ленты; по day_id для группировки.
 */
@Entity(
    tableName = "diary_entries",
    indices = [
        Index(value = ["datetime"]),
        Index(value = ["day_id"]),
    ],
    foreignKeys = [
        ForeignKey(
            entity = DayEntity::class,
            parentColumns = ["date"],
            childColumns = ["day_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = RelapseEntity::class,
            parentColumns = ["id"],
            childColumns = ["related_relapse_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = UrgeEntity::class,
            parentColumns = ["id"],
            childColumns = ["related_urge_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
)
data class DiaryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "datetime")
    val datetime: Long,

    @ColumnInfo(name = "day_id")
    val dayId: String,

    @ColumnInfo(name = "text")
    val text: String,

    /** Настроение 1..5. */
    @ColumnInfo(name = "mood")
    val mood: Int? = null,

    /** Авто-теги от rule-based движка (CSV). */
    @ColumnInfo(name = "auto_tags_csv")
    val autoTagsCsv: String? = null,

    /** Подтверждённые пользователем теги (CSV). */
    @ColumnInfo(name = "user_tags_csv")
    val userTagsCsv: String? = null,

    @ColumnInfo(name = "related_relapse_id")
    val relatedRelapseId: Long? = null,

    @ColumnInfo(name = "related_urge_id")
    val relatedUrgeId: Long? = null,
)
