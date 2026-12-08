package com.noono.app.system.blockerupdate

import com.noono.app.data.blocker.BlockRuleEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты [BlacklistUpdater]: парсер hosts-формата и валидатор URL.
 */
class BlacklistUpdaterTest {

    // --- isAllowedUrl ------------------------------------------------------------

    @Test
    fun `allowed url is https on trusted host`() {
        assertTrue(BlacklistUpdater.isAllowedUrl(BlacklistUpdater.DEFAULT_URL))
    }

    @Test
    fun `http is rejected`() {
        assertFalse(BlacklistUpdater.isAllowedUrl("http://raw.githubusercontent.com/x"))
    }

    @Test
    fun `untrusted host is rejected`() {
        assertFalse(BlacklistUpdater.isAllowedUrl("https://evil.example.com/hosts"))
    }

    @Test
    fun `garbage string is rejected`() {
        assertFalse(BlacklistUpdater.isAllowedUrl("not a url"))
        assertFalse(BlacklistUpdater.isAllowedUrl(""))
        assertFalse(BlacklistUpdater.isAllowedUrl("ftp://raw.githubusercontent.com/x"))
    }

    // --- parseHostsFile ------------------------------------------------------------

    private fun rulesOf(vararg lines: String): List<BlockRuleEntity> =
        BlacklistUpdater.parseHostsFile(lines.asSequence(), createdAt = 0L)

    @Test
    fun `hosts format with ip prefix is parsed`() {
        val rules = rulesOf("0.0.0.0 example.com")
        assertEquals(1, rules.size)
        assertEquals("*.example.com", rules[0].domain)
        assertEquals(BlockRuleEntity.Kind.WILDCARD, rules[0].kind)
        assertEquals(BlockRuleEntity.Source.REMOTE, rules[0].source)
    }

    @Test
    fun `plain flat list is parsed`() {
        val rules = rulesOf("example.com", "another.org")
        assertEquals(2, rules.size)
        assertEquals("*.another.org", rules[1].domain)
    }

    @Test
    fun `comments and blanks are skipped`() {
        val rules = rulesOf("# comment", "", "   ", "0.0.0.0 example.com")
        assertEquals(1, rules.size)
    }

    @Test
    fun `localhost entries and ips are skipped`() {
        val rules = rulesOf(
            "0.0.0.0 localhost",
            "0.0.0.0 broadcasthost",
            "127.0.0.1 ip6-localhost",
            "0.0.0.0 1.2.3.4", // сам IP, а не домен
            "0.0.0.0 good-domain.net",
        )
        assertEquals(listOf("*.good-domain.net"), rules.map { it.domain })
    }

    @Test
    fun `duplicates are deduplicated`() {
        val rules = rulesOf("0.0.0.0 example.com", "0.0.0.0 example.com", "Example.COM")
        assertEquals(1, rules.size)
    }

    @Test
    fun `malformed domains are rejected`() {
        val rules = rulesOf(
            "0.0.0.0 no_dot",
            "0.0.0.0 ..double-dot..com",
            "0.0.0.0 ok.example.com",
        )
        assertEquals(listOf("*.ok.example.com"), rules.map { it.domain })
    }

    @Test
    fun `empty input gives empty rules`() {
        assertTrue(rulesOf().isEmpty())
    }
}
