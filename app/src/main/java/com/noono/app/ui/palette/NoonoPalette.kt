package com.noono.app.ui.palette

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Дизайн-токены noONO: боевая сталь + гравировка.
 *
 * Референс — концепт-арт рыцарей: сажа и кованое железо, холодный графит,
 * металл читается вертикальным градиентом и тонкой кромкой сверху
 * (свет ложится на кромку лат). Единственный тёплый акцент — гербовое
 * золото/угли, используется дозированно. Заголовки — с засечками,
 * как высечка на доспехе; тело — гуманистический гротеск для читаемости.
 */
object NoonoPalette {
    // Фоны: сажа → кованое железо
    val Background = Color(0xFF090A0C)
    val Surface = Color(0xFF14171C)           // база карточек (низ градиента)
    val SurfaceMetalTop = Color(0xFF1E232B)   // верх градиента «металла»
    val SurfaceVariant = Color(0xFF1B1F26)

    // Акценты
    val Gold = Color(0xFFC2A24F)        // гербовое золото (главное действие)
    val GoldDim = Color(0xFF7E6A38)
    val Bronze = Color(0xFF7D6248)      // вторичные кнопки
    val Burgundy = Color(0xFF6E2A33)    // ранение, угли
    val DeepBlue = Color(0xFF2E3A49)    // холодная сталь в тени
    val Success = Color(0xFF5FA271)

    // Текст
    val Ink = Color(0xFFE8E6DF)               // высечка на латах (тёплый белый)
    val Steel = Color(0xFFA8B0BC)             // полированная сталь
    val SteelDim = Color(0xFF5E6673)          // сталь в тени

    // Кромки: свет на металле и границы
    val EdgeHighlight = Color(0x2EFFFFFF)
    val Hairline = Color(0x12FFFFFF)
    val HairlineStrong = Color(0x24FFFFFF)
}

/** Типографика: заголовки — с засечками (гравировка на латах), тело — гротеск. */
object NoonoType {
    private val Default = FontFamily.Default
    private val Engraved = FontFamily.Serif // высечка: крупные заголовки и числа

    /** Крупные числа (счётчик дней): плотный трекинг, как у Apple display size. */
    val Display = TextStyle(
        fontFamily = Engraved, fontWeight = FontWeight.Bold,
        fontSize = 56.sp, lineHeight = 60.sp, letterSpacing = (-1).sp,
    )
    val LargeTitle = TextStyle(
        fontFamily = Engraved, fontWeight = FontWeight.Bold,
        fontSize = 28.sp, lineHeight = 33.sp, letterSpacing = (-0.3).sp,
    )
    val Title = TextStyle(
        fontFamily = Engraved, fontWeight = FontWeight.Bold,
        fontSize = 20.sp, lineHeight = 25.sp, letterSpacing = 0.sp,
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
        fontFamily = Default, fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp,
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
