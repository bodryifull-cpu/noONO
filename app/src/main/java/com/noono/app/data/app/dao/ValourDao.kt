package com.noono.app.data.app.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.noono.app.data.app.entity.ValourTotalEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO для накопителей (single-row таблица, id всегда = 1).
 *
 * Все мутации — атомарные SQL-инкременты через UPDATE, чтобы не было
 * race condition между корутинами (важно при параллельных операциях
 * «отразил тягу» + «выполнил подвиг» + «получил орден»).
 */
@Dao
interface ValourDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ValourTotalEntity)

    @Query("SELECT * FROM valour_total WHERE id = 1 LIMIT 1")
    suspend fun get(): ValourTotalEntity?

    @Query("SELECT * FROM valour_total WHERE id = 1 LIMIT 1")
    fun observe(): Flow<ValourTotalEntity?>

    // --- Атомарные инкременты -------------------------------------------------

    @Query("UPDATE valour_total SET total_valour = total_valour + :delta WHERE id = 1")
    suspend fun addValour(delta: Int): Int

    @Query("UPDATE valour_total SET total_clean_days = total_clean_days + 1 WHERE id = 1")
    suspend fun incrementCleanDays(): Int

    // last_relapse_date монотонен: MAX защищает от дозаполнения прошлого —
    // иначе старая дата срыва перезаписала бы более свежую и сломала
    // подсчёт чистых дней на главном экране.
    @Query(
        """
        UPDATE valour_total
        SET total_relapses = total_relapses + 1,
            last_relapse_date = MAX(COALESCE(last_relapse_date, ''), :date)
        WHERE id = 1
        """
    )
    suspend fun incrementRelapses(date: String): Int

    @Query("UPDATE valour_total SET total_urges_won = total_urges_won + 1 WHERE id = 1")
    suspend fun incrementUrgesWon(): Int

    @Query("UPDATE valour_total SET total_diary_entries = total_diary_entries + 1 WHERE id = 1")
    suspend fun incrementDiaryEntries(): Int

    @Query(
        """
        UPDATE valour_total
        SET best_streak_days = MAX(best_streak_days, :streak)
        WHERE id = 1
        """
    )
    suspend fun updateBestStreakIfHigher(streak: Int): Int

    @Query("UPDATE valour_total SET current_streak_start = :date WHERE id = 1")
    suspend fun setCurrentStreakStart(date: String): Int

    @Query("UPDATE valour_total SET current_streak_start = NULL WHERE id = 1")
    suspend fun resetCurrentStreak(): Int

    /** Полный сброс (для функции «полное удаление прогресса» в настройках). */
    @Query("DELETE FROM valour_total WHERE id = 1")
    suspend fun reset()
}
