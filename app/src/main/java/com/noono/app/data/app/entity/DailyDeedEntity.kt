package com.noono.app.data.app.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.noono.app.data.app.enums.DailyDeedType

/**
 * Ежедневный подвиг (Daily Deed).
 *
 * Каждый день для каждого типа — не более одной записи (UNIQUE по (date, type)).
 * При выполнении подвига обновляется [completed] = true и фиксируется [completedAt].
 *
 * Доблесть начисляется НЕ здесь, а в [com.noono.app.data.app.repository.ValourRepository]
 * через инкремент total_valour — иначе при изменении ставок (вдруг мы решим
 * повысить ценность подвига) задним числом пересчитать не получится.
 *
 * Связь с [DayEntity] через day_id.
 */
@Entity(
    tableName = "daily_deeds",
    indices = [
        Index(value = ["date"]),
        Index(value = ["type"]),
        // UNIQUE(date, type) — реализован через @Index(unique = true)
        Index(value = ["date", "type"], unique = true),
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
data class DailyDeedEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** «YYYY-MM-DD» — локальная дата, для удобной сортировки и аналитики. */
    @ColumnInfo(name = "date")
    val date: String,

    /** FK → DayEntity.date (день, к которому относится подвиг). */
    @ColumnInfo(name = "day_id")
    val dayId: String,

    @ColumnInfo(name = "type")
    val type: DailyDeedType,

    @ColumnInfo(name = "completed")
    val completed: Boolean = false,

    /** Epoch millis выполнения, nullable пока не выполнено. */
    @ColumnInfo(name = "completed_at")
    val completedAt: Long? = null,

    /**
     * Сколько Доблести начислили за этот подвиг (denormalized для истории).
     * Берётся из [DailyDeedType.valour] на момент выполнения.
     */
    @ColumnInfo(name = "valour_awarded")
    val valourAwarded: Int = 0,
)
