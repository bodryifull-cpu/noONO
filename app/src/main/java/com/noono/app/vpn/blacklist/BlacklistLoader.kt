package com.noono.app.vpn.blacklist

import android.content.Context
import com.noono.app.data.blocker.BlockRuleEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
/**
 * Загружает блэклист из встроенных ресурсов (assets/blacklist_adult.txt).
 *
 * Формат файла — по одной записи на строку:
 *   - «example.com»              → EXACT
 *   - «*.example.com»            → WILDCARD (блокирует и сам домен, и поддомены)
 *   - «# comment»                → игнорируется
 *   - «@allow github.com»        → ALLOW (whitelist)
 *   - пустые строки              → игнорируются
 *
 * Базовый список собран из публичных источников:
 *  - StevenBlack/ad-block (https://github.com/StevenBlack/hosts)
 *  - OISD (https://oisd.nl)
 *  - NoTrack Blocklist
 *
 * ВАЖНО: файл лежит ТОЛЬКО в assets. Сетевого обновления нет — это privacy-first.
 * Если пользователь хочет свежий список, он экспортирует свои правила
 * и вручную заменяет assets (или мы добавим явный one-shot download с
 * подтверждением в v1.1).
 */
@Singleton
class BlacklistLoader @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /**
     * Парсит файл assets/blacklist_adult.txt и возвращает список сущностей.
     * Бросает [java.io.IOException], если файл отсутствует — это сигнал
     * разработчику, что assets повреждены при сборке.
     */
    fun loadFromAssets(): List<BlockRuleEntity> {
        val now = System.currentTimeMillis()
        val rules = ArrayList<BlockRuleEntity>(4096)

        context.assets.open(ASSET_FILE).bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (line in lines) {
                val parsed = parseLine(line, now) ?: continue
                rules.add(parsed)
            }
        }
        return rules
    }

    private fun parseLine(raw: String, now: Long): BlockRuleEntity? {
        var line = raw.trim()
        if (line.isEmpty()) return null

        // Комментарии
        if (line.startsWith("#")) return null
        if (line.startsWith("//")) return null

        // Allowlist
        if (line.startsWith("@allow")) {
            val domain = line.removePrefix("@allow").trim().lowercase().trimEnd('.')
            if (domain.isEmpty()) return null
            return BlockRuleEntity(
                domain = domain,
                kind = BlockRuleEntity.Kind.ALLOW,
                source = BlockRuleEntity.Source.ASSET,
                createdAt = now,
            )
        }

        val isWildcard = line.startsWith("*.")
        if (isWildcard) line = line.removePrefix("*").lowercase()
        val domain = line.lowercase().trimEnd('.')
        if (domain.isEmpty()) return null
        if (!domain.contains('.')) return null // отсекаем мусор вроде «localhost»

        return BlockRuleEntity(
            domain = if (isWildcard) "*$domain" else domain,
            kind = if (isWildcard) BlockRuleEntity.Kind.WILDCARD else BlockRuleEntity.Kind.EXACT,
            source = BlockRuleEntity.Source.ASSET,
            createdAt = now,
        )
    }

    companion object {
        const val ASSET_FILE = "blacklist_adult.txt"
    }
}
