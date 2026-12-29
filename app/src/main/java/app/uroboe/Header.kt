package app.uroboe

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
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
    // 非表示時は共有要素の描画レイヤーも破棄し、ステータスバーの余白だけ残す。
    if (!visible && fraction <= 0f) {
        Spacer(modifier.fillMaxWidth().height(topInset).background(MaterialTheme.colorScheme.surface))
        return
    }
    // 折り畳み中も表紙の絵柄や頭文字をステータスバーの背後に描かない。
    Box(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .drawWithContent {
                val inset = topInset.toPx().coerceAtMost(size.height)
                if (size.height > inset) {
                    clipRect(top = inset) { this@drawWithContent.drawContent() }
                }
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = 0))
                val inset = topInset.roundToPx().coerceAtMost(placeable.height)
                val height = inset + ((placeable.height - inset) * fraction).roundToInt()
                layout(placeable.width, height) {
                    if (height > inset) placeable.placeRelative(0, height - placeable.height)
                }
            },
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlainHeaderBar(
    onBack: () -> Unit,
    onMenu: (() -> Unit)? = null,
    canUndo: Boolean = false,
    onUndo: (() -> Unit)? = null,
    onReroll: (() -> Unit)? = null,
    writing: Boolean = false,
    preview: @Composable () -> Unit = {},
) {
    TopAppBar(
        title = preview,
        navigationIcon = {
            if (writing) {
                TextButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = "完了、一覧に戻る" }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    Text("完了")
                }
            } else IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "前の画面に戻る")
            }
        },
        actions = {
            if (onUndo != null && canUndo) {
                TextButton(
                    onClick = onUndo,
                    modifier = Modifier.semantics { contentDescription = "編集を1つ元に戻す" },
                ) { Text("戻す") }
            }
            if (onMenu != null) {
                IconButton(onClick = onMenu) { Icon(Icons.Default.MoreVert, "メニューを開く") }
            } else if (onReroll != null) {
                IconButton(onClick = onReroll) { Icon(Icons.Default.Refresh, "別のデザインにする") }
            }
        },
    )
}
