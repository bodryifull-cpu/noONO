package com.noono.app.data.app.enums

/**
 * Тип рыцарского ордена.
 *
 * Ордена ПОСТОЯННЫЕ и кумулятивные. НЕ сбрасываются при срыве
 * (анти-стыд принцип: «срыв — это ранение в бою, а не позор»).
 *
 * Прогрессия по тирам: BRONZE → SILVER → GOLD → GRAND.
 * Каждый тир требует своего количества «срабатываний» (см. [thresholds]).
 *
 * Источник девизов: рыцарско-латинская традиция + перевод.
 */
enum class OrderType(
    /** Человекочитаемое имя для UI. */
    val displayName: String,
    /** Девиз латиницей. */
    val motto: String,
    /** Перевод девиза. */
    val mottoRu: String,
    /** Геральдический символ (эмодзи или иконка). */
    val symbol: String,
    /** Пороги по тирам: бронза / серебро / золото / гранд. */
    val thresholds: OrderThresholds,
) {
    /** Орден Железной Воли — отразил тягу N раз. (3 / 10 / 30 / 100) */
    IRON_WILL(
        displayName = "Орден Железной Воли",
        motto = "Voluntas ferrea",
        mottoRu = "Железная воля",
        symbol = "🗡",
        thresholds = OrderThresholds(bronze = 3, silver = 10, gold = 30, grand = 100),
    ),

    /** Орден Ночного Дозора — 7 / 14 / 30 дней без ночных срывов подряд. */
    NIGHT_WATCH(
        displayName = "Орден Ночного Дозора",
        motto = "Vigil nox",
        mottoRu = "Ночной дозор",
        symbol = "🌙",
        thresholds = OrderThresholds(bronze = 7, silver = 14, gold = 30, grand = 60),
    ),

    /** Орден Хроникёра — 10 / 30 / 100 записей дневника. */
    CHRONICLER(
        displayName = "Орден Хроникёра",
        motto = "Memoria aeterna",
        mottoRu = "Вечная память",
        symbol = "📖",
        thresholds = OrderThresholds(bronze = 10, silver = 30, gold = 100, grand = 365),
    ),

    /** Орден Стойкости — стрик 7 / 30 / 90 / 365 дней. */
    STEADFASTNESS(
        displayName = "Орден Стойкости",
        motto = "Constans in arduis",
        mottoRu = "Стоек в трудностях",
        symbol = "🔥",
        thresholds = OrderThresholds(bronze = 7, silver = 30, gold = 90, grand = 365),
    ),

    /** Орден Восставшего — вернулся после срыва и провёл 7 чистых дней. */
    REVIVED(
        displayName = "Орден Восставшего",
        motto = "Cadit sed non cedit",
        mottoRu = "Падает, но не сдаётся",
        symbol = "🦅",
        // Особый орден: выдаётся ОДНОКРАТНО, но с тирами по числу возвратов.
        thresholds = OrderThresholds(bronze = 1, silver = 3, gold = 7, grand = 12),
    ),

    /** Гранд-мастер Ордена — 365 суммарных чистых дней. */
    GRAND_MASTER(
        displayName = "Гранд-мастер Ордена",
        motto = "Magister totius exercitus",
        mottoRu = "Мастер всего воинства",
        symbol = "👑",
        thresholds = OrderThresholds(bronze = 100, silver = 200, gold = 300, grand = 365),
    );

    companion object {
        fun fromString(value: String?): OrderType? =
            value?.let { runCatching { valueOf(it) }.getOrNull() }
    }
}

/** Пороги начисления тира для ордена. Все значения включают нижнюю границу. */
data class OrderThresholds(
    val bronze: Int,
    val silver: Int,
    val gold: Int,
    val grand: Int,
)
