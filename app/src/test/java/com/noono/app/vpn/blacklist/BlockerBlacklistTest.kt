package com.noono.app.vpn.blacklist

import com.noono.app.data.blocker.BlockRuleEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты для движка блэклиста.
 *
 * Покрываем:
 *  - точное совпадение
 *  - wildcard (*.example.com) блокирует и домен, и поддомены
 *  - whitelist (ALLOW) имеет приоритет над блоком
 *  - case-insensitive (домены нормализуются)
 *  - перезагрузка replace()
 */
class BlockerBlacklistTest {

    private fun rule(
        domain: String,
        kind: BlockRuleEntity.Kind,
        enabled: Boolean = true,
    ) = BlockRuleEntity(
        domain = domain,
        kind = kind,
        source = BlockRuleEntity.Source.ASSET,
        createdAt = 0L,
        enabled = enabled,
    )

    @Test
    fun `exact match blocks`() {
        val bl = BlockerBlacklist()
        bl.replace(listOf(rule("badsite.com", BlockRuleEntity.Kind.EXACT)))
        assertTrue(bl.shouldBlock("badsite.com"))
        assertFalse(bl.shouldBlock("goodsite.com"))
    }

    @Test
    fun `wildcard blocks domain and all subdomains`() {
        val bl = BlockerBlacklist()
        bl.replace(listOf(rule("*.example.com", BlockRuleEntity.Kind.WILDCARD)))

        assertTrue(bl.shouldBlock("example.com"))        // сам домен тоже
        assertTrue(bl.shouldBlock("www.example.com"))
        assertTrue(bl.shouldBlock("deep.nested.example.com"))
        assertFalse(bl.shouldBlock("notexample.com"))
        assertFalse(bl.shouldBlock("example.org"))
    }

    @Test
    fun `allow wins over block`() {
        val bl = BlockerBlacklist()
        bl.replace(
            listOf(
                rule("*.example.com", BlockRuleEntity.Kind.WILDCARD),
                rule("cdn.example.com", BlockRuleEntity.Kind.ALLOW),
            )
        )
        assertFalse("whitelist должен выигрывать", bl.shouldBlock("cdn.example.com"))
        assertTrue("остальные поддомены блокируются", bl.shouldBlock("www.example.com"))
    }

    @Test
    fun `case insensitive matching`() {
        val bl = BlockerBlacklist()
        bl.replace(listOf(rule("BadSite.COM", BlockRuleEntity.Kind.EXACT)))
        assertTrue(bl.shouldBlock("badsite.com"))
        assertTrue(bl.shouldBlock("BADSITE.COM"))
        assertTrue(bl.shouldBlock("BadSite.Com"))
    }

    @Test
    fun `trailing dot is normalized`() {
        val bl = BlockerBlacklist()
        bl.replace(listOf(rule("example.com", BlockRuleEntity.Kind.EXACT)))
        assertTrue(bl.shouldBlock("example.com."))
    }

    @Test
    fun `disabled rules are ignored`() {
        val bl = BlockerBlacklist()
        bl.replace(
            listOf(
                rule("badsite.com", BlockRuleEntity.Kind.EXACT, enabled = false),
                rule("goodsite.com", BlockRuleEntity.Kind.EXACT, enabled = true),
            )
        )
        assertFalse(bl.shouldBlock("badsite.com"))
        assertTrue(bl.shouldBlock("goodsite.com"))
    }

    @Test
    fun `replace atomically swaps rules`() {
        val bl = BlockerBlacklist()
        bl.replace(listOf(rule("first.com", BlockRuleEntity.Kind.EXACT)))
        assertTrue(bl.shouldBlock("first.com"))

        bl.replace(listOf(rule("second.com", BlockRuleEntity.Kind.EXACT)))
        assertFalse("после replace старое правило не должно работать", bl.shouldBlock("first.com"))
        assertTrue(bl.shouldBlock("second.com"))
    }

    @Test
    fun `loadedSize reflects combined rules`() {
        val bl = BlockerBlacklist()
        bl.replace(
            listOf(
                rule("a.com", BlockRuleEntity.Kind.EXACT),
                rule("b.com", BlockRuleEntity.Kind.EXACT),
                rule("*.c.com", BlockRuleEntity.Kind.WILDCARD),
                rule("d.com", BlockRuleEntity.Kind.ALLOW),
            )
        )
        // exact Trie: 2 узла «com» (a, b)
        // wildcard Trie: 1 узел «com» (c)
        // allow Set: 1
        // 2 + 1 + 1 = 4
        assertEquals(4, bl.loadedSize())
    }

    @Test
    fun `empty input blocks nothing`() {
        val bl = BlockerBlacklist()
        bl.replace(emptyList())
        assertFalse(bl.shouldBlock("anything.com"))
    }

    @Test
    fun `empty domain returns false`() {
        val bl = BlockerBlacklist()
        bl.replace(listOf(rule("example.com", BlockRuleEntity.Kind.EXACT)))
        assertFalse(bl.shouldBlock(""))
        assertFalse(bl.shouldBlock("   "))
    }
}
