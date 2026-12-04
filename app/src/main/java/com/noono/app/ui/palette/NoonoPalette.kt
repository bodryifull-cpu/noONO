package com.noono.app.ui.palette

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Цветовой набор темы. Два экземпляра: [NoonoDarkColors] и [NoonoLightColors].
 */
data class NoonoColors(
    val background: Color,
    val surface: Color,
    val surfaceMetalTop: Color,
    val surfaceVariant: Color,
    val gold: Color,
    val goldDim: Color,
    val bronze: Color,
    val burgundy: Color,
    val deepBlue: Color,
    val success: Color,
    val ink: Color,
    val steel: Color,
    val steelDim: Color,
    val edgeHighlight: Color,
    val hairline: Color,
    val hairlineStrong: Color,
)

/** Тёмная «боевая сталь» — тема по умолчанию. */
val NoonoDarkColors = NoonoColors(
    background = Color(0xFF090A0C),
    surface = Color(0xFF14171C),
    surfaceMetalTop = Color(0xFF1E232B),
    surfaceVariant = Color(0xFF1B1F26),
    gold = Color(0xFFC2A24F),
    goldDim = Color(0xFF7E6A38),
    bronze = Color(0xFF7D6248),
    burgundy = Color(0xFF6E2A33),
    deepBlue = Color(0xFF2E3A49),
    success = Color(0xFF5FA271),
    ink = Color(0xFFE8E6DF),
    steel = Color(0xFFA8B0BC),
    steelDim = Color(0xFF5E6673),
    edgeHighlight = Color(0x2EFFFFFF),
    hairline = Color(0x12FFFFFF),
    hairlineStrong = Color(0x24FFFFFF),
)

/** Светлая «сталь на пергаменте»: тот же гербовый характер, дневной свет. */
val NoonoLightColors = NoonoColors(
    background = Color(0xFFF2F0E9),
    surface = Color(0xFFFBFAF5),
    surfaceMetalTop = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE7E4DA),
    gold = Color(0xFF8A6D2F),
    goldDim = Color(0xFFAE9A62),
    bronze = Color(0xFF7D6248),
    burgundy = Color(0xFF8A2F3B),
    deepBlue = Color(0xFF3A4A66),
    success = Color(0xFF3E7A4E),
    ink = Color(0xFF1D1F26),
    steel = Color(0xFF4E5666),
    steelDim = Color(0xFF7C8494),
    edgeHighlight = Color(0x80FFFFFF),
    hairline = Color(0x14000000),
    hairlineStrong = Color(0x29000000),
)

/**
 * Палитра приложения — переключаемая (тёмная/светлая).
 *
 * Все обращения (`NoonoPalette.Background` и т.д.) — геттеры, читающие
 * [current] (snapshot-состояние): при смене темы перекомпоновываются
 * все экраны, код вызовов не меняется.
 */
object NoonoPalette {

    var current: NoonoColors by mutableStateOf(NoonoDarkColors)
        private set

    val isLight: Boolean get() = current === NoonoLightColors

    /** Применить тему. Вызывается из MainActivity по настройке. */
    fun setLight(light: Boolean) {
        current = if (light) NoonoLightColors else NoonoDarkColors
    }

    // Фоны: сажа → кованое железо (тёмная) / пергамент (светлая)
    val Background get() = current.background
    val Surface get() = current.surface
    val SurfaceMetalTop get() = current.surfaceMetalTop
    val SurfaceVariant get() = current.surfaceVariant

    // Акценты
    val Gold get() = current.gold
    val GoldDim get() = current.goldDim
    val Bronze get() = current.bronze
    val Burgundy get() = current.burgundy
    val DeepBlue get() = current.deepBlue
    val Success get() = current.success

    // Текст
    val Ink get() = current.ink
    val Steel get() = current.steel
    val SteelDim get() = current.steelDim

    // Кромки: свет на металле и границы
    val EdgeHighlight get() = current.edgeHighlight
    val Hairline get() = current.hairline
    val HairlineStrong get() = current.hairlineStrong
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
