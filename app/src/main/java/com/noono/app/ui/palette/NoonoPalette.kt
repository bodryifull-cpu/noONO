package com.noono.app.ui.palette

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Дизайн-токены noONO: рыцарская эстетика + сдержанность Apple.
 *
 * Принципы:
 *  - тёмный «чернильный» фон, тёплый белый текст (пергамент, а не холодный LED);
 *  - золото — акцент для главного действия и ценностей, никогда для всего подряд;
 *  - границы — hairline (почти невидимые), а не тяжёлые обводки;
 *  - типографика системная (как SF у Apple): плотный трекинг крупного текста,
 *    комфортный интерлиньяж тела.
 */
object NoonoPalette {
    // Фоны
    val Background = Color(0xFF0B0C10)
    val Surface = Color(0xFF13161C)
    val SurfaceVariant = Color(0xFF1C202A)

    // Акценты
    val Gold = Color(0xFFC9A24B)        // геральдическое золото (главное действие)
    val GoldDim = Color(0xFF8A7134)
    val Bronze = Color(0xFF8A6A45)      // вторичные кнопки
    val Burgundy = Color(0xFF7A2E3A)    // ранение, ошибки
    val DeepBlue = Color(0xFF26306E)
    val Success = Color(0xFF58B368)

    // Текст
    val Ink = Color(0xFFF5F2EA)               // основной (тёплый белый)
    val Steel = Color(0xFF9AA3B2)             // вторичный
    val SteelDim = Color(0xFF6E7686)          // третичный/подписи

    // Границы и разделители
    val Hairline = Color(0x14FFFFFF)
    val HairlineStrong = Color(0x26FFFFFF)
}

/** Типографическая шкала (системный шрифт — аналог SF на Android). */
object NoonoType {
    private val Default = FontFamily.Default

    /** Крупные числа (счётчик дней): плотный трекинг, как у Apple display size. */
    val Display = TextStyle(
        fontFamily = Default, fontWeight = FontWeight.Bold,
        fontSize = 56.sp, lineHeight = 60.sp, letterSpacing = (-1).sp,
    )
    val LargeTitle = TextStyle(
        fontFamily = Default, fontWeight = FontWeight.Bold,
        fontSize = 30.sp, lineHeight = 34.sp, letterSpacing = (-0.4).sp,
    )
    val Title = TextStyle(
        fontFamily = Default, fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp, lineHeight = 25.sp, letterSpacing = (-0.2).sp,
    )
    val Headline = TextStyle(
        fontFamily = Default, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 21.sp, letterSpacing = (-0.1).sp,
    )
    val Body = TextStyle(
        fontFamily = Default, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 21.sp, letterSpacing = 0.1.sp,
    )
    val Callout = TextStyle(
        fontFamily = Default, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.1.sp,
    )
    val Caption = TextStyle(
        fontFamily = Default, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp,
    )
    val Caption2 = TextStyle(
        fontFamily = Default, fontWeight = FontWeight.Normal,
        fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.2.sp,
    )
    val Mono = TextStyle(
        fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.sp,
    )
}

/** Отступы и скругления — единая сетка. */
object NoonoDimens {
    val ScreenPadding = 20.dp
    val CardPadding = 16.dp
    val SectionSpacing = 12.dp

    val CardRadius = 16.dp
    val ControlRadius = 12.dp
    val ChipRadius = 10.dp

    val ButtonHeight = 52.dp
}
