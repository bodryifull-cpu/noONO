package com.noono.app.data.app.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Провайдер passphrase для SQLCipher (ФАЗА 1.1).
 *
 * Решение по ключу (принято в плане, не переделывать):
 *  - passphrase — НЕ из PIN (PIN проверяется через БД — проблема курицы-и-яйца),
 *    а 32 случайных байта из [SecureRandom], генерируемые ОДИН раз;
 *  - в приватных SharedPreferences хранится не сам ключ, а его обёртка
 *    ключом AES/GCM/NoPadding из Android Keystore (Keystore-ключ не покидает
 *    TEE и не экспортируется);
 *  - при повторных запусках обёртка разворачивается и отдаётся в SupportFactory.
 *
 * Формат passphrase: 32 байта энтропии кодируются в 64-символьную hex-строку
 * (ASCII, 64 байта). Два основания:
 *  1. hex-строку можно безопасно вставить в SQL-литерал при миграции
 *     plaintext→SQLCipher (`ATTACH DATABASE ... KEY '<hex>'`);
 *  2. SQLCipher трактует ключ вида x'<64 hex>' как RAW-ключ, минуя PBKDF2,
 *     а любые другие байты — как passphrase через PBKDF2-HMAC-SHA256.
 *     ASCII-hex БЕЗ обёртки x'..' гарантированно идёт через PBKDF2, поэтому
 *     одинаково обрабатывается и в SupportFactory(byte[]), и в ATTACH KEY.
 *     Это критично: ключ, которым БД зашифрована при миграции, обязан
 *     совпасть с ключом, который потом подаёт Room через SupportFactory.
 *
 * PIN-derive rekey (привязка ключа БД к PIN пользователя) — фича v0.3, здесь
 * не реализуется.
 */
object DatabaseKeyProvider {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "noono_db_wrap_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_LENGTH_BITS = 128

    private const val PREFS_NAME = "noono_db_key_store"
    private const val PREF_WRAPPED_PASSPHRASE = "wrapped_passphrase"
    private const val PREF_WRAP_IV = "wrap_iv"

    /** Байт энтропии → 64 hex-символа passphrase. */
    private const val ENTROPY_BYTES = 32

    /**
     * Возвращает passphrase (64 байта ASCII-hex) для
     * [net.sqlcipher.database.SupportFactory].
     *
     * При первом вызове генерирует энтропию и сохраняет её обёртку; далее
     * разворачивает сохранённую. Возвращённый массив обнуляет SupportFactory
     * (clearPassphrase=true по умолчанию) после первого успешного открытия БД —
     * вручную до этого момента его не трогать: Room открывает БД лениво.
     *
     * @throws DatabaseKeyException если обёртка испорчена или Keystore-ключ
     *         утрачен (тогда зашифрованная БД не откроется — сценарий
     *         обрабатывается вызывающим кодом, см. AppDatabase).
     */
    @Synchronized
    fun getOrCreatePassphrase(context: Context): ByteArray {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val wrappedB64 = prefs.getString(PREF_WRAPPED_PASSPHRASE, null)
        val ivB64 = prefs.getString(PREF_WRAP_IV, null)
        if (wrappedB64 != null && ivB64 != null) {
            return try {
                unwrap(
                    Base64.decode(wrappedB64, Base64.NO_WRAP),
                    Base64.decode(ivB64, Base64.NO_WRAP),
                )
            } catch (e: Exception) {
                throw DatabaseKeyException(
                    "Не удалось развернуть ключ БД (обёртка испорчена или Keystore-ключ утрачен)",
                    e,
                )
            }
        }

        // Первая генерация: энтропия → hex-passphrase → обёртка в Keystore.
        val entropy = ByteArray(ENTROPY_BYTES).also(SecureRandom()::nextBytes)
        val passphrase = try {
            PinHasher.toHex(entropy).toByteArray(Charsets.US_ASCII)
        } finally {
            entropy.fill(0) // сырая энтропия дольше не нужна
        }

        val (blob, iv) = wrap(passphrase)
        // commit(), а не apply(): обёртка обязана лежать на диске ДО создания
        // зашифрованной БД. Иначе падение между созданием БД и записью prefs
        // сделало бы БД неоткрываемой навсегда.
        val saved = prefs.edit()
            .putString(PREF_WRAPPED_PASSPHRASE, Base64.encodeToString(blob, Base64.NO_WRAP))
            .putString(PREF_WRAP_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
            .commit()
        blob.fill(0)
        if (!saved) {
            passphrase.fill(0)
            throw DatabaseKeyException("SharedPreferences не приняли обёрнутый ключ БД")
        }
        return passphrase
    }

    /**
     * Удаляет сохранённую обёртку passphrase (Keystore-ключ остаётся — он
     * ни к чему не привязан и переиспользуется для следующей обёртки).
     *
     * Используется fallback-сценарием миграции: если существующая БД
     * неоткрываема и не мигрируется, она пересоздаётся с новым ключом.
     */
    @Synchronized
    fun deleteWrappedPassphrase(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(PREF_WRAPPED_PASSPHRASE)
            .remove(PREF_WRAP_IV)
            .apply()
    }

    // --- Android Keystore: AES/GCM обёртка -------------------------------------

    private fun getOrCreateKeystoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let {
            return it.secretKey
        }
        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            KEYSTORE_PROVIDER,
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                // Для GCM setEncryptionPaddings не нужен — но spec требует явно
                // запретить padding, иначе init() бросит InvalidAlgorithmParameterException.
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                // Без setUserAuthenticationRequired: БД нужна без биометрии/PIN
                // на каждый запуск; PIN-derive rekey — отдельная фича v0.3.
                .build()
        )
        return generator.generateKey()
    }

    /** Шифрует [plain] Keystore-ключом. Возвращает (blob, iv). */
    private fun wrap(plain: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKeystoreKey())
        val blob = cipher.doFinal(plain)
        return blob to cipher.iv
    }

    /** Расшифровывает обёртку. GCM сам проверяет целостность (tag mismatch → AEADBadTagException). */
    private fun unwrap(blob: ByteArray, iv: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            getOrCreateKeystoreKey(),
            GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv),
        )
        return cipher.doFinal(blob)
    }
}

/** Ошибка доступа к ключу БД (обёртка испорчена, Keystore-ключ утрачен). */
class DatabaseKeyException(message: String, cause: Throwable? = null) : Exception(message, cause)
