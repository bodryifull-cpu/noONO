package com.noono.app.vpn

import com.noono.app.vpn.dns.DnsMessage
import com.noono.app.vpn.dns.DnsPacketCodec
import java.io.IOException
import java.net.InetAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Решение по одному IP-пакету, прочитанному из VPN-туннеля.
 *
 * Возвращает одно из:
 *  - [Decision.Block]  — синтетический NXDOMAIN-ответ, который нужно отдать клиенту.
 *  - [Decision.Forward] — форвардить как есть на upstream (сейчас не реализовано в прототипе).
 *  - [Decision.Drop]    — отбросить (не DNS, не UDP/53).
 */
internal sealed class Decision {
    data class Block(val responsePacket: ByteArray) : Decision()

    /**
     * Форвардить DNS-запрос upstream-серверу.
     *
     * @param rawDnsPayload байты DNS-сообщения — то, что уходит upstream'у.
     * @param buildResponse оборачивает DNS-ОТВЕТ upstream'а в корректный
     *        IP+UDP-пакет (src/dst меняются местами, checksum'ы считаются).
     *        Без этой обёртки ответ нельзя писать в туннель — ОС ждёт
     *        полноценный IP-пакет, а голый DNS-payload молча дропает
     *        (это и был баг «не работают все сайты»).
     * @param servFailResponse готовый SERVFAIL в IP+UDP-обёртке — отдаём,
     *        если upstream не ответил (клиент получает быстрый отказ
     *        вместо таймаута).
     */
    data class Forward(
        val rawDnsPayload: ByteArray,
        val buildResponse: (ByteArray) -> ByteArray,
        val servFailResponse: ByteArray,
    ) : Decision()

    object Drop : Decision()
}

/**
 * Низкоуровневый разбор IP-пакетов из туннеля.
 *
 * Минимальная схема разбора:
 *
 *   IPv4 header (20+ байт):
 *     version/IHL (1 байт) | DSCP/ECN (1) | Total Length (2) | ... | Protocol (1) | ...
 *     | SrcAddr (4) | DstAddr (4) | [options]
 *
 *   UDP header (8 байт):
 *     SrcPort (2) | DstPort (2) | Length (2) | Checksum (2) | payload
 *
 * Нас интересует только ветка IPv4 + UDP + dst-port 53. IPv6 в прототипе
 * игнорируется (форвардим как есть — но в нашем тестовом сценарии ОС
 * маршрутизирует IPv6-DNS на тот же upstream, поэтому форвард можно
 * реализовать позже).
 *
 * Почему ручной разбор, а не [java.net.DatagramPacket]?
 *  VpnService отдаёт нам СЫРЫЕ IP-пакеты на уровне L3, а не UDP-сокеты.
 *  DatagramSocket тут не применим.
 */
internal object PacketProcessor {

    private const val PROTO_ICMP = 1
    private const val PROTO_TCP = 6
    private const val PROTO_UDP = 17

    /**
     * Решить, что делать с пакетом.
     *
     * @param raw сырой IP-пакет (начинается с версии/IHL)
     * @param matcher функция проверки домена (blocklist lookup)
     */
    fun decide(
        raw: ByteArray,
        matcher: (String) -> Boolean,
    ): Decision {
        if (raw.isEmpty()) return Decision.Drop

        val versionIhl = raw[0].toInt() and 0xFF
        val version = (versionIhl ushr 4) and 0x0F
        val ihlWords = versionIhl and 0x0F
        val headerLen = ihlWords * 4

        // Прототип работает только с IPv4. IPv6 → drop.
        if (version != 4 || headerLen < 20 || raw.size < headerLen) {
            return Decision.Drop
        }

        val buf = ByteBuffer.wrap(raw).order(ByteOrder.BIG_ENDIAN)

        // Total Length из заголовка (на случай, если VPN отдаёт обрезанные пакеты).
        val totalLength = buf.getShort(2).toInt() and 0xFFFF
        val effectiveLen = minOf(raw.size, totalLength)
        if (effectiveLen < headerLen) return Decision.Drop

        val protocol = buf.get(9).toInt() and 0xFF
        if (protocol != PROTO_UDP) {
            // TCP/ICMP сюда попадать не должны: маршруты туннеля — только
            // до DNS-резолверов. Если всё же попали — отбрасываем.
            return Decision.Drop
        }

        val srcAddr = readIpv4(buf, 12)
        val dstAddr = readIpv4(buf, 16)

        // UDP-заголовок
        val udpStart = headerLen
        if (effectiveLen < udpStart + 8) return Decision.Drop

        val srcPort = readShortBE(raw, udpStart).toInt() and 0xFFFF
        val dstPort = readShortBE(raw, udpStart + 2).toInt() and 0xFFFF
        if (dstPort != 53) return Decision.Drop

        // DNS payload
        val dnsStart = udpStart + 8
        val dnsEnd = effectiveLen
        val dnsLen = dnsEnd - dnsStart
        if (dnsLen <= 0 || dnsLen > 4096) return Decision.Drop

        val dnsPayload = ByteArray(dnsLen)
        System.arraycopy(raw, dnsStart, dnsPayload, 0, dnsLen)

        val message: DnsMessage = DnsPacketCodec.parse(dnsPayload) ?: run {
            // Битый DNS — отдадим формат-ошибку, чтобы клиент не висел.
            val errResp = DnsPacketCodec.buildFormatErrorResponse(originalId = 0)
            return Decision.Block(buildUdpResponse(raw, headerLen, srcAddr, dstAddr, srcPort, dstPort, errResp))
        }

        val qName = message.question?.qName ?: return Decision.Drop

        return if (matcher(qName)) {
            // Заблокировано → NXDOMAIN
            val nxResp = DnsPacketCodec.buildNxDomainResponse(message)
            Decision.Block(buildUdpResponse(raw, headerLen, srcAddr, dstAddr, srcPort, dstPort, nxResp))
        } else {
            // Не заблокировано → форвардим upstream'у. Сразу готовим
            // обёртку для ответа и SERVFAIL на случай молчания upstream'а.
            Decision.Forward(
                rawDnsPayload = dnsPayload,
                buildResponse = { upstreamResp ->
                    buildUdpResponse(raw, headerLen, srcAddr, dstAddr, srcPort, dstPort, upstreamResp)
                },
                servFailResponse = buildUdpResponse(
                    raw, headerLen, srcAddr, dstAddr, srcPort, dstPort,
                    DnsPacketCodec.buildServFailResponse(message),
                ),
            )
        }
    }

