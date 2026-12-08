package app.uroboe

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * v0.8.2：状態変更アクション専用の線アイコン（本人の希望「この4つは専用アイコンで」）。
 * 依存追加なしで揃えるため、24dp グリッドの単純な線画を Canvas で直接描く。
 * 形は意味から決める：上に固定＝上向き矢印／後まわし＝時計／保留＝しおり／完了＝チェック丸／戻す＝巻き戻し矢印／削除＝ゴミ箱。
 */
enum class ActionIconKind {
    ToTop, Clock, Bookmark, CheckCircle, Undo, Trash,
    // v0.14.0：添付・追加・ブロック種別まわりの線アイコン（同じ 24dp グリッド・線画で統一）
    Photo, File, Plus, Minus, Refresh,
    BlockCheck, BlockToggle, BlockTabs, BlockCard, BlockCounter, BlockCalendar, BlockGrid, BlockPlay,
    BlockProgress, BlockStar, BlockMeasure,
    // v0.18.0：ヘッダーのメニュー（ハンバーガー）
    Menu,
}

@Composable
fun ActionIcon(kind: ActionIconKind, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        val u = size.width / 24f
        val sw = 2f * u
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        fun line(a: Offset, b: Offset, w: Float = sw) =
            drawLine(color, a, b, strokeWidth = w, cap = StrokeCap.Round)
        fun poly(points: List<Offset>, close: Boolean = false, w: Float = sw) {
            val path = Path()
            points.forEachIndexed { i, pt -> if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y) }
            if (close) path.close()
            drawPath(path, color, style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        when (kind) {
            ActionIconKind.ToTop -> {
                line(p(5f, 4.5f), p(19f, 4.5f), 2.2f * u)
                line(p(12f, 20f), p(12f, 8.5f))
                poly(listOf(p(7f, 13.5f), p(12f, 8.5f), p(17f, 13.5f)))
            }
            ActionIconKind.Clock -> {
                drawCircle(color, radius = 8f * u, center = p(12f, 12f), style = stroke)
                line(p(12f, 12f), p(12f, 7.8f))
                line(p(12f, 12f), p(15.6f, 13.8f))
            }
            ActionIconKind.Bookmark -> {
                poly(listOf(p(7f, 4f), p(17f, 4f), p(17f, 20f), p(12f, 16.4f), p(7f, 20f)), close = true)
            }
            ActionIconKind.CheckCircle -> {
                drawCircle(color, radius = 8f * u, center = p(12f, 12f), style = stroke)
                poly(listOf(p(8.4f, 12.3f), p(11.2f, 15.2f), p(15.8f, 9.2f)))
            }
            ActionIconKind.Undo -> {
                drawArc(
                    color = color,
                    startAngle = 195f,
                    sweepAngle = 235f,
                    useCenter = false,
                    topLeft = p(4.5f, 4.5f),
                    size = Size(15f * u, 15f * u),
                    style = stroke,
                )
                // 矢印の先端（弧の始点＝左上あたりに、左向きの角）
                val tip = p(5.6f, 7.6f)
                poly(listOf(p(10.4f, 5.2f), tip, p(8.6f, 11.6f)))
            }
            ActionIconKind.Trash -> {
                line(p(4.8f, 6.2f), p(19.2f, 6.2f))
                poly(listOf(p(9.8f, 6.2f), p(9.8f, 4.2f), p(14.2f, 4.2f), p(14.2f, 6.2f)))
                poly(listOf(p(6.4f, 6.2f), p(7.4f, 19.8f), p(16.6f, 19.8f), p(17.6f, 6.2f)))
                line(p(10.2f, 10f), p(10.5f, 16.8f))
                line(p(13.8f, 10f), p(13.5f, 16.8f))
            }
            ActionIconKind.Photo -> {
                drawRect(color, topLeft = p(4f, 5f), size = Size(16f * u, 14f * u), style = stroke)
                drawCircle(color, radius = 1.7f * u, center = p(9f, 10f), style = stroke)
                poly(listOf(p(4.5f, 18f), p(10f, 12.5f), p(14f, 16f), p(16.5f, 13.8f), p(19.5f, 17f)))
            }
            ActionIconKind.File -> {
                poly(listOf(p(6f, 3.5f), p(14.5f, 3.5f), p(18.5f, 7.5f), p(18.5f, 20.5f), p(6f, 20.5f)), close = true)
                poly(listOf(p(14.5f, 3.5f), p(14.5f, 7.5f), p(18.5f, 7.5f)))
                line(p(9f, 13f), p(15.5f, 13f))
                line(p(9f, 16.5f), p(15.5f, 16.5f))
            }
            ActionIconKind.Plus -> {
                line(p(12f, 5f), p(12f, 19f))
                line(p(5f, 12f), p(19f, 12f))
            }
            ActionIconKind.Minus -> {
                line(p(5f, 12f), p(19f, 12f))
            }
            ActionIconKind.Menu -> {
                line(p(4.5f, 7f), p(19.5f, 7f))
                line(p(4.5f, 12f), p(19.5f, 12f))
                line(p(4.5f, 17f), p(19.5f, 17f))
            }
            ActionIconKind.Refresh -> {
                drawArc(
                    color = color,
                    startAngle = -60f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = p(4.5f, 4.5f),
                    size = Size(15f * u, 15f * u),
                    style = stroke,
                )
                val tip = p(18.6f, 4.4f)
                poly(listOf(p(13.8f, 3.4f), tip, p(19.4f, 8.8f)))
            }
            ActionIconKind.BlockCheck -> {
                drawRect(color, topLeft = p(4.5f, 4.5f), size = Size(15f * u, 15f * u), style = stroke)
                poly(listOf(p(8.2f, 12.3f), p(11f, 15.2f), p(16f, 9.2f)))
            }
            ActionIconKind.BlockToggle -> {
                drawRoundRect(
                    color,
                    topLeft = p(3.5f, 7.5f),
                    size = Size(17f * u, 9f * u),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.5f * u, 4.5f * u),
                    style = stroke,
                )
                drawCircle(color, radius = 2.6f * u, center = p(15.5f, 12f), style = stroke)
            }
            ActionIconKind.BlockTabs -> {
                poly(listOf(p(4f, 9f), p(9.5f, 9f), p(11.5f, 5.5f), p(20f, 5.5f), p(20f, 19f), p(4f, 19f)), close = true)
                line(p(4f, 12.5f), p(20f, 12.5f))
            }
            ActionIconKind.BlockCard -> {
                drawRoundRect(
                    color,
                    topLeft = p(4f, 5f),
                    size = Size(16f * u, 14f * u),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.5f * u, 2.5f * u),
                    style = stroke,
                )
                line(p(7.5f, 10f), p(16.5f, 10f))
                line(p(7.5f, 14f), p(14f, 14f))
            }
            ActionIconKind.BlockCounter -> {
                drawCircle(color, radius = 8f * u, center = p(12f, 12f), style = stroke)
                line(p(12f, 8.5f), p(12f, 15.5f))
                line(p(8.5f, 12f), p(15.5f, 12f))
            }
            ActionIconKind.BlockCalendar -> {
                drawRect(color, topLeft = p(4f, 6f), size = Size(16f * u, 14f * u), style = stroke)
                line(p(4f, 10.5f), p(20f, 10.5f))
                line(p(8.5f, 3.5f), p(8.5f, 8f))
                line(p(15.5f, 3.5f), p(15.5f, 8f))
                drawCircle(color, radius = 1.6f * u, center = p(12f, 15.5f))
            }
            ActionIconKind.BlockGrid -> {
                drawRect(color, topLeft = p(4.5f, 4.5f), size = Size(15f * u, 15f * u), style = stroke)
                line(p(12f, 4.5f), p(12f, 19.5f))
                line(p(4.5f, 12f), p(19.5f, 12f))
            }
            ActionIconKind.BlockPlay -> {
                drawCircle(color, radius = 8f * u, center = p(12f, 12f), style = stroke)
                poly(listOf(p(10f, 8.8f), p(15.8f, 12f), p(10f, 15.2f)), close = true)
            }
            ActionIconKind.BlockProgress -> {
                drawRoundRect(
                    color,
                    topLeft = p(3.5f, 9f),
                    size = Size(17f * u, 6f * u),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f * u, 3f * u),
                    style = stroke,
                )
                line(p(6.5f, 12f), p(13.5f, 12f), 2.6f * u)
            }
            ActionIconKind.BlockStar -> {
                val cx = 12f
                val cy = 12f
                val outer = 8.2f
                val inner = 3.4f
                val pts = (0 until 10).map { i ->
                    val r = if (i % 2 == 0) outer else inner
                    val a = Math.toRadians(-90.0 + i * 36.0)
                    p(cx + (r * kotlin.math.cos(a)).toFloat(), cy + (r * kotlin.math.sin(a)).toFloat())
                }
                poly(pts, close = true)
            }
            ActionIconKind.BlockMeasure -> {
                line(p(5f, 4.5f), p(5f, 19.5f))
                line(p(5f, 19.5f), p(19.5f, 19.5f))
                poly(listOf(p(8f, 15.5f), p(12f, 10.5f), p(15.5f, 13f), p(18.5f, 7.5f)))
                drawCircle(color, radius = 1.5f * u, center = p(18.5f, 7.5f))
            }
        }
    }
}
