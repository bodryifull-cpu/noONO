package com.noono.app.system.disguise

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Маскировка иконки: переключение activity-alias'ов лаунчера.
 *
 * Схема: MainActivity без LAUNCHER-фильтра (всегда работает), два алиаса —
 * [ALIAS_DEFAULT] («noONO», стальной щит) и [ALIAS_DISGUISE] («Заметки»,
 блокнот). Включён ровно один. Состояние хранится в настройках (SettingsEntity.disguiseOn),
 здесь — только синхронизация с PackageManager.
 *
 * Безопасность: state нужен однозначно — при любом несовпадении флагов
 * выставляем оба алиаса в противоположные состояния (один всегда остаётся
 * включённым — приложение не остаётся без иконки).
 */
object DisguiseManager {

    private const val ALIAS_DEFAULT = ".AliasDefault"
    private const val ALIAS_DISGUISE = ".AliasDisguise"

    /** Включена ли маскировка сейчас (по факту, не по настройкам). */
    fun isDisguised(context: Context): Boolean {
        val pm = context.packageManager
        val disguise = pm.getComponentEnabledSetting(component(context, ALIAS_DISGUISE))
        return disguise == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }

    /**
     * Применить состояние маскировки. Идемпотентно; лаунчер не убиваем
     * (DONT_KILL_APP — система сама перечитает ярлык).
     */
    fun setDisguised(context: Context, disguised: Boolean) {
        val pm = context.packageManager
        setState(pm, context, ALIAS_DEFAULT, enabled = !disguised)
        setState(pm, context, ALIAS_DISGUISE, enabled = disguised)
    }

    private fun setState(
        pm: PackageManager,
        context: Context,
        alias: String,
        enabled: Boolean,
    ) {
        val component = component(context, alias)
        val current = pm.getComponentEnabledSetting(component)
        val target = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        if (current != target) {
            pm.setComponentEnabledSetting(
                component,
                target,
                PackageManager.DONT_KILL_APP,
            )
        }
    }

    private fun component(context: Context, alias: String): ComponentName =
        ComponentName(context.packageName, context.packageName + alias)
}
