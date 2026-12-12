package app.uroboe

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * v0.18.0：メモを開いた画面のヘッダー（戻る／戻す／メニュー）まわりの共通部品。
 *
 * 見切れ対策：画面は端まで描く（edge-to-edge）ので、ヘッダーの中身は必ず
 * 「ステータスバー＋切り欠き」の高さぶん下げて置く（[headerTopInset]）。
 * 下へスクロールしたら隠れ、上へ戻したらスッと現れる（[HideOnScrollHeader]）。
 * 隠れている間もステータスバー分は紙色の帯で残し、本文が時計や電池表示と重ならないようにする。
 */

/** ステータスバーと画面の切り欠きの、大きい方の高さ（上側だけ）。 */
@Composable
fun headerTopInset(): Dp =
    WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding()

/** スクロール方向から、ヘッダーを出すか隠すかを決める。 */
@Stable
class HeaderVisibility {
    var visible by mutableStateOf(true)

    val connection = object : NestedScrollConnection {
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            // consumed.y < 0：指を上へ動かして本文が先へ進んだ（下へスクロール）→ 隠す
            // consumed.y > 0：指を下へ動かして本文が戻った（上へスクロール）→ 出す
            if (consumed.y < -THRESHOLD_PX) visible = false
            else if (consumed.y > THRESHOLD_PX) visible = true
            return Offset.Zero
        }
    }

    private companion object {
        const val THRESHOLD_PX = 1f
    }
}

/** 本文の先頭にいるときは、必ずヘッダーを出す。 */
@Composable
fun rememberHeaderVisibility(scroll: ScrollState): HeaderVisibility {
    val state = remember { HeaderVisibility() }
    val atTop by remember(scroll) { derivedStateOf { scroll.value == 0 } }
    LaunchedEffect(atTop) { if (atTop) state.visible = true }
    return state
}

/**
 * 子（ヘッダー本体）を、ステータスバー分を残して上へ畳む／下へ広げる。
 * 高さそのものが変わるので、下の本文は表示領域をそのまま広く使える。
 * 動きを減らす設定のときは即時に切り替える。
 */
@Composable
fun HideOnScrollHeader(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val topInset = headerTopInset()
    val fraction by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (rememberReduceMotion()) snap() else MotionTokens.baseFade(),
        label = "headerFraction",
    )
    Box(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .clipToBounds()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minHeight = 0))
                    val inset = topInset.roundToPx().coerceAtMost(placeable.height)
                    val hideable = placeable.height - inset
                    val height = inset + (hideable * fraction).roundToInt()
                    layout(placeable.width, height) {
                        placeable.placeRelative(0, -(hideable * (1f - fraction)).roundToInt())
                    }
                },
            content = content,
        )
        // 畳むほど濃くなる紙色の帯。ステータスバーの裏に本文が透けないようにする
        if (fraction < 1f) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(topInset)
                    .graphicsLayer { alpha = 1f - fraction }
                    .background(Palette.Paper),
            )
        }
    }
}

/** 「↩ 戻す」ボタン（ヘッダーに置く）。 */
@Composable
fun HeaderUndoButton(canUndo: Boolean, onUndo: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (canUndo) Palette.AccentBg else Palette.SomedayCard)
            .border(1.dp, Palette.Line, RoundedCornerShape(999.dp))
            .clickable(enabled = canUndo, onClick = onUndo)
            .semantics { contentDescription = "編集を1つ元に戻す" }
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        // v0.20.1：ヘッダーの部品は固定寸法なので、拡大は1.3倍で止める（隣のボタンに迫らないように）
        val density = LocalDensity.current
        Text(
            "↩ 戻す",
            fontSize = 12.5.sp * (density.fontScale.coerceAtMost(1.3f) / density.fontScale),
            lineHeight = 26.sp * (density.fontScale.coerceAtMost(1.3f) / density.fontScale),
            fontWeight = FontWeight.Bold,
            color = if (canUndo) Palette.Accent else Palette.InkSoft.copy(alpha = 0.45f),
        )
    }
}

/** メニュー（ハンバーガー）ボタン。 */
@Composable
fun HeaderMenuButton(onClick: () -> Unit) {
    UroboeChip(contentDescription = "メニューを開く", onClick = onClick) {
        ActionIcon(ActionIconKind.Menu, Palette.Accent)
    }
}

/** カバーが無いメモのヘッダー：紙色の地に、戻る／戻す／メニュー。 */
@Composable
fun PlainHeaderBar(
    onBack: () -> Unit,
    onMenu: () -> Unit,
    canUndo: Boolean,
    onUndo: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Palette.Paper)
            .padding(top = headerTopInset())
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UroboeChip(contentDescription = "前の画面に戻る", onClick = onBack) {
            Text("←", fontSize = 20.sp, color = Palette.InkSoft)
        }
        Spacer(Modifier.weight(1f))
        HeaderUndoButton(canUndo, onUndo)
        Spacer(Modifier.width(8.dp))
        HeaderMenuButton(onMenu)
    }
}
