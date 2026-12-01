package app.uroboe

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * アート方針（docs/ART_DIRECTION.md）の色。全テキストで WCAG AA 4.5:1 以上を確保する。
 * v0.8.1：パレットを「ゆうぐれ」（夕方の空・紫）に変更（本人が案ボード D を選択）。
 * 旧ピンク系の名前（Pink/PinkBg）は役割名（Accent/AccentBg）へ改名した。
 */
object Palette {
    val Paper = Color(0xFFF5F2FA)
    val Ink = Color(0xFF2C2733)
    val InkSoft = Color(0xFF5F5670)
    val Line = Color(0xFFDDD3EC)
    val CardWhite = Color(0xFFFFFFFF)
    val SomedayCard = Color(0xFFEFEAF7)
    /** 強い色（唯一）。対紙 6.7:1 / 対 AccentBg 5.6:1 / 白文字を載せて 7.4:1。 */
    val Accent = Color(0xFF6A3FA0)
    val AccentBg = Color(0xFFE6DCF5)
    /** 落ち着いた濃い橙（対白 5.5:1 / 対紙色 5.2:1 / 対 OrangeBg 4.9:1）。赤は使わない。警告の意味色はパレット変更でも据え置く。 */
    val Orange = Color(0xFFB83B00)
    val OrangeBg = Color(0xFFFFF0E3)
    /** M3 の outline 用の中間トーン（紙色とのコントラスト約3.4:1）。 */
    val Outline = Color(0xFF7D7290)
}

/**
 * v0.6.0：Material Design 3 のテーマ正本。
 * ブランド色（Palette）を M3 の色の役割（colorScheme）へ割り当て、
 * 文字階層（Typography）と形（Shapes）も M3 のスケールで統一する。
 * error 役割にはブランド方針（赤は使わない）に沿って濃い橙を当てる。
 * 画面側は原則として MaterialTheme の役割経由で色・文字・形を引く。
 */
private val UroboeTypography = Typography(
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 32.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 27.sp),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp),
    titleSmall = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp, letterSpacing = 0.8.sp),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp),
    labelMedium = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Bold, lineHeight = 16.sp),
)

@Composable
fun UroboeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Palette.Accent,
            onPrimary = Color.White,
            primaryContainer = Palette.AccentBg,
            onPrimaryContainer = Palette.Accent,
            secondary = Palette.InkSoft,
            onSecondary = Color.White,
            secondaryContainer = Palette.SomedayCard,
            onSecondaryContainer = Palette.Ink,
            tertiary = Palette.Orange,
            onTertiary = Color.White,
            tertiaryContainer = Palette.OrangeBg,
            onTertiaryContainer = Palette.Orange,
            error = Palette.Orange,
            onError = Color.White,
            errorContainer = Palette.OrangeBg,
            onErrorContainer = Palette.Orange,
            background = Palette.Paper,
            onBackground = Palette.Ink,
            surface = Palette.CardWhite,
            onSurface = Palette.Ink,
            surfaceVariant = Palette.SomedayCard,
            onSurfaceVariant = Palette.InkSoft,
            surfaceContainerLowest = Palette.CardWhite,
            surfaceContainerLow = Palette.Paper,
            surfaceContainer = Palette.SomedayCard,
            surfaceContainerHigh = Palette.Line,
            surfaceContainerHighest = Palette.Line,
            outline = Palette.Outline,
            outlineVariant = Palette.Line,
            inverseSurface = Palette.Ink,
            inverseOnSurface = Palette.Paper,
            inversePrimary = Palette.AccentBg,
        ),
        typography = UroboeTypography,
        shapes = androidx.compose.material3.Shapes(
            extraSmall = RoundedCornerShape(4.dp),
            small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(12.dp),
            large = RoundedCornerShape(16.dp),
            extraLarge = RoundedCornerShape(28.dp),
        ),
        content = content,
    )
}
