package com.noono.app.data.app.enums

/**
 * Тир (уровень) рыцарского ордена.
 *
 * Прогрессия: BRONZE → SILVER → GOLD → GRAND.
 * Геральдический смысл: материал медальона. Награждение — событие, не отбирается.
 */
enum class OrderTier {
    BRONZE,
    SILVER,
    GOLD,
    GRAND;

    val displayName: String
        get() = when (this) {
            BRONZE -> "Бронза"
            SILVER -> "Серебро"
            GOLD   -> "Золото"
            GRAND  -> "Гранд"
        }

    val heraldicColor: Long // ARGB hex без альфы
        get() = when (this) {
            BRONZE -> 0xFF8C6A3F
            SILVER -> 0xFFC0C0C0
            GOLD   -> 0xFFD4AF37
            GRAND  -> 0xFF6B1F2A  // гранд — бордовый с золотом
        }

    companion object {
        fun fromString(value: String?): OrderTier? =
            value?.let { runCatching { valueOf(it) }.getOrNull() }

        /**
         * Тир по прогрессу: при каком значении прогресса какой тир.
         * Применяет пороги из [OrderType.thresholds].
         * Живёт в companion: this не используется, вызов — OrderTier.forProgress(...).
         */
        fun forProgress(orderType: OrderType, progress: Int): OrderTier {
            val t = orderType.thresholds
            return when {
                progress >= t.grand -> GRAND
                progress >= t.gold   -> GOLD
                progress >= t.silver -> SILVER
                progress >= t.bronze -> BRONZE
                else -> error("progress=$progress ниже минимального порога bronze=${t.bronze}")
            }
        }
    }
}
