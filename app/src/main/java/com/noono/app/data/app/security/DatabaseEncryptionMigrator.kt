package com.noono.app.data.app.security

import android.content.Context
import android.util.Log
import com.noono.app.data.app.AppDatabase
import net.sqlcipher.database.SQLiteDatabase
import java.io.File

/**
 * Одноразовая миграция существующей plaintext-БД → SQLCipher (ФАЗА 1.1).
 *
 * Проблема: установки, сделанные до включения шифрования (в т.ч. наш
 * эмулятор), держат noono.db как обычный SQLite. SQLCipher не откроет её
 * с ключом («file is not a database») — без миграции приложение падало бы
 * при первом обращении к БД.
 *
 * Алгоритм (стандартный рецепт Zetetic):
 *  1. Если файла БД нет — холодная установка, Room сам создаст
 *     зашифрованную БД (сидирование — в callback [com.noono.app.data.app.AppDatabase]).
 *  2. Plaintext распознаётся по заголовку: первые 16 байт plaintext-файла —
 *     ASCII "SQLite format 3\0"; у SQLCipher-файла там случайная соль.
 *  3. Plaintext открывается SQLCipher-клиентом с ПУСТЫМ ключом (нативный
 *     native_key при нулевой длине ключа не вызывает sqlite3_key — кодек
 *     отключён), рядом создаётся зашифрованная копия:
 *     `ATTACH DATABASE ? AS encrypted KEY ?` + `SELECT sqlcipher_export('encrypted')`.
 *  4. `user_version` sqlcipher_export НЕ переносит (официальный cipher_migrate
 *     восстанавливает его отдельно) — копируем вручную, иначе Room увидел бы
 *     version=0 и упал с "migration from 0 to 1 was required but not found".
 *  5. Контроль: новый файл обязан открываться теми же байтами passphrase,
 *     что позже подаст Room через SupportFactory.
 *  6. Подмена файлов: старый — в backup, зашифрованный — на место рабочего;
 *     WAL/SHM от plaintext-БД к новому файлу неприменимы — удаляются.
 *
 * Безопасность проб: открытие файла с неверным ключом НЕ удаляет файл
 * (SQLITE_NOTADB маппится в SQLiteException, а не SQLiteDatabaseCorruptException,
 * поэтому DefaultDatabaseErrorHandler не срабатывает — проверено по исходникам
 * sqlcipher-android) и не падает на самом open (чтение первой страницы —
 * только при первом запросе).
 *
 * Идемпотентность: метка `db_encrypted_v1` в SharedPreferences; повторный
 * запуск без метки безопасен (заголовочная проверка распознаёт уже
 * зашифрованный файл; прерванная подмена откатывается из backup).
 *
 * Fallback (pre-release, потеря dev-данных допустима): при неустранимой
 * ошибке экспорта файл БД удаляется — Room создаст чистую зашифрованную.
 * Но сначала всегда предпринимается попытка экспорта.
 */
object DatabaseEncryptionMigrator {

    private const val TAG = "DbEncryptionMigrator"
    private const val PREFS_NAME = "noono_db_encryption"
    private const val PREF_ENCRYPTED_V1 = "db_encrypted_v1"

    /**
     * Ключ метки миграции. Для основной БД — ровно «db_encrypted_v1» (так
     * зафиксировано в плане ФАЗЫ 1.1); для прочих имён (тестовые БД и т.п.)
     * метка суффиксируется именем — иначе миграция тестовой БД выставила бы
     * метку и отменила бы миграцию основной.
     */
    private fun markerKey(dbName: String): String =
        if (dbName == AppDatabase.DATABASE_NAME) PREF_ENCRYPTED_V1 else "$PREF_ENCRYPTED_V1:$dbName"

    /** Сигнатура plaintext SQLite-файла (первые 16 байт заголовка). */
    private val SQLITE_PLAINTEXT_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    /**
     * Гарантирует, что БД [dbName] зашифрована ключом [passphrase].
     * Вызывается из [com.noono.app.data.app.AppDatabase.build] ДО создания
     * Room-хелпера. Не бросает наружу: любая неустранимая ошибка → fallback
     * (пересоздание БД), см. документацию класса.
     */
    @Synchronized
    fun ensureEncrypted(context: Context, dbName: String, passphrase: ByteArray) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val marker = markerKey(dbName)
        if (prefs.getBoolean(marker, false)) return

        val dbFile = appContext.getDatabasePath(dbName)
        val backupFile = File(dbFile.parentFile, dbFile.name + ".pre-enc.bak")

        // Откат прерванной подмены: рабочий файл отсутствует, но остался backup.
        if (!dbFile.exists() && backupFile.exists()) {
            Log.w(TAG, "Найден backup прерванной миграции — восстанавливаем исходную БД")
            backupFile.renameTo(dbFile)
        }
        // Мусор от прошлой попытки (export до подмены).
        File(dbFile.absolutePath + ".enc.tmp").delete()

        if (!dbFile.exists() || dbFile.length() == 0L) {
            // Холодная установка: Room создаст зашифрованную БД сам.
            prefs.edit().putBoolean(marker, true).apply()
            return
        }

        SQLiteDatabase.loadLibs(appContext)

