plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    // Kotlin 2.0+: обязателен отдельный плагин для Compose Compiler.
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization") version "2.0.21"
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

android {
    namespace = "com.noono.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.noono.app"
        minSdk = 26                // Android 8.0 — минимум для современных API
        targetSdk = 34             // Android 14
        versionCode = 1
        versionName = "0.1.0-mvp1-vpn"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // В release-версии подключить SQLCipher:
            // implementation("net.zetetic:android-database-sqlcipher:4.5.4")
            // + передавать SupportFactory с ключом из PIN в BlockerDatabase.build()
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    // Kotlin 2.0+: версия Compose Compiler приходит через plugin.compose,
    // kotlinCompilerExtensionVersion больше не нужен.

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
            )
        }
    }
}

dependencies {
    // Core
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-compose:1.9.0")

    // Compose
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")

    // Hilt (версия синхронизирована с gradle-плагином в корневом build.gradle.kts —
    // рассинхрон ломал кодогенерацию, см. problems-report)
    implementation("com.google.dagger:hilt-android:2.56")
    ksp("com.google.dagger:hilt-android-compiler:2.56")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")

    // Room
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    // SQLCipher — шифрование БД (ФАЗА 1.1). С версии 4.5.0 вызывать
    // System.loadLibrary("sqlcipher") вручную не нужно — нативная либа
    // грузится автоматически из AAR.
    // ВНИМАНИЕ: 4.5.4 — последняя версия в google()+mavenCentral()
    // (4.6.1 там не опубликована, проверено по maven-metadata.xml 2026-11-09).
    implementation("net.zetetic:android-database-sqlcipher:4.5.4")

    // DataStore
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Navigation Compose
    implementation("androidx.navigation:navigation-compose:2.8.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-savedstate:2.8.3")

    // Биометрия (BiometricPrompt — официальный AndroidX)
    implementation("androidx.biometric:biometric:1.1.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.1")

    // Тесты
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
}
