package com.noono.app.vpn.dns

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Тесты для [DnsPacketCodec].
 *
 * Покрываем:
 *  - парсинг валидного запроса
 *  - сборку NXDOMAIN-ответа
 *  - обработку битых/обрезанных пакетов
 *  - формат-ошибку
 */
class DnsPacketCodecTest {

    @Test
    fun `parses valid A query for example_com`() {
        // Запрос: example.com A IN
        val payload = buildQuery(
            id = 0x1234,
            qName = "example.com",
            qType = 1, // A
            qClass = 1, // IN
        )

        val msg = DnsPacketCodec.parse(payload)

        assertNotNull("Expected valid parse", msg)
        msg!!
        assertEquals(0x1234, msg.header.id)
        assertEquals(1, msg.header.qdCount)
        assertTrue("Expected query (QR=0)", msg.header.isQuery)
        assertNotNull(msg.question)
        assertEquals("example.com", msg.question!!.qName)
        assertEquals(1, msg.question.qType)
        assertEquals(1, msg.question.qClass)
    }

    @Test
    fun `parses AAAA query`() {
        val payload = buildQuery(0xABCD, "ipv6.example.org", qType = 28, qClass = 1)
        val msg = DnsPacketCodec.parse(payload)
        assertNotNull(msg)
        assertEquals(28, msg!!.question!!.qType)
        assertEquals("ipv6.example.org", msg.question.qName)
    }

    @Test
    fun `parses multi-label domain`() {
        val payload = buildQuery(1, "a.b.c.deep.example.io", qType = 1, qClass = 1)
        val msg = DnsPacketCodec.parse(payload)
        assertEquals("a.b.c.deep.example.io", msg!!.question!!.qName)
    }

    @Test
    fun `returns null for truncated header`() {
        val tooShort = ByteArray(5) // меньше 12 байт header'а
        assertNull(DnsPacketCodec.parse(tooShort))
    }

    @Test
    fun `returns null for zero question count`() {
        // Пустой пакет с header и QDCOUNT=0 → нечего парсить.
        val payload = ByteArray(12)
        assertNull(DnsPacketCodec.parse(payload))
    }

    @Test
    fun `nxdomain response has RCODE 3 and echoes question`() {
        val query = buildQuery(id = 0xCAFE, qName = "blocked.example", qType = 1, qClass = 1)
        val msg = DnsPacketCodec.parse(query)!!
        val response = DnsPacketCodec.buildNxDomainResponse(msg)

        // Первые 12 байт — header.
        assertEquals(0xCAFE, ((response[0].toInt() and 0xFF) shl 8) or (response[1].toInt() and 0xFF))

        // FLAGS = 0x8183 (QR=1, RD=1, RA=1, RCODE=3)
        val flags = ((response[2].toInt() and 0xFF) shl 8) or (response[3].toInt() and 0xFF)
        assertEquals(0x8183, flags)

        // QDCOUNT = 1
        val qdCount = ((response[4].toInt() and 0xFF) shl 8) or (response[5].toInt() and 0xFF)
        assertEquals(1, qdCount)

        // ANCOUNT = 0
        val anCount = ((response[6].toInt() and 0xFF) shl 8) or (response[7].toInt() and 0xFF)
        assertEquals(0, anCount)
    }

    @Test
    fun `format error response has RCODE 1`() {
        val resp = DnsPacketCodec.buildFormatErrorResponse(originalId = 0xBEEF)
        assertEquals(0xBEEF, ((resp[0].toInt() and 0xFF) shl 8) or (resp[1].toInt() and 0xFF))
        // FLAGS = 0x8181 (QR=1, RD=1, RA=1, RCODE=1)
        val flags = ((resp[2].toInt() and 0xFF) shl 8) or (resp[3].toInt() and 0xFF)
        assertEquals(0x8181, flags)
    }

    /**
     * Собрать минимальный DNS-запрос вручную. Используется только в тестах
     * (в проде этим занимается ОС/браузер).
     */
    private fun buildQuery(id: Int, qName: String, qType: Int, qClass: Int): ByteArray {
        val buf = java.nio.ByteBuffer.allocate(512).order(java.nio.ByteOrder.BIG_ENDIAN)

        // Header
        buf.putShort(id.toShort())
        buf.putShort(0x0100) // RD=1
        buf.putShort(1)      // QDCOUNT
        buf.putShort(0)      // ANCOUNT
        buf.putShort(0)      // NSCOUNT
        buf.putShort(0)      // ARCOUNT

        // QNAME
        for (label in qName.split('.')) {
            buf.put(label.length.toByte())
            for (ch in label) buf.put(ch.code.toByte())
        }
        buf.put(0) // терминатор

        // QTYPE, QCLASS
        buf.putShort(qType.toShort())
        buf.putShort(qClass.toShort())

        val out = ByteArray(buf.position())
        System.arraycopy(buf.array(), 0, out, 0, out.size)
        return out
    }
}
