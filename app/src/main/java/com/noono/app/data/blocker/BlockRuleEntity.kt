package com.noono.app.data.blocker

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Правило блокировки. Домен хранится в нижнем регистре, без точек на концах.
 *
 * kind:
 *  - EXACT    — точное совпадение домена (example.com)
 *  - WILDCARD — блокирует домен и все его поддомены (*.example.com)
 *  - ALLOW    — исключение из блокировки (whitelist), например github.com
 *
 * source:
 *  - ASSET    — пришло из встроенного списка (assets/blacklist_adult.txt)
 *  - USER     — добавил пользователь вручную
 *  - DEFAULT  — захардкоженное системное правило
 *
 * ВАЖНО: эта таблица в чистом виде не отправляется никуда. В Privacy-First
 * режиме мы даже не логируем имена доменов на внешние ресурсы.
 */
@Entity(tableName = "block_rules")
data class BlockRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** Домен: «example.com» или «*.example.com». */
    @ColumnInfo(name = "domain")
    val domain: String,

    @ColumnInfo(name = "kind")
    val kind: Kind,

    @ColumnInfo(name = "source")
    val source: Source,

    /** Время добавления (epoch millis). Полезно для UX «добавлено 3 дня назад». */
    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    /** Мягкое удаление — пользователь может скрыть системные правила, не теряя их. */
    @ColumnInfo(name = "enabled")
    val enabled: Boolean = true,
) {
    enum class Kind { EXACT, WILDCARD, ALLOW }
    enum class Source { ASSET, USER, DEFAULT, REMOTE }
}
