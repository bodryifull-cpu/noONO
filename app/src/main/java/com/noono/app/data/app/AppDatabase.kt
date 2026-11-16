package com.noono.app.data.app

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.noono.app.data.app.security.DatabaseEncryptionMigrator
import com.noono.app.data.app.security.DatabaseKeyException
import com.noono.app.data.app.security.DatabaseKeyProvider
import net.sqlcipher.database.SupportFactory
import com.noono.app.data.app.dao.DailyDeedDao
import com.noono.app.data.app.dao.DayDao
import com.noono.app.data.app.dao.DiaryDao
import com.noono.app.data.app.dao.KnightRankDao
import com.noono.app.data.app.dao.OrderDao
import com.noono.app.data.app.dao.RelapseDao
import com.noono.app.data.app.dao.SettingsDao
import com.noono.app.data.app.dao.UrgeDao
import com.noono.app.data.app.dao.ValourDao
import com.noono.app.data.app.entity.DailyDeedEntity
import com.noono.app.data.app.entity.DayEntity
import com.noono.app.data.app.entity.DiaryEntity
import com.noono.app.data.app.entity.KnightRankEntity
import com.noono.app.data.app.entity.OrderEntity
import com.noono.app.data.app.entity.RelapseEntity
import com.noono.app.data.app.entity.SettingsEntity
import com.noono.app.data.app.entity.UrgeEntity
import com.noono.app.data.app.entity.ValourTotalEntity
import com.noono.app.data.blocker.AccessAttemptEntity
import com.noono.app.data.blocker.BlockRuleEntity
import com.noono.app.data.blocker.BlockerDao

/**
 * Единая Room-база приложения noONO.
 *
 * Содержит 11 таблиц (10 из брифа MVP-1 + блэклист/AccessAttempt из VPN-модуля):
 *
 *  Трекер и дневник:
 *    - days            — календарный день (статус, настроение, note)
 *    - relapses        — карточки срыва (ABC-дневник)
 *    - urges           — фиксации тяги (SOS)
 *    - diary_entries   — записи дневника
 *
 *  Геймификация:
 *    - daily_deeds     — ежедневные подвиги
 *    - valour_total    — накопители (single-row)
 *    - orders          — рыцарские ордена
 *    - knight_rank     — текущий ранг (single-row)
 *
 *  Системные:
 *    - settings        — настройки (single-row)
 *
 *  VPN-блокировщик:
 *    - block_rules     — правила блокировки доменов
 *    - access_attempts — лог попыток доступа
 *
 * Шифрование (ФАЗА 1.1): БД открывается через SQLCipher
 * ([net.sqlcipher.database.SupportFactory]). Passphrase — 32 случайных байта
 * (в форме 64-символьного hex), обёрнутые ключом AES/GCM из Android Keystore,
 * см. [DatabaseKeyProvider]. PIN-derive rekey — отдельная фича v0.3.
 */
@Database(
    entities = [
        // Трекер
        DayEntity::class,
        RelapseEntity::class,
        UrgeEntity::class,
        DiaryEntity::class,
        // Геймификация
        DailyDeedEntity::class,
        ValourTotalEntity::class,
        OrderEntity::class,
        KnightRankEntity::class,
        // Системные
        SettingsEntity::class,
        // VPN-блокировщик
        BlockRuleEntity::class,
        AccessAttemptEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun dayDao(): DayDao
    abstract fun relapseDao(): RelapseDao
    abstract fun urgeDao(): UrgeDao
    abstract fun diaryDao(): DiaryDao
    abstract fun dailyDeedDao(): DailyDeedDao
    abstract fun valourDao(): ValourDao
    abstract fun orderDao(): OrderDao
    abstract fun knightRankDao(): KnightRankDao
    abstract fun settingsDao(): SettingsDao
    abstract fun blockerDao(): BlockerDao

    companion object {
        private const val TAG = "AppDatabase"
        const val DATABASE_NAME = "noono.db"

        /**
         * Открывает зашифрованную (SQLCipher) БД приложения.
         *
         * Passphrase берётся из [DatabaseKeyProvider] (Keystore-обёрнутый,
         * НЕ из PIN — PIN проверяется через БД, курица-и-яйцо).
         *
         * SupportFactory по умолчанию (clearPassphrase=true) обнуляет массив
         * passphrase после первого успешного открытия БД — поэтому нашу копию
         * здесь НЕ обнуляем вручную: Room открывает файл лениво, при первом
         * реальном обращении. После открытия ключ в JVM-памяти не задерживается.
         *
         * @param dbName имя файла БД; по умолчанию [DATABASE_NAME]. Отдельное
         *        имя используется instrumented-тестами (изоляция от рабочей БД).
         */
        fun build(context: Context, dbName: String = DATABASE_NAME): AppDatabase {
            val appContext = context.applicationContext
            val passphrase = try {
                DatabaseKeyProvider.getOrCreatePassphrase(appContext)
            } catch (e: DatabaseKeyException) {
                // Обёртка испорчена / Keystore-ключ утрачен: существующая
                // зашифрованная БД безвозвратно нечитаема. Fallback (pre-release):
                // генерируем новый ключ — мигратор ниже удалит нечитаемый файл,
                // и Room создаст чистую зашифрованную БД.
                Log.w(TAG, "Ключ БД не разворачивается — пересоздаём", e)
                DatabaseKeyProvider.deleteWrappedPassphrase(appContext)
                DatabaseKeyProvider.getOrCreatePassphrase(appContext)
            }
            // Одноразовая миграция plaintext → SQLCipher для установок,
            // сделанных до включения шифрования (ФАЗА 1.1). Идемпотентна.
            DatabaseEncryptionMigrator.ensureEncrypted(appContext, dbName, passphrase)
            return Room.databaseBuilder(
                appContext,
                AppDatabase::class.java,
                dbName,
            )
                .openHelperFactory(SupportFactory(passphrase))
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        // На холодную установку — сидируем single-row таблицы.
                        // ВАЖНО: в DDL у NOT NULL колонок НЕТ DEFAULT (Room не
                        // читает Kotlin-дефолты конструктора), поэтому INSERT
                        // только с id МОЛЧА проваливается (OR IGNORE глотает
                        // NOT NULL violation). Указываем все NOT NULL колонки явно.
                        db.execSQL(
                            "INSERT OR IGNORE INTO valour_total " +
                                "(id, total_valour, total_clean_days, total_relapses, " +
                                "total_urges_won, total_diary_entries, best_streak_days) " +
                                "VALUES (1, 0, 0, 0, 0, 0, 0)"
                        )
                        db.execSQL(
                            "INSERT OR IGNORE INTO knight_rank " +
                                "(id, current_rank, achieved_at, valour_at_achievement) " +
                                "VALUES (1, 'NEWCOMER', 0, 0)"
                        )
                        db.execSQL(
                            "INSERT OR IGNORE INTO settings " +
                                "(id, pin_iterations, biometrics_enabled, disguise_on, " +
                                "risk_window_enabled, ai_insights_enabled) " +
                                "VALUES (1, 100000, 0, 0, 0, 0)"
                        )
                    }
                })
                .addMigrations(MIGRATION_1_2) // заглушка
                .build()
        }

        /**
         * Заглушка миграции 1→2 для примера паттерна. Когда дойдёт до v2,
         * реальная миграция пишется здесь. Сейчас — пустая.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // TODO когда дойдёт до v2
            }
        }
    }
}
