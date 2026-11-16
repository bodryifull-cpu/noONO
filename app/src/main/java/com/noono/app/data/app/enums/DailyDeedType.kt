package com.noono.app.data.app.enums

/**
 * Тип ежедневного подвига (Daily Deed).
 *
 * Каждый подвиг:
 *  - сбрасывается каждый день (см. UNIQUE(date, type) в [com.noono.app.data.app.entity.DailyDeedEntity]),
 *  - при выполнении начисляет фиксированное количество Доблести,
 *  - проверяется отдельным модулем награждения (см. README v1.0).
 *
 * Научное обоснование: маленькие ежедневные награды восстанавливают дофаминовую
 * систему вознаграждения (Volkow 2019, PMC6890985) и создают self-efficacy
 * через «маленькие победы» (Amabile & Kramer, The Progress Principle).
 */
enum class DailyDeedType(
    /** Количество Доблести за выполнение. */
    val valour: Int,
    /** Девиз / пояснение (лаконичное, рыцарское). */
    val description: String,
    /** Человекочитаемое имя для UI. */
    val displayName: String,
) {
    /** Утренняя клятва — отметить день до 12:00. (+10 Доблести) */
    MORNING_OATH(
        valour = 10,
        description = "Подъём до полудня и отметка в трекере.",
        displayName = "Утренняя клятва",
    ),

    /** Отражённый натиск — зафиксировать тягу и справиться через SOS/urge surfing. (+25) */
    REPELLED_ASSAULT(
        valour = 25,
        description = "Тяга зафиксирована, удержался через дыхание и/или SOS.",
        displayName = "Отражённый натиск",
    ),

    /** Исповедь пера — запись в дневник. (+15) */
    PEN_CONFESSION(
        valour = 15,
        description = "Записал мысли и состояние в дневник.",
        displayName = "Исповедь пера",
    ),

    /** Дозор разума — карточка срыва заполнена с тегами. (+20) */
    MIND_PATROL(
        valour = 20,
        description = "Разбор срыва по схеме ABC (Activator→Belief→Consequence).",
        displayName = "Дозор разума",
    ),

    /** Страж ночи — нет ночного срыва после 22:00. (+30) */
    NIGHT_GUARD(
        valour = 30,
        description = "Дожил до утра без срыва после 22:00.",
        displayName = "Страж ночи",
    );

    companion object {
        /** Безопасный парсер. */
        fun fromString(value: String?): DailyDeedType? =
            value?.let { runCatching { valueOf(it) }.getOrNull() }
    }
}
