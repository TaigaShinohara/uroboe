package app.uroboe

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp

/**
 * v0.17.0：ボタンの共通部品。方針は docs/ART_DIRECTION.md 「ボタン」。
 *
 * - 枠線だけのボタン（M3 の Outlined 系）と、背景が透けるボタンは使わない（本人指示）。
 *   どのボタンも**不透明な塗り**を持ち、役割は枠ではなく塗りの濃さで示す。
 * - 無効状態も透かさず、あらかじめ混ぜた不透明色で表す。
 * - ダイアログの「やめる」「閉じる」のような取り消し側は文字だけの TextButton のままにする
 *   （確定側だけを塗りにして、押し間違いを減らす）。
 */
enum class UroboeButtonKind {
    /** いちばん強い操作。濃い紫＋白文字。 */
    Primary,
    /** ふつうの操作。薄い紫＋紫文字。 */
    Secondary,
    /** 保留など、控えめな操作。灰紫＋墨文字。 */
    Neutral,
    /** 取り消せない操作。薄い橙＋濃い橙文字（赤は使わない）。 */
    Danger,
}

@Composable
fun uroboeButtonColors(kind: UroboeButtonKind): ButtonColors = when (kind) {
    UroboeButtonKind.Primary -> ButtonDefaults.buttonColors(
        containerColor = Palette.Accent,
        contentColor = androidx.compose.ui.graphics.Color.White,
        disabledContainerColor = Palette.Line,
        disabledContentColor = Palette.Outline,
    )
    UroboeButtonKind.Secondary -> ButtonDefaults.buttonColors(
        containerColor = Palette.AccentBg,
        contentColor = Palette.Accent,
        disabledContainerColor = Palette.SomedayCard,
        disabledContentColor = Palette.Outline,
    )
    UroboeButtonKind.Neutral -> ButtonDefaults.buttonColors(
        containerColor = Palette.Line,
        contentColor = Palette.Ink,
        disabledContainerColor = Palette.SomedayCard,
        disabledContentColor = Palette.Outline,
    )
    UroboeButtonKind.Danger -> ButtonDefaults.buttonColors(
        containerColor = Palette.OrangeBg,
        contentColor = Palette.Orange,
        disabledContainerColor = Palette.SomedayCard,
        disabledContentColor = Palette.Outline,
    )
}

/** アプリ共通のボタン。形は既定で全丸（詳細画面の縦長ボタンだけ 16dp を渡す）。 */
@Composable
fun UroboeButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: UroboeButtonKind = UroboeButtonKind.Secondary,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(999.dp),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        colors = uroboeButtonColors(kind),
        elevation = null,
        contentPadding = contentPadding,
        content = content,
    )
}

/** 画像の上や模様の上に置く小さな丸ボタン。地は不透明の薄い紫（背景が透けない）。 */
@Composable
fun UroboeChip(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(if (enabled) Palette.AccentBg else Palette.SomedayCard)
            .border(1.dp, Palette.Line, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) { content() }
}
