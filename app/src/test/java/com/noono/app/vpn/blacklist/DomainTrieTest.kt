package com.noono.app.vpn.blacklist

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Отдельные тесты для [DomainTrie], чтобы гарантировать корректность
 * обхода по доменному дереву независимо от [BlockerBlacklist].
 */
class DomainTrieTest {

    @Test
    fun `exact match works at any depth`() {
        val t = DomainTrie()
        t.insertExact("a.b.c.example.com")

        assertTrue(t.checkExact("a.b.c.example.com"))
        assertFalse(t.checkExact("b.c.example.com")) // точное, не префикс
        assertFalse(t.checkExact("x.a.b.c.example.com"))
    }

    @Test
    fun `wildcard blocks subdomains but only at right depth`() {
        val t = DomainTrie()
        t.insertWildcard("*.example.com")

        assertTrue(t.checkWildcard("example.com"))
        assertTrue(t.checkWildcard("a.example.com"))
        assertTrue(t.checkWildcard("a.b.example.com"))
        assertFalse(t.checkWildcard("notexample.com"))
    }

    @Test
    fun `multiple wildcards do not interfere`() {
        val t = DomainTrie()
        t.insertWildcard("*.example.com")
        t.insertWildcard("*.other.com")

        assertTrue(t.checkWildcard("a.example.com"))
        assertTrue(t.checkWildcard("a.other.com"))
        assertFalse(t.checkWildcard("a.some.com"))
    }
}
