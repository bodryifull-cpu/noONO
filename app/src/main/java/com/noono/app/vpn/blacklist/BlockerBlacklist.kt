package com.noono.app.vpn.blacklist

import com.noono.app.data.blocker.BlockRuleEntity
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Объединённый движок проверки доменов.
 *
 * Внутри — три независимых индекса:
 *  - exactTrie — для EXACT правил (быстрый поиск «этот конкретный домен»)
 *  - wildcardTrie — для WILDCARD правил (блок example.com + всех поддоменов)
 *  - allowSet — whitelist (никогда не блокируем, важно для совместимости
 *               с сайтами, на которые ссылаются заблокированные страницы)
 *
 * Потокобезопасность: все три индекса обёрнуты в AtomicReference снимков.
 * Обновление блэклиста = создать новый снимок → атомарно переприсвоить.
 * Чтение из VPN-сервиса идёт через get() — без блокировок.
 */
@Singleton
class BlockerBlacklist @Inject constructor() {

    private data class Snapshot(
        val exact: DomainTrie,
        val wildcard: DomainTrie,
        val allow: Set<String>,
    )

    private val snapshot = AtomicReference(Snapshot(DomainTrie(), DomainTrie(), emptySet()))

    /**
     * Загрузить (или перезагрузить) блэклист. Полная замена — старые правила
     * уходят. Это сознательный выбор: блэклисты — append-only структуры,
     * инкрементальное обновление добавляет сложности без выигрыша.
     */
    fun replace(rules: List<BlockRuleEntity>) {
        val exact = DomainTrie()
        val wildcard = DomainTrie()
        val allow = HashSet<String>()

        for (rule in rules) {
            if (!rule.enabled) continue
            val domain = rule.domain.trim().lowercase().trimEnd('.')
            if (domain.isEmpty()) continue

            when (rule.kind) {
                BlockRuleEntity.Kind.EXACT    -> exact.insertExact(domain)
                BlockRuleEntity.Kind.WILDCARD -> wildcard.insertWildcard(domain)
                BlockRuleEntity.Kind.ALLOW    -> allow.add(domain)
            }
        }

        snapshot.set(Snapshot(exact, wildcard, allow))
    }

    /**
     * Решение о блокировке.
     *
     * Логика:
     *  1. Если домен в ALLOW → пропустить (никогда не блокируем whitelist).
     *  2. Если EXACT-совпадение в блэклисте → блок.
     *  3. Если WILDCARD-совпадение в блэклисте → блок.
     *  4. Иначе — пропустить.
     *
     * @return true, если домен нужно блокировать.
     */
    fun shouldBlock(domain: String): Boolean {
        val normalized = domain.trim().lowercase().trimEnd('.')
        if (normalized.isEmpty()) return false

        val s = snapshot.get()
        // Whitelist имеет приоритет: даже если правило говорит «блок»,
        // явный allow выигрывает. Это защищает от ложных срабатываний.
        if (normalized in s.allow) return false
        if (s.exact.checkExact(normalized)) return true
        if (s.wildcard.checkWildcard(normalized)) return true
        return false
    }

    /** Количество загруженных правил (для отладки/QA). */
    fun loadedSize(): Int {
        val s = snapshot.get()
        return s.exact.size() + s.wildcard.size() + s.allow.size
    }
}
