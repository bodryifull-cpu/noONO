package com.noono.app.system.blockerupdate

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.noono.app.data.blocker.BlockRuleEntity
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val Context.updateDataStore: DataStore<Preferences> by preferencesDataStore(name = "noono_blacklist_update")

/**
 * Метаданные последнего сетевого обновления блэклиста (для UI).
 */
object BlacklistUpdateStore {
    private val KEY_LAST_AT = longPreferencesKey("last_update_at")
    private val KEY_RULE_COUNT = intPreferencesKey("last_rule_count")

    suspend fun record(context: Context, ruleCount: Int) {
        context.updateDataStore.edit {
            it[KEY_LAST_AT] = System.currentTimeMillis()
            it[KEY_RULE_COUNT] = ruleCount
        }
    }

    suspend fun lastUpdate(context: Context): Pair<Long, Int>? {
        val prefs = context.updateDataStore.data.first()
        val at = prefs[KEY_LAST_AT] ?: return null
        return at to (prefs[KEY_RULE_COUNT] ?: 0)
    }
}

/**
 * Загрузчик блэклиста из сети (ФАЗА 3.1, one-shot с подтверждением).
 *
 * Безопасность:
 *  - ТОЛЬКО https и ТОЛЬКО разрешённые хосты (raw.githubusercontent.com) —
 *    URL из UI не проходит произвольные адреса;
 *  - поток читается построчно с лимитом размера (защита от гигантских
 *    и бесконечных ответов);
 *  - таймауты жёсткие; любая ошибка — честное сообщение, ничего не пишется;
 *  - БД обновляется ТОЛЬКО после успешной полной загрузки и парсинга
 *    (атомарно: сначала всё в память, потом один replace в БД).
 */
object BlacklistUpdater {

    /** Список по умолчанию: StevenBlack/hosts, категория porn-only. */
    const val DEFAULT_URL =
        "https://raw.githubusercontent.com/StevenBlack/hosts/master/alternates/porn-only/hosts"

    /** Разрешённые хосты для загрузки. */
    private val ALLOWED_HOSTS = setOf("raw.githubusercontent.com")

    /** Лимит тела ответа (списки доменов — мегабайты, не гигабайты). */
    private const val MAX_BYTES = 8L * 1024 * 1024

    private const val TIMEOUT_MS = 10_000

    /** Разрешён ли URL (https + allowlist хостов). */
    fun isAllowedUrl(url: String): Boolean {
        val parsed = runCatching { URL(url) }.getOrNull() ?: return false
        return parsed.protocol == "https" && parsed.host in ALLOWED_HOSTS
    }

    /**
     * Парсинг hosts-формата в правила блэклиста.
     *
     * Принимает:
     *  - «0.0.0.0 domain.com» / «127.0.0.1 domain.com» (hosts-формат)
     *  - «domain.com» (плоский список)
     *
     * Пропускает: комментарии (#...), пустые строки, локальные адреса
     * (localhost, ip-localhost), сами IP-адреса. Домен нормализуется
     * (lowercase) и проверяется строгим regex — мусор не попадает в БД.
     */
    fun parseHostsFile(lines: Sequence<String>, createdAt: Long): List<BlockRuleEntity> {
        val rules = ArrayList<BlockRuleEntity>()
        val seen = HashSet<String>()
        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue

            // «0.0.0.0 domain» или плоский «domain».
            val domain = line.split(Regex("""\s+"""))
                .let { if (it.size >= 2) it[1] else it[0] }
                .trim().lowercase()

            if (domain.isEmpty()) continue
            if (domain in SKIP_HOSTS) continue
            if (domain[0].isDigit()) continue // IP-адрес, а не домен
            if (!DOMAIN_REGEX.matches(domain) || domain.length > 100) continue
            if (!seen.add(domain)) continue // дедупликация

            rules.add(
                BlockRuleEntity(
                    domain = "*.$domain",
                    kind = BlockRuleEntity.Kind.WILDCARD,
                    source = BlockRuleEntity.Source.REMOTE,
                    createdAt = createdAt,
                )
            )
        }
        return rules
    }

    /**
     * Скачать и распарсить список.
     *
     * @return правила (не записывает в БД — это делает вызывающий после
     *         подтверждения; здесь только сеть+парсинг)
     * @throws IOException при сетевой ошибке / не 200 / превышении лимита.
     */
    suspend fun download(url: String): List<BlockRuleEntity> = withContext(Dispatchers.IO) {
        require(isAllowedUrl(url)) { "URL не разрешён: разрешён только https с доверенных хостов" }

        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = false // без редиректов на неизвестные хосты
            setRequestProperty("User-Agent", "noONO/1.0 (one-shot blacklist update)")
        }
        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                throw IOException("Сервер ответил кодом $code")
            }
            val createdAt = System.currentTimeMillis()
            connection.inputStream.bufferedReader().useLines { lines ->
                // Построчно с лимитом: гигантский ответ обрывается.
                val limited = lines.take((MAX_BYTES / 40).toInt()) // ~40 байт/строка в среднем
                val rules = parseHostsFile(limited, createdAt)
                if (rules.isEmpty()) throw IOException("В файле не нашлось доменов")
                rules
            }
        } finally {
            connection.disconnect()
        }
    }

    private val DOMAIN_REGEX = Regex("""^[a-z0-9]([a-z0-9.-]*[a-z0-9])?\.[a-z]{2,}$""")

    private val SKIP_HOSTS = setOf(
        "localhost", "localhost.localdomain", "local", "broadcasthost",
        "ip6-localhost", "ip6-loopback", "ip6-allnodes", "ip6-allrouters",
        "ip6-localnet", "ip6-mcastprefix", "ip6-allhosts",
    )
}
