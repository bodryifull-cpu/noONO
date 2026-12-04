package com.noono.app.system.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.noono.app.ui.palette.NoonoPalette
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "noono_theme")

/**
 * Хранилище выбора темы (тёмная/светлая). DataStore, а не Room:
 * тема нужна ДО открытия зашифрованной базы (сплэш, экран блокировки).
 */
object ThemeStore {

    private val KEY_LIGHT = booleanPreferencesKey("light_theme")

    fun isLightFlow(context: Context): Flow<Boolean> =
        context.themeDataStore.data.map { it[KEY_LIGHT] ?: false }

    suspend fun isLight(context: Context): Boolean =
        isLightFlow(context).first()

    suspend fun setLight(context: Context, light: Boolean) {
        context.themeDataStore.edit { it[KEY_LIGHT] = light }
        // Применяем сразу — геттеры NoonoPalette перечитают состояние,
        // Compose перекомпонует экраны.
        NoonoPalette.setLight(light)
    }

    /** Применить сохранённую тему (при старте приложения). */
    suspend fun applySaved(context: Context) {
        NoonoPalette.setLight(isLight(context))
    }
}
