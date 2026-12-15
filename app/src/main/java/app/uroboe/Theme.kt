package app.uroboe

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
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
    /**
     * v0.19.0：ダークモード。システムの設定に合わせて UroboeTheme が構成の先頭で切り替える。
     * 設定変更は Activity の再生成で反映されるため、各色は読む時点の値を返す単純な getter にしている
     * （既存の `Palette.X` 参照をそのまま使えるように）。
     */
    @Volatile var dark: Boolean = false

    val Paper get() = if (dark) Color(0xFF16121C) else Color(0xFFF5F2FA)
    val Ink get() = if (dark) Color(0xFFEDE8F5) else Color(0xFF2C2733)
    val InkSoft get() = if (dark) Color(0xFFBDB3CE) else Color(0xFF5F5670)
    val Line get() = if (dark) Color(0xFF3A3248) else Color(0xFFDDD3EC)
    val CardWhite get() = if (dark) Color(0xFF231E2D) else Color(0xFFFFFFFF)
    val SomedayCard get() = if (dark) Color(0xFF1D1925) else Color(0xFFEFEAF7)
    /** 強い色（唯一）。明：対紙 6.7:1 / 白文字を載せて 7.4:1。暗：明るい紫に濃い紫の文字を載せる（OnAccent）。 */
    val Accent get() = if (dark) Color(0xFFC9AAF2) else Color(0xFF6A3FA0)
    val AccentBg get() = if (dark) Color(0xFF3B2A57) else Color(0xFFE6DCF5)
    /** Accent の面に載せる文字・アイコンの色。 */
    val OnAccent get() = if (dark) Color(0xFF2A1646) else Color(0xFFFFFFFF)
    /** 落ち着いた濃い橙（明：対白 5.5:1）。赤は使わない。警告の意味色はパレット変更でも据え置く。暗では明るい橙。 */
    val Orange get() = if (dark) Color(0xFFFFA77A) else Color(0xFFB83B00)
    val OrangeBg get() = if (dark) Color(0xFF3F271A) else Color(0xFFFFF0E3)
    val OnOrange get() = if (dark) Color(0xFF3A1600) else Color(0xFFFFFFFF)
    /** M3 の outline 用の中間トーン（明：紙色とのコントラスト約3.4:1）。 */
    val Outline get() = if (dark) Color(0xFF9188A4) else Color(0xFF7D7290)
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

/**
 * 文字がこの倍率以上なら、一覧は1列、詳細の操作ボタンは2列にする。
 * 1.3倍（端末の「大きい文字」でよく使う段）でも、ボタンの言葉が途中で割れないようにする。
 */
const val LARGE_FONT_SCALE = 1.3f

@Composable
fun UroboeTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    // 子の組み立てより先に Palette を切り替える（この関数の先頭＝構成の最初）
    Palette.dark = darkTheme
    val colors = if (darkTheme) {
        darkColorScheme(
            primary = Palette.Accent,
            onPrimary = Palette.OnAccent,
            primaryContainer = Palette.AccentBg,
            onPrimaryContainer = Palette.Accent,
            secondary = Palette.InkSoft,
            onSecondary = Palette.Paper,
            secondaryContainer = Palette.SomedayCard,
            onSecondaryContainer = Palette.Ink,
            tertiary = Palette.Orange,
            onTertiary = Palette.OnOrange,
            tertiaryContainer = Palette.OrangeBg,
            onTertiaryContainer = Palette.Orange,
            error = Palette.Orange,
            onError = Palette.OnOrange,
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
        )
    } else {
        lightColorScheme(
            primary = Palette.Accent,
            onPrimary = Palette.OnAccent,
            primaryContainer = Palette.AccentBg,
            onPrimaryContainer = Palette.Accent,
            secondary = Palette.InkSoft,
            onSecondary = Palette.Paper,
            secondaryContainer = Palette.SomedayCard,
            onSecondaryContainer = Palette.Ink,
            tertiary = Palette.Orange,
            onTertiary = Palette.OnOrange,
            tertiaryContainer = Palette.OrangeBg,
            onTertiaryContainer = Palette.Orange,
            error = Palette.Orange,
            onError = Palette.OnOrange,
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
        )
    }
    MaterialTheme(
        colorScheme = colors,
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
