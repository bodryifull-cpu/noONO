package com.noono.app

import android.app.Application
import com.noono.app.data.app.repository.SettingsRepository
import com.noono.app.data.app.rules.OrderRuleEngine
import com.noono.app.system.disguise.DisguiseManager
import com.noono.app.system.reminder.CheckinReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Точка входа приложения.
 *
 * @HiltAndroidApp поднимает Hilt-граф — все синглтоны (VpnController,
 * ConsentRepository, Room-база) становятся доступны через инъекцию.
 *
 * [orderRuleEngine] стартует авто-пересчёт орденов/ранга в process-scope:
 * любое событие, меняющее valour_total, приводит к идемпотентному evaluate().
 *
 * При старте процесса синхронизируем с системой два флага настроек:
 * маскировку иконки и ежедневное напоминание (AlarmManager не переживает
 * перезагрузку — расписание восстанавливаем здесь, без отдельного
 * boot-receiver: пользователь почти всегда открывает приложение раз в день).
 */
@HiltAndroidApp
class NoonoApplication : Application() {

    @Inject
    lateinit var orderRuleEngine: OrderRuleEngine

    @Inject
    lateinit var settingsRepository: SettingsRepository

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        orderRuleEngine.start(applicationScope)

        applicationScope.launch {
            runCatching {
                // Тема — до первого кадра контента (сплэш читает палитру).
                com.noono.app.system.theme.ThemeStore.applySaved(this@NoonoApplication)

                val settings = settingsRepository.get()
                DisguiseManager.setDisguised(
                    this@NoonoApplication,
                    settings.disguiseOn,
                )
                val reminder = settings.reminderTime
                if (reminder != null) {
                    CheckinReminderScheduler.schedule(this@NoonoApplication, reminder)
                } else {
                    CheckinReminderScheduler.cancel(this@NoonoApplication)
                }
                // Утренняя клятва — всегда (отдельного тумблера нет).
                CheckinReminderScheduler.scheduleMorning(this@NoonoApplication)

                // Риск-окно: восстанавливаем будильники (AlarmManager не
                // переживает перезагрузку устройства).
                if (settings.riskWindowEnabled &&
                    settings.riskWindowStartHour != null &&
                    settings.riskWindowEndHour != null
                ) {
                    com.noono.app.system.riskwindow.RiskWindowScheduler.schedule(
                        this@NoonoApplication,
                        settings.riskWindowStartHour,
                        settings.riskWindowEndHour,
                    )
                } else {
                    com.noono.app.system.riskwindow.RiskWindowScheduler.cancel(this@NoonoApplication)
                }
            }
        }
    }
}
