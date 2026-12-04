package com.noono.app.vpn.dns

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Низкоуровневый кодек DNS-пакетов.
 *
 * Назначение:
 *  1. [parse] — достать из сырого UDP-payload (от клиента к 53 порту) ID,
 *     QNAME и QTYPE. Возвращает null для пакетов, которые не DNS (например,
 *     DoH, mDNS, ответы, мусор) — на них мы не реагируем.
 *  2. [buildNxDomainResponse] — собрать ответ с RCODE=3 (NXDOMAIN), который
 *     клиент воспримет как «такого домена не существует». Никаких IP в ответе
 *     нет, поэтому реальное соединение не откроется.
 *
 * Все операции с ByteBuffer идут в BIG_ENDIAN — это сетевой порядок байт
 * (network byte order), он же обязателен для DNS (RFC 1035 §2.3.2).
 *
 * Безопасность:
 *  - Парсер устойчив к битым/обрезанным пакетам: возвращает null вместо throw.
 *  - Цикл чтения QNAME имеет защиту от циклических ссылок (compression pointer
 *    может закольцевать). У нас указатели НЕ используются (только корневой
 *    парсинг), но защита всё равно стоит — DoS-устойчивость.
 */
object DnsPacketCodec {

    /** Максимальная длина QNAME в wire-format. Защита от враждебных пакетов. */
    private const val MAX_QNAME_WIRE_LENGTH = 255

    /** Максимальная «глубина» цикла чтения меток (защита от циклов). */
    private const val MAX_LABEL_HOPS = 128

    /** Попытка распарсить DNS-пакет. Возвращает null для не-DNS / битых пакетов. */
    fun parse(payload: ByteArray, offset: Int = 0, length: Int = payload.size - offset): DnsMessage? {
        if (length < DnsHeader.SIZE_BYTES) return null

        val buf = ByteBuffer.wrap(payload, offset, length).order(ByteOrder.BIG_ENDIAN)

        // --- Header (12 байт) -------------------------------------------------
        val id = buf.short.toInt() and 0xFFFF
        val flags = buf.short.toInt() and 0xFFFF
        val qdCount = buf.short.toInt() and 0xFFFF
        // Skip ANCOUNT, NSCOUNT, ARCOUNT — нам не нужны для фильтрации.
        buf.position(buf.position() + 6)

        // Нас интересуют только стандартные DNS-запросы (QR=0, OPCODE=0).
        // Браузеры иногда шлют дополнительные коды; для нашего use-case
        // это не имеет значения, но мы фильтруем мусор.
        val header = DnsHeader(id = id, flags = flags, qdCount = qdCount)
        if (header.isQuery.not() && qdCount == 0) return null

        // --- Question ---------------------------------------------------------
        // Берём первый вопрос. По RFC в одном пакете может быть несколько,
        // но на практике (Chrome, Firefox, OkHttp) — всегда ровно один.
        val question = parseFirstQuestion(buf) ?: return null

        return DnsMessage(
            header = header,
            question = question,
            totalLength = length,
        )
    }

    /** Достать QNAME и QTYPE из Question-секции. */
    private fun parseFirstQuestion(buf: ByteBuffer): DnsQuestion? {
        val qName = readQName(buf) ?: return null
        if (buf.remaining() < 4) return null // QTYPE (2) + QCLASS (2)
        val qType = buf.short.toInt() and 0xFFFF
        val qClass = buf.short.toInt() and 0xFFFF
        return DnsQuestion(qName = qName, qType = qType, qClass = qClass)
    }

    /**
     * Прочитать домен из DNS-wire-format.
     *
     * Формат меток:
     *   - Один байт длины (0..63) + ASCII-байты метки
     *   - Байт длины = 0 → конец имени
     *   - Старшие два бита длины = 11 → compression pointer (нам не нужен,
     *     потому что мы только читаем запросы и compression используется
     *     почти исключительно в ответах).
     *
     * Пример: «example.com» → \x07example\x03com\x00
     */
    private fun readQName(buf: ByteBuffer): String? {
        val sb = StringBuilder(64)
        var hops = 0
        var totalRead = 0
        var ended = false

        while (buf.hasRemaining()) {
            if (++hops > MAX_LABEL_HOPS) return null // защита от DoS
            val lenByte = buf.get().toInt() and 0xFF

            // Compression pointer: верхние 2 бита = 11
            if ((lenByte and 0xC0) == 0xC0) {
                // Не используем в нашем use-case (мы только в запросах),
                // но должны корректно «съесть» оба байта, чтобы не сломать
                // смещение для следующих читателей (если бы они были).
                if (!buf.hasRemaining()) return null
                buf.get() // второй байт pointer'а — игнорируем
                return null // compression в запросах = аномалия, не парсим
            }

            if (lenByte == 0) {
                ended = true
                break
            }

            // Длина метки: младшие 6 бит, но не более 63
            val labelLen = lenByte and 0x3F
            if (labelLen > buf.remaining()) return null

            totalRead += 1 + labelLen
            if (totalRead > MAX_QNAME_WIRE_LENGTH) return null

            repeat(labelLen) {
                sb.append(buf.get().toInt().toChar())
            }
            sb.append('.')
        }

        if (!ended) return null
        // Убираем финальную точку: «example.com.» → «example.com»
        if (sb.isNotEmpty() && sb.last() == '.') sb.deleteCharAt(sb.length - 1)
        return sb.toString().lowercase()
    }

