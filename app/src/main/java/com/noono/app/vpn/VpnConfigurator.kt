package com.noono.app.vpn

import android.net.VpnService
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Конфигуратор VpnService.Builder.
 *
 * Принимает решение о параметрах туннеля:
 *  - виртуальный IP-адрес (10.10.10.2)
 *  - маршруты: ТОЛЬКО /32 до DNS-резолверов (DNS-only VPN, подход Blokada).
 *    Весь остальной трафик устройства идёт напрямую — блокировщик не
 *    влияет на скорость и не роняет интернет.
 *  - DNS-серверы: 1.1.1.1 и 8.8.8.8 (система направит резолв всех
 *    приложений на них, а маршруты завернут запросы в туннель)
 *  - MTU 1500 (стандарт Ethernet)
 *
 * Известное ограничение: приложения с собственным hardcoded DNS
 * (отличным от 1.1.1.1/8.8.8.8) или DNS-over-HTTPS/TLS обойдут фильтр.
 * Полное покрытие требует TCP-прокси (tun2socks) — отдельная задача.
 *
 * VpnService.Builder — это inner-класс VpnService, поэтому его конструктор
 * требует instance VpnService. Поэтому build() принимает [service] параметром.
 */
@Singleton
class VpnConfigurator @Inject constructor() {

    /**
     * Собрать [VpnService.Builder] с параметрами для нашего блокировщика.
     *
     * @param service экземпляр VpnService, через который создаётся Builder
     *                (так требует Android API: `VpnService.Builder` — inner-класс).
     */
    fun build(service: VpnService): VpnService.Builder {
        // VpnService.Builder — inner-класс VpnService, поэтому создаётся
        // ТОЛЬКО через receiver: service.Builder(). Прямой вызов
        // VpnService.Builder() НЕ компилируется.
        return service.Builder()
            .setSession(SESSION_NAME)
            .setMtu(MTU)
            // Виртуальный адрес устройства внутри туннеля.
            // 10.10.10.2/32 — стандартный выбор для single-client VPN.
            .addAddress(VPN_ADDRESS, 32)
            // ВАЖНО: маршрутизируем ТОЛЬКО пакеты к DNS-резолверам.
            // Маршрут 0.0.0.0/0 здесь убьёт весь интернет: PacketProcessor
            // умеет отвечать только на DNS (UDP/53), остальной трафик
            // проксировать нечем. Подход Blokada: DNS-only VPN.
            // Известное ограничение: приложения с hardcoded сторонним DNS
            // (не 1.1.1.1/8.8.8.8) или DoH/DoT обойдут фильтр — для полного
            // покрытия нужен TCP-прокси (отдельная задача, tun2socks).
            .addRoute(PRIMARY_DNS, 32)
            .addRoute(SECONDARY_DNS, 32)
            // DNS-серверы: задаём СВОИ — система направит на них резолв
            // всех приложений, а маршруты выше завернут эти запросы в туннель.
            .addDnsServer(PRIMARY_DNS)
            .addDnsServer(SECONDARY_DNS)
            // IPv6 не перехватываем: парсер IPv6-пакетов ещё не написан,
            // маршрут ::/0 просто уронил бы весь IPv6-трафик.
            .setBlocking(true)
    }

    companion object {
        const val SESSION_NAME = "noONO Blocker"
        const val VPN_ADDRESS = "10.10.10.2"
        const val PRIMARY_DNS = "1.1.1.1"
        const val SECONDARY_DNS = "8.8.8.8"
        const val MTU = 1500
    }
}