    /**
     * Собрать IP+UDP-обёртку вокруг DNS-ответа. Меняем местами src/dst,
     * выставляем корректные длины и считаем нулевые контрольные суммы
     * (многие клиенты их игнорируют, а считать UDP-checksum по RFC — лишний
     * код в прототипе; корректный checksum добавим в v1.0).
     */
    private fun buildUdpResponse(
        originalIp: ByteArray,
        ipHeaderLen: Int,
        srcAddr: ByteArray,
        dstAddr: ByteArray,
        srcPort: Int,
        dstPort: Int,
        dnsPayload: ByteArray,
    ): ByteArray {
        val udpLen = 8 + dnsPayload.size
        val totalLen = ipHeaderLen + udpLen
        val out = ByteArray(totalLen)

        // IP header (копия + подмена src/dst и total length)
        System.arraycopy(originalIp, 0, out, 0, ipHeaderLen)
        // swap src/dst
        System.arraycopy(dstAddr, 0, out, 12, 4)
        System.arraycopy(srcAddr, 0, out, 16, 4)
        // total length
        out[2] = ((totalLen ushr 8) and 0xFF).toByte()
        out[3] = (totalLen and 0xFF).toByte()
        // TTL
        out[8] = 64
        // checksum = 0 перед вычислением
        out[10] = 0
        out[11] = 0
        // IPv4 header checksum считаем САМИ: «ОС пересчитает» не гарантировано,
        // пакеты с нулевой/неверной суммой Android вправе отбросить.
        writeIpv4HeaderChecksum(out, ipHeaderLen)

        // UDP header
        val off = ipHeaderLen
        out[off] = ((dstPort ushr 8) and 0xFF).toByte()
        out[off + 1] = (dstPort and 0xFF).toByte()
        out[off + 2] = ((srcPort ushr 8) and 0xFF).toByte()
        out[off + 3] = (srcPort and 0xFF).toByte()
        out[off + 4] = ((udpLen ushr 8) and 0xFF).toByte()
        out[off + 5] = (udpLen and 0xFF).toByte()
        out[off + 6] = 0 // checksum = 0
        out[off + 7] = 0

        // DNS payload
        System.arraycopy(dnsPayload, 0, out, off + 8, dnsPayload.size)
        return out
    }

    /**
     * IPv4 header checksum (RFC 791): one's-complement сумма 16-битных слов
     * заголовка, результат инвертируется. Поле checksum (байты 10–11) должно
     * быть обнулено перед вызовом.
     */
    private fun writeIpv4HeaderChecksum(header: ByteArray, headerLen: Int) {
        var sum = 0L
        var i = 0
        while (i + 1 < headerLen) {
            sum += ((header[i].toInt() and 0xFF) shl 8) or (header[i + 1].toInt() and 0xFF)
            i += 2
        }
        // Складываем переносы до 16 бит.
        while ((sum shr 16) != 0L) {
            sum = (sum and 0xFFFF) + (sum shr 16)
        }
        val checksum = sum.inv().toInt() and 0xFFFF
        header[10] = ((checksum ushr 8) and 0xFF).toByte()
        header[11] = (checksum and 0xFF).toByte()
    }

    private fun readIpv4(buf: ByteBuffer, offset: Int): ByteArray {
        val out = ByteArray(4)
        buf.position(offset)
        buf.get(out)
        return out
    }

    private fun readShortBE(arr: ByteArray, offset: Int): Short {
        return (((arr[offset].toInt() and 0xFF) shl 8) or (arr[offset + 1].toInt() and 0xFF)).toShort()
    }
}
