package com.noono.app.data.app.enums

/**
 * Ранг рыцаря.
 *
 * Зависит от НАКОПЛЕННОЙ Доблести (никогда не обнуляется).
 * Повышение ранга — событие, а не наказание: срыв не понижает ранг.
 *
 * Прогрессия: Новобранец → Оруженосец → Рыцарь → Командор → Гранд-мастер.
 */
enum class KnightRank(
    /** Минимальная накопленная Доблесть для достижения ранга. */
    val minValour: Int,
    /** Девиз латиницей. */
    val motto: String,
    /** Человекочитаемое имя (русский, рыцарский стиль). */
    val displayName: String,
    /** Геральдический символ. */
    val symbol: String,
) {
    NEWCOMER(
        minValour = 0,
        motto = "Initium viae",
        displayName = "Новобранец",
        symbol = "🪶",
    ),
    SQUIRE(
        minValour = 500,
        motto = "Discere et servire",
        displayName = "Оруженосец",
        symbol = "⚔️",
    ),
    KNIGHT(
        minValour = 2_000,
        motto = "Fortitudo et honor",
        displayName = "Рыцарь",
        symbol = "🛡",
    ),
    COMMANDER(
        minValour = 5_000,
        motto = "Imperium et iustitia",
        displayName = "Командор",
        symbol = "🏰",
    ),
    GRAND_MASTER(
        minValour = 15_000,
        motto = "Magister militum",
        displayName = "Гранд-мастер",
        symbol = "👑",
    );

    /**
     * Следующий ранг после текущего, или null, если текущий — максимальный.
     */
    val next: KnightRank?
        get() = when (this) {
            NEWCOMER     -> SQUIRE
            SQUIRE       -> KNIGHT
            KNIGHT       -> COMMANDER
            COMMANDER    -> GRAND_MASTER
            GRAND_MASTER -> null
        }

    /**
     * Определить ранг по накопленной Доблести. Возвращает наибольший ранг,
     * чей minValour <= totalValour.
     */
    companion object {
        fun forValour(totalValour: Int): KnightRank =
            values()
                .sortedByDescending { it.minValour }
                .firstOrNull { totalValour >= it.minValour }
                ?: NEWCOMER // отрицательные/аномальные значения → стартовый ранг

        fun fromString(value: String?): KnightRank? =
            value?.let { runCatching { valueOf(it) }.getOrNull() }
    }
}
