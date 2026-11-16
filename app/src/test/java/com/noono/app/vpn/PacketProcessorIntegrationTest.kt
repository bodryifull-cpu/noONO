package com.noono.app.vpn

import com.noono.app.data.blocker.BlockRuleEntity
import com.noono.app.vpn.blacklist.BlockerBlacklist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Интеграционный smoke-test: проверяем весь путь пакета.
 *
 * Сценарий:
 *   1. Блэклист содержит *.pornhub.com
 *   2. Устройство отправляет DNS-запрос «www.pornhub.com» → UDP/53 → IP/UDP пакет
 *   3. PacketProcessor.decide() возвращает Decision.Block
 *   4. Внутри — корректный IP-ответ с UDP и NXDOMAIN-DNS
 *   5. Ответ валиден (ID сохранён, FLAGS = QR|RD|RA|RCODE=3)
 */
class PacketProcessorIntegrationTest {

    @Test
    fun `full path - blocked domain returns well-formed NXDOMAIN`() {
        val bl = BlockerBlacklist()
        bl.replace(
            listOf(
                BlockRuleEntity(
                    domain = "*.pornhub.com",
                    kind = BlockRuleEntity.Kind.WILDCARD,
                    source = BlockRuleEntity.Source.ASSET,
                    createdAt = 0L,
                ),
            )
        )

        // Шаг 1: собираем DNS-запрос.
        val dnsQuery = buildDnsQuery(
            id = 0x4242,
            qName = "www.pornhub.com",
            qType = 1,
            qClass = 1,
        )

        // Шаг 2: заворачиваем в UDP (srcPort 54321, dstPort 53).
        val udpPacket = buildUdpPacket(srcPort = 54321, dstPort = 53, payload = dnsQuery)

        // Шаг 3: заворачиваем в IPv4 (src 192.168.1.100 → dst 1.1.1.1).
        val ipPacket = buildIpv4Packet(srcIp = "192.168.1.100", dstIp = "1.1.1.1", payload = udpPacket)

        // Шаг 4: решаем.
        val decision = PacketProcessor.decide(ipPacket) { domain ->
            bl.shouldBlock(domain)
        }

        // Шаг 5: проверяем результат.
        assertTrue("Expected Block decision", decision is Decision.Block)
        val response = (decision as Decision.Block).responsePacket

        // --- Проверяем IPv4-header ответа ---
        val versionIhl = response[0].toInt() and 0xFF
        val version = (versionIhl ushr 4) and 0x0F
        assertEquals("IPv4", 4, version)

        // src/dst IP-адреса поменяны местами.
        assertEquals("src IP должен быть 1.1.1.1", "1.1.1.1", ipv4ToString(response, 12))
        assertEquals("dst IP должен быть 192.168.1.100", "192.168.1.100", ipv4ToString(response, 16))

        // Протокол = UDP (17).
        assertEquals(17, response[9].toInt() and 0xFF)

        // --- Проверяем UDP-header ---
        val ihlWords = versionIhl and 0x0F
        val ipHeaderLen = ihlWords * 4
        val srcPort = ((response[ipHeaderLen].toInt() and 0xFF) shl 8) or
            (response[ipHeaderLen + 1].toInt() and 0xFF)
        val dstPort = ((response[ipHeaderLen + 2].toInt() and 0xFF) shl 8) or
            (response[ipHeaderLen + 3].toInt() and 0xFF)
        assertEquals("srcPort ответа = dstPort запроса", 53, srcPort)
        assertEquals("dstPort ответа = srcPort запроса", 54321, dstPort)

        // --- Проверяем DNS ---
        val dnsStart = ipHeaderLen + 8
        val respId = ((response[dnsStart].toInt() and 0xFF) shl 8) or
            (response[dnsStart + 1].toInt() and 0xFF)
        assertEquals("DNS ID должен сохраниться", 0x4242, respId)

        val dnsFlags = ((response[dnsStart + 2].toInt() and 0xFF) shl 8) or
            (response[dnsStart + 3].toInt() and 0xFF)
        // FLAGS: QR=1 (0x8000), RD=1 (0x0100), RA=1 (0x0080), RCODE=3 (0x0003) → 0x8183
        assertEquals(0x8183, dnsFlags)
    }

    @Test
    fun `full path - non-blocked domain returns Forward with raw DNS bytes`() {
        val bl = BlockerBlacklist()
        bl.replace(
            listOf(
                BlockRuleEntity(
                    domain = "*.pornhub.com",
                    kind = BlockRuleEntity.Kind.WILDCARD,
                    source = BlockRuleEntity.Source.ASSET,
                    createdAt = 0L,
                ),
            )
        )

        val dnsQuery = buildDnsQuery(0x1234, "github.com", qType = 1, qClass = 1)
        val udp = buildUdpPacket(11111, 53, dnsQuery)
        val ip = buildIpv4Packet("10.0.0.5", "1.1.1.1", udp)

        val decision = PacketProcessor.decide(ip) { bl.shouldBlock(it) }

        assertTrue("Expected Forward decision", decision is Decision.Forward)
        val forward = decision as Decision.Forward
        // DNS-payload должен быть передан как есть — он и есть то, что мы
        // отдадим upstream-форвардеру.
        assertEquals(dnsQuery.size, forward.rawDnsPayload.size)
        assertEquals(0x1234, ((forward.rawDnsPayload[0].toInt() and 0xFF) shl 8) or
            (forward.rawDnsPayload[1].toInt() and 0xFF))
    }

