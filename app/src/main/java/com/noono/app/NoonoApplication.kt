package com.noono.app

import android.app.Application
import com.noono.app.data.app.rules.OrderRuleEngine
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Точка входа приложения.
 *
 * @HiltAndroidApp поднимает Hilt-граф — все синглтоны (VpnController,
 * ConsentRepository, Room-база) становятся доступны через инъекцию.
 *
 * [orderRuleEngine] стартует авто-пересчёт орденов/ранга в process-scope:
 * любое событие, меняющее valour_total, приводит к идемпотентному evaluate().
 */
@HiltAndroidApp
class NoonoApplication : Application() {

    @Inject
    lateinit var orderRuleEngine: OrderRuleEngine

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        orderRuleEngine.start(applicationScope)
    }
}