        try {
            when {
                isPlaintextSqlite(dbFile) -> {
                    Log.i(TAG, "Обнаружена plaintext-БД — экспортируем в SQLCipher")
                    exportPlaintextToEncrypted(dbFile, backupFile, passphrase)
                    Log.i(TAG, "Миграция БД в SQLCipher завершена успешно")
                }
                isOpenableWithKey(dbFile, passphrase) -> {
                    // Уже зашифрована нашим ключом (например, повторный запуск
                    // после падения до записи метки).
                    Log.i(TAG, "БД уже зашифрована — миграция не требуется")
                }
                else -> throw DatabaseMigrationException(
                    "Файл БД не plaintext и не открывается текущим ключом " +
                        "(битый файл или чужой ключ)"
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Миграция не удалась — пересоздаём БД (данные будут потеряны): ${e.message}", e)
            deleteDatabaseFiles(dbFile)
        }
        prefs.edit().putBoolean(marker, true).apply()
    }

    /** Plaintext SQLite начинается с ASCII "SQLite format 3\0"; у SQLCipher там соль. */
    private fun isPlaintextSqlite(dbFile: File): Boolean {
        val header = ByteArray(SQLITE_PLAINTEXT_HEADER.size)
        return try {
            dbFile.inputStream().use { stream ->
                val read = stream.read(header)
                read == header.size && header.contentEquals(SQLITE_PLAINTEXT_HEADER)
            }
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Пробное открытие ключом: читаем sqlite_master — без верного ключа
     * первая же страница не проходит HMAC/дешифровку и падает с NOTADB.
     * Файл при этом не модифицируется и не удаляется (см. документацию класса).
     */
    private fun isOpenableWithKey(dbFile: File, passphrase: ByteArray): Boolean {
        var db: SQLiteDatabase? = null
        return try {
            db = SQLiteDatabase.openDatabase(
                dbFile.absolutePath, passphrase, null,
                SQLiteDatabase.OPEN_READWRITE, null, null,
            )
            db.rawQuery("SELECT count(*) FROM sqlite_master", emptyArray<String>())
                .use { it.moveToFirst() }
            true
        } catch (e: Exception) {
            false
        } finally {
            db?.close()
        }
    }

    /**
     * Экспорт plaintext-файла [dbFile] в зашифрованную копию и подмена файла.
     * При любой ошибке исходный файл остаётся нетронутым (или откачен из backup).
     */
    private fun exportPlaintextToEncrypted(dbFile: File, backupFile: File, passphrase: ByteArray) {
        // passphrase — ASCII-hex (см. DatabaseKeyProvider): безопасен для SQL-литерала
        // и гарантированно трактуется SQLCipher как passphrase (PBKDF2), а не raw key
        // (raw-толкование только у blob-литерала x'<64 hex>').
        val hexKey = String(passphrase, Charsets.US_ASCII)
        val tmpFile = File(dbFile.parentFile, dbFile.name + ".enc.tmp")
        tmpFile.delete()
        backupFile.delete()
        // Канонический рецепт Zetetic: целевой файл создаётся ДО ATTACH —
        // ATTACH с KEY в SQLCipher не создаёт несуществующий файл
        // (без этого падает с SQLITE_CANTOPEN «unable to open database»).
        tmpFile.createNewFile()

        val source = SQLiteDatabase.openDatabase(
            dbFile.absolutePath, "", null, SQLiteDatabase.OPEN_READWRITE,
        )
        try {
            // Сбрасываем WAL в основной файл, иначе экспорт может не увидеть
            // закоммиченные, но не зачекпоинченные страницы.
            source.rawExecSQL("PRAGMA wal_checkpoint(TRUNCATE)")

            val userVersion = source.rawQuery("PRAGMA user_version", emptyArray<String>())
                .use { cursor ->
                    cursor.moveToFirst()
                    cursor.getInt(0)
                }

            // rawExecSQL (sqlite3_exec), а не execSQL: execSQL бросает на
            // row-returning выражениях (SELECT sqlcipher_export). Путь и hex-ключ
            // интерполированы — bind-параметры в ATTACH ... KEY не используем
            // (каноническая форма рецепта).
            source.rawExecSQL("ATTACH DATABASE '${tmpFile.absolutePath}' AS encrypted KEY '$hexKey'")
            try {
                source.rawExecSQL("SELECT sqlcipher_export('encrypted')")
                source.rawExecSQL("PRAGMA encrypted.user_version = $userVersion")
            } finally {
                source.rawExecSQL("DETACH DATABASE encrypted")
            }
        } finally {
            source.close()
        }

        // Контроль целостности: новый файл обязан открываться теми же байтами,
        // что позже подаст Room через SupportFactory.
        if (!isOpenableWithKey(tmpFile, passphrase)) {
            throw DatabaseMigrationException("Экспортированная БД не открывается нашим ключом")
        }

        // Подмена: старый файл — в backup, зашифрованный — на рабочее место.
        if (!dbFile.renameTo(backupFile)) {
            throw DatabaseMigrationException("Не удалось переименовать исходную БД в backup")
        }
        if (!tmpFile.renameTo(dbFile)) {
            backupFile.renameTo(dbFile) // откат исходника
            throw DatabaseMigrationException("Не удалось поставить зашифрованный файл на место БД")
        }
        // WAL/SHM plaintext-БД к зашифрованному файлу неприменимы.
        File(dbFile.absolutePath + "-wal").delete()
        File(dbFile.absolutePath + "-shm").delete()
        backupFile.delete()
    }

    /** Удаляет БД со всеми сопутствующими/временными файлами (fallback). */
    private fun deleteDatabaseFiles(dbFile: File) {
        dbFile.delete()
        File(dbFile.absolutePath + "-wal").delete()
        File(dbFile.absolutePath + "-shm").delete()
        File(dbFile.absolutePath + "-journal").delete()
        File(dbFile.absolutePath + ".enc.tmp").delete()
        File(dbFile.absolutePath + ".pre-enc.bak").delete()
    }
}

/** Ошибка миграции БД в зашифрованный формат. */
class DatabaseMigrationException(message: String, cause: Throwable? = null) : Exception(message, cause)
