# noONO ProGuard / R8 правила.
# Базовая конфигурация для release-сборки.

# Hilt сгенерированные классы — оставляем имена для рефлексии.
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.internal.lifecycle.RetainedLifecycleImpl
-keep class **_HiltModules$* { *; }

# Room — оставляем сгенерированные реализации DAO.
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Compose — стандартный набор.
-dontwarn androidx.compose.**

# VpnService / ParcelFileDescriptor — обфускация ломает JNI, держим имена.
-keep class android.net.VpnService { *; }
-keep class android.os.ParcelFileDescriptor { *; }

# Kotlinx serialization (если добавим позже для JSON-экспорта).
-keepclassmembers class kotlinx.serialization.json.** { *; }