    /**
     * Собрать ответ NXDOMAIN на запрос [query].
     *
     * Структура ответа:
     *   Header (12 байт):
     *     ID        = ID запроса (важно! клиент матчит ответ по ID)
     *     FLAGS     = QR=1 (ответ), RD=1 (recursion desired, как в запросе),
     *                 RA=1, RCODE=3 (NXDOMAIN)
     *     QDCOUNT   = 1 (один вопрос — эхо)
     *     ANCOUNT/NSCOUNT/ARCOUNT = 0
     *
     *   Question:
     *     QNAME + QTYPE + QCLASS — точная копия вопроса из запроса.
     *
     *   Answer: пусто.
     */
    fun buildNxDomainResponse(query: DnsMessage): ByteArray {
        val qName = query.question?.qName ?: return EMPTY
        val qType = query.question.qType
        val qClass = query.question.qClass

        val buf = ByteBuffer.allocate(MAX_RESPONSE_SIZE).order(ByteOrder.BIG_ENDIAN)

        // --- Header -----------------------------------------------------------
        buf.putShort(query.header.id.toShort())                           // ID
        buf.putShort(buildFlags().toShort())                              // FLAGS
        buf.putShort(1.toShort())                                         // QDCOUNT
        buf.putShort(0.toShort())                                         // ANCOUNT
        buf.putShort(0.toShort())                                         // NSCOUNT
        buf.putShort(0.toShort())                                         // ARCOUNT

        // --- Question (эхо) --------------------------------------------------
        writeQName(buf, qName)
        buf.putShort(qType.toShort())
        buf.putShort(qClass.toShort())

        // --- Answer пуст -----------------------------------------------------

        val out = ByteArray(buf.position())
        System.arraycopy(buf.array(), 0, out, 0, out.size)
        return out
    }

    /**
     * Собрать пустой ответ с ошибкой (например, при битом пакете).
     * Минимальный валидный DNS-ответ без Question.
     */
    fun buildFormatErrorResponse(originalId: Int): ByteArray {
        val buf = ByteBuffer.allocate(DnsHeader.SIZE_BYTES).order(ByteOrder.BIG_ENDIAN)
        buf.putShort(originalId.toShort())
        buf.putShort(buildFlags(rcode = 1).toShort()) // RCODE=1 = Format Error
        buf.putShort(0)
        buf.putShort(0)
        buf.putShort(0)
        buf.putShort(0)
        return buf.array()
    }

    /**
     * Собрать SERVFAIL-ответ (RCODE=2) на запрос [query] — отдаётся, когда
     * upstream-резолвер не ответил. Эхо вопроса сохраняется, чтобы клиент
     * смог сматчить ответ и быстро показать ошибку вместо таймаута.
     */
    fun buildServFailResponse(query: DnsMessage): ByteArray {
        val buf = ByteBuffer.allocate(MAX_RESPONSE_SIZE).order(ByteOrder.BIG_ENDIAN)
        buf.putShort(query.header.id.toShort())
        buf.putShort(buildFlags(rcode = SERVFAIL_RCODE).toShort())
        val question = query.question
        buf.putShort((if (question != null) 1 else 0).toShort())
        buf.putShort(0)
        buf.putShort(0)
        buf.putShort(0)
        if (question != null) {
            writeQName(buf, question.qName)
            buf.putShort(question.qType.toShort())
            buf.putShort(question.qClass.toShort())
        }
        val out = ByteArray(buf.position())
        System.arraycopy(buf.array(), 0, out, 0, out.size)
        return out
    }

    private fun buildFlags(rcode: Int = NXDOMAIN_RCODE): Int {
        // Битовые поля FLAGS:
        //   QR (1)   = 1 (это ответ)
        //   OPCODE(4) = 0 (standard query)
        //   AA (1)   = 0
        //   TC (1)   = 0
        //   RD (1)   = 1 (recursion desired)
        //   RA (1)   = 1 (recursion available)
        //   Z (3)    = 0
        //   RCODE(4) = rcode (3 = NXDOMAIN)
        return 0x8180 or (rcode and 0x0F)
    }

    private fun writeQName(buf: ByteBuffer, domain: String) {
        for (label in domain.split('.')) {
            if (label.isEmpty()) continue
            buf.put(label.length.toByte())
            for (ch in label) buf.put(ch.code.toByte())
        }
        buf.put(0) // терминатор
    }

    private const val NXDOMAIN_RCODE = 3
    private const val SERVFAIL_RCODE = 2
    private const val MAX_RESPONSE_SIZE = 512 // typical max UDP DNS payload
    private val EMPTY = ByteArray(0)
}
