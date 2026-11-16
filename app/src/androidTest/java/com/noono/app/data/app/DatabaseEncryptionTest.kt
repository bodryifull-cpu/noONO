package com.noono.app.data.app

import android.content.Context
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.noono.app.data.app.entity.DayEntity
import com.noono.app.data.app.enums.DayStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * androidTest шифрования БД (ФАЗА 1.1, критерий «тест: запись/чтение,
 * шифрование»). Без Hilt: БД создаётся напрямую через production-путь
 * [AppDatabase.build] (DatabaseKeyProvider → SupportFactory → SQLCipher).
 *
 * Изоляция: работа идёт с ОТДЕЛЬНЫМ файлом [TEST_DB_NAME] — основная БД
 * приложения (noono.db) не затрагивается. Маркер миграции в
 * [com.noono.app.data.app.security.DatabaseEncryptionMigrator] скоплен по
 * имени БД, поэтому тестовая БД не влияет на миграцию основной.
 *
 * Проверки:
 *  1. write/read: запись [DayEntity] через dayDao и чтение обратно (assertEquals).
 *  2. Файл зашифрован: первые 16 байт ≠ ASCII "SQLite format 3 " (у
 *     SQLCipher-файла там случайная соль).
 *  3. Негативный контроль: открытие файла обычным
 *     [android.database.sqlite.SQLiteDatabase] без ключа падает с
 *     [SQLiteException].
 */
@RunWith(AndroidJUnit4::class)
class DatabaseEncryptionTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        // Детерминированность повторных прогонов: сносим остатки прошлых
        // запусков. Маркер миграции для тестовой БД при этом может уже стоять —
        // это консистентно: Room создаст файл зашифрованным с нуля.
        deleteTestDbFiles()
        db = AppDatabase.build(context, TEST_DB_NAME)
        // Room открывает файл лениво — форсируем реальное открытие, чтобы
        // файл гарантированно существовал и был создан зашифрованным.
        db.openHelper.writableDatabase
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun writeRead_roundTrip_worksOnEncryptedDb() = runBlocking {
        val day = DayEntity(
            date = TEST_DATE,
            status = DayStatus.CLEAN,
            checkinMood = 5,
            note = "encryption-test",
            // фиксированное значение для детерминированного сравнения
            updatedAt = 1_762_700_000_000L,
        )
        db.dayDao().insertIgnore(day)

        val readBack = db.dayDao().getByDate(TEST_DATE)

        assertNotNull("Записанный день не прочитался", readBack)
        assertEquals(day, readBack)
    }

    @Test
    fun databaseFile_isEncrypted_notPlaintextHeader() {
        val dbFile = context.getDatabasePath(TEST_DB_NAME)
        assertTrue("Файл тестовой БД должен существовать", dbFile.exists())

        val header = ByteArray(SQLITE_PLAINTEXT_HEADER.size)
        dbFile.inputStream().use { stream ->
            assertEquals(SQLITE_PLAINTEXT_HEADER.size, stream.read(header))
        }
        assertFalse(
            "Первые 16 байт — заголовок plaintext SQLite: БД НЕ зашифрована",
            header.contentEquals(SQLITE_PLAINTEXT_HEADER),
        )
    }

    @Test
    fun openWithoutKey_fails() {
        val dbFile = context.getDatabasePath(TEST_DB_NAME)
        assertTrue(dbFile.exists())

        var opened: SQLiteDatabase? = null
        var thrown: SQLiteException? = null
        try {
            // no-op DatabaseErrorHandler ОБЯЗАТЕЛЕН: дефолтный
            // DefaultDatabaseErrorHandler УДАЛЯЕТ файл при corruption-сигнале
            // («file is not a database» маппится в corruption в фреймворке).
            opened = SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
                DatabaseErrorHandler { },
            )
            // open ленив — форсируем чтение первой страницы.
            opened.rawQuery("SELECT count(*) FROM sqlite_master", null).close()
        } catch (e: SQLiteException) {
            thrown = e
        } finally {
            runCatching { opened?.close() }
        }
        assertNotNull(
            "Открытие зашифрованной БД без ключа должно падать с SQLiteException",
            thrown,
        )
    }

    private fun deleteTestDbFiles() {
        val dbFile = context.getDatabasePath(TEST_DB_NAME)
        dbFile.delete()
        File(dbFile.absolutePath + "-wal").delete()
        File(dbFile.absolutePath + "-shm").delete()
        File(dbFile.absolutePath + "-journal").delete()
    }

    private companion object {
        const val TEST_DB_NAME = "noono_encryption_test.db"
        const val TEST_DATE = "2099-12-31" // заведомо вне реальных данных
        /** Полная 16-байтовая сигнатура plaintext SQLite (включая NUL). */
        val SQLITE_PLAINTEXT_HEADER = "SQLite format 3".toByteArray(Charsets.US_ASCII) + 0.toByte()    }
}
