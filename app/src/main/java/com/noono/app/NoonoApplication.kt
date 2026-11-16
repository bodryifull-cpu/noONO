package com.noono.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Точка входа приложения.
 *
 * @HiltAndroidApp поднимает Hilt-граф — все синглтоны (VpnController,
 * ConsentRepository, Room-база) становятся доступны через инъекцию.
 */
@HiltAndroidApp
class NoonoApplication : Application()
