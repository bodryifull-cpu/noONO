package com.noono.app.vpn.dns

/**
 * Минимальные модели DNS-пакета, необходимые блокировщику.
 *
 * Полная грамматика DNS по RFC 1035 §4.1 выглядит так:
 *
 *   +---------------------+
 *   |        Header       |  12 байт
 *   +---------------------+
 *   |       Question      |  переменная длина
 *   +---------------------+
 *   |        Answer       |  переменная длина (Ns, Ar — опущено для нашего use-case)
 *   +---------------------+
 *
 * Нас интересует ТОЛЬКО Question: нам нужно достать QNAME (запрашиваемый домен)
 * и QTYPE (A=1, AAAA=28), чтобы решить — блокировать или нет.
 *
 * Ответ мы конструируем сами (NXDOMAIN), поэтому Answer-секция нам не нужна.
 */
data class DnsHeader(
    val id: Int,            // 16 бит — ID запроса (нужен для корреляции с ответом)
    val flags: Int,         // 16 бит — флаги (нам интересен бит QR: 0=query, 1=response)
    val qdCount: Int,       // 16 бит — кол-во вопросов (обычно 1)
) {
    /** True, если это запрос от клиента. */
    val isQuery: Boolean get() = (flags and QR_MASK) == 0

    companion object {
        const val QR_MASK = 0x8000
        const val SIZE_BYTES = 12
    }
}

data class DnsQuestion(
    /** Домен в нормальной форме: «example.com». Уже развёрнут из DNS-wire-format. */
    val qName: String,
    /** Тип запроса: 1 = A, 28 = AAAA, 5 = CNAME и т.д. */
    val qType: Int,
    /** Класс: 1 = IN (Internet). Обычно всегда 1. */
    val qClass: Int,
)

data class DnsMessage(
    val header: DnsHeader,
    val question: DnsQuestion?,
    /** Полная длина запроса в байтах (для корреляции с udp-пакетом). */
    val totalLength: Int,
)
