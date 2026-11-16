package com.noono.app.vpn

import android.net.VpnService
import android.util.Log
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Форвардер DNS-запросов, которые НЕ попали в блэклист.
 *
 * Использует обычный [DatagramSocket], защищённый через [VpnService.protect],
 * чтобы исходящий трафик НЕ шёл обратно через наш туннель (иначе — бесконечная
 * петля).
 *
 * Поток:
 *  1. Получаем DNS-payload от [PacketProcessor].
 *  2. Подключаемся к upstream DNS (1.1.1.1:53).
 *  3. Отправляем запрос, ждём ответ с таймаутом (по умолчанию 3 сек).
 *  4. Возвращаем ответ — вызывающий код заворачивает его в IP+UDP и пишет в туннель.
 *
 * ВАЖНО: каждый запрос — новый сокет. Это упрощает код (не надо думать о
 * пуле сокетов и корреляции ID), но снижает производительность на тысячах
 * запросов в секунду. Для прототипа — нормально. В production — переходим
 * на пул сокетов с привязкой по transaction ID.
 */
internal class UpstreamDnsForwarder(
    private val vpnService: VpnService,
    private val upstreamHost: String = "1.1.1.1",
    private val upstreamPort: Int = 53,
    private val timeoutMs: Int = 3_000,
) {

    /**
     * Отфорвардить DNS-запрос и вернуть ответ.
     *
     * @return байты ответа или null при ошибке (вызывающий код должен
     *         синтезировать SERVFAIL).
     */
    fun forwardRequest(rawDnsPayload: ByteArray): ByteArray? {
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            // Защищаем сокет от попадания в наш же туннель — иначе петля.
            vpnService.protect(socket)

            socket.soTimeout = timeoutMs

            val upstream = InetAddress.getByName(upstreamHost)
            val out = DatagramPacket(rawDnsPayload, rawDnsPayload.size, upstream, upstreamPort)

            // DNS-ответ обычно ≤ 512 байт (UDP), но с DNSSEC и EDNS —
            // до 4096. Берём 4096 с запасом.
            val inBuf = ByteArray(4096)
            val inp = DatagramPacket(inBuf, inBuf.size)

            socket.send(out)
            socket.receive(inp)

            return inBuf.copyOf(inp.length)
        } catch (e: IOException) {
            Log.w(TAG, "DNS forward failed: ${e.message}")
            return null
        } finally {
            socket?.close()
        }
    }

    companion object {
        private const val TAG = "UpstreamDns"
    }
}