    @Test
    fun `TCP packet is dropped`() {
        // Собираем IPv4+TCP пакет — должен быть Drop.
        val tcpSegment = ByteArray(20) // минимальный TCP-заголовок
        val ip = buildIpv4Packet("10.0.0.5", "1.1.1.1", tcpSegment, protocol = 6)
        val decision = PacketProcessor.decide(ip) { false }
        assertTrue("Expected Drop decision for TCP", decision is Decision.Drop)
    }

    @Test
    fun `UDP packet on non-DNS port is dropped`() {
        // UDP на порт 443 (типичный HTTPS) — не DNS, Drop.
        val payload = ByteArray(10)
        val udp = buildUdpPacket(12345, 443, payload)
        val ip = buildIpv4Packet("10.0.0.5", "1.1.1.1", udp)
        val decision = PacketProcessor.decide(ip) { false }
        assertTrue("Expected Drop decision for UDP/443", decision is Decision.Drop)
    }

    @Test
    fun `whitelist domain is NOT blocked even if rule would match`() {
        val bl = BlockerBlacklist()
        bl.replace(
            listOf(
                BlockRuleEntity(
                    domain = "*.example.com",
                    kind = BlockRuleEntity.Kind.WILDCARD,
                    source = BlockRuleEntity.Source.ASSET,
                    createdAt = 0L,
                ),
                BlockRuleEntity(
                    domain = "cdn.example.com",
                    kind = BlockRuleEntity.Kind.ALLOW,
                    source = BlockRuleEntity.Source.ASSET,
                    createdAt = 0L,
                ),
            )
        )

        val dnsQuery = buildDnsQuery(0x9999, "cdn.example.com", qType = 1, qClass = 1)
        val udp = buildUdpPacket(55555, 53, dnsQuery)
        val ip = buildIpv4Packet("10.0.0.5", "1.1.1.1", udp)

        val decision = PacketProcessor.decide(ip) { bl.shouldBlock(it) }
        assertTrue("whitelist должен пройти как Forward", decision is Decision.Forward)
    }

    // --- Хелперы для сборки тестовых пакетов ----------------------------------

    private fun buildDnsQuery(id: Int, qName: String, qType: Int, qClass: Int): ByteArray {
        val buf = ByteBuffer.allocate(512).order(ByteOrder.BIG_ENDIAN)
        buf.putShort(id.toShort())
        buf.putShort(0x0100) // RD=1
        buf.putShort(1) // QDCOUNT
        buf.putShort(0)
        buf.putShort(0)
        buf.putShort(0)
        for (label in qName.split('.')) {
            buf.put(label.length.toByte())
            for (ch in label) buf.put(ch.code.toByte())
        }
        buf.put(0)
        buf.putShort(qType.toShort())
        buf.putShort(qClass.toShort())
        return buf.array().copyOf(buf.position())
    }

    private fun buildUdpPacket(srcPort: Int, dstPort: Int, payload: ByteArray): ByteArray {
        val udpLen = 8 + payload.size
        val buf = ByteBuffer.allocate(udpLen).order(ByteOrder.BIG_ENDIAN)
        buf.putShort(srcPort.toShort())
        buf.putShort(dstPort.toShort())
        buf.putShort(udpLen.toShort())
        buf.putShort(0) // checksum = 0
        buf.put(payload)
        return buf.array()
    }

    private fun buildIpv4Packet(
        srcIp: String,
        dstIp: String,
        payload: ByteArray,
        protocol: Int = 17,
    ): ByteArray {
        val totalLen = 20 + payload.size
        val buf = ByteBuffer.allocate(totalLen).order(ByteOrder.BIG_ENDIAN)
        // version/IHL = 0x45 (v4, headerLen=5*4=20)
        buf.put(0x45)
        buf.put(0) // DSCP/ECN
        buf.putShort(totalLen.toShort())
        buf.putShort(0) // ID
        buf.putShort(0) // flags/fragment
        buf.put(64) // TTL
        buf.put(protocol.toByte())
        buf.putShort(0) // checksum
        buf.put(ipv4ToBytes(srcIp))
        buf.put(ipv4ToBytes(dstIp))
        buf.put(payload)
        return buf.array()
    }

    private fun ipv4ToBytes(ip: String): ByteArray {
        return ip.split('.').map { it.toInt().toByte() }.toByteArray()
    }

    private fun ipv4ToString(packet: ByteArray, offset: Int): String {
        return (0 until 4).joinToString(".") { (packet[offset + it].toInt() and 0xFF).toString() }
    }
}
