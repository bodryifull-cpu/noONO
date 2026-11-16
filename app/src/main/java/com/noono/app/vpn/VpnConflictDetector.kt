package com.noono.app.vpn

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Детектор конфликта с другими VPN.
 *
 * Подход:
 *  - На Android система не даёт одновременно работать двум VpnService.
 *    Когда мы пытаемся поднять свой, ОС покажет диалог «отключить текущий VPN».
 *  - Но мы хотим ДО диалога определить, есть ли активный VPN, и:
 *    а) объяснить пользователю, что произойдёт;
 *    б) дать выбор «использовать только в риск-часы» (позже, MVP-2).
 *
 * Источник правды: [ConnectivityManager.getAllNetworks] + [NetworkCapabilities.TRANSPORT_VPN]
 * + NetworkCapabilities.hasTransport(NET_CAPABILITY_NOT_VPN) — нет, проще: у VPN-сети
 * НЕТ capability INTERNET в чистом виде, но у неё есть OWNER_PACKAGE_NAME == vpn-pkg.
 * Самый надёжный признак — `getUnderlyingNetworks()` и `LinkProperties`,
 * но для прототипа достаточно эвристики: есть сеть с [NetworkCapabilities.TRANSPORT_VPN]
 * и при этом transport != cellular && != wifi.
 *
 * Приватность: никаких external обращений, всё локально.
 */
@Singleton
class VpnConflictDetector @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /**
     * Возвращает имя пакета активного VPN, отличного от нашего.
     * Возвращает null, если конфликта нет или не удалось определить.
     */
    fun findConflictingVpnPackage(): String? {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return null

        // Защита от SecurityException — ConnectivityManager.getAllNetworks()
        // требует ACCESS_NETWORK_STATE. Если разрешение вдруг не дано
        // (например, при partial install через adb), не падаем, а считаем
        // что конфликта нет — пользователь увидит обычное поведение.
        val networks: Array<Network> = try {
            @Suppress("DEPRECATION")
            cm.allNetworks
        } catch (e: SecurityException) {
            Log.w(TAG, "No ACCESS_NETWORK_STATE — cannot detect VPN conflict", e)
            return null
        }

        for (network in networks) {
            val caps = try { cm.getNetworkCapabilities(network) } catch (e: SecurityException) {
                Log.w(TAG, "getNetworkCapabilities denied", e)
                continue
            } ?: continue
            if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue

            // На Android 10+ есть прямая информация об owner пакета VPN.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val ownerUid = caps.ownerUid
                // Сопоставляем UID → package через PackageManager.
                val pm = context.packageManager
                val packages = pm.getPackagesForUid(ownerUid) ?: continue
                for (pkg in packages) {
                    if (pkg != context.packageName) {
                        return pkg
                    }
                }
            }
        }
        return null
    }

    /** True, если есть активный чужой VPN. */
    fun hasActiveForeignVpn(): Boolean = findConflictingVpnPackage() != null

    /**
     * Вспомогательный запрос для подписки на изменения сетей.
     * Используется в UI: показать предупреждение «VPN отключится», когда
     * пользовательский VPN выключается извне.
     */
    fun registerVpnStateCallback(callback: (active: Boolean) -> Unit): AutoCloseable {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return AutoCloseable { /* noop */ }

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
            .build()

        val listener = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = callback(true)
            override fun onLost(network: Network) {
                callback(!hasActiveForeignVpn())
            }
        }
        cm.registerNetworkCallback(request, listener)
        return AutoCloseable { runCatching { cm.unregisterNetworkCallback(listener) } }
    }

    companion object {
        private const val TAG = "VpnConflictDetector"
    }
}
