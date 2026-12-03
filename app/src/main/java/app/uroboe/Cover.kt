package app.uroboe

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin

/**
 * v0.10.0：写真が付いていないメモの「自動カバー」。
 * 題名とメモIDから決定論的に（同じメモはいつも同じ）色・模様・頭文字を決め、
 * 端末内で描画する。通信なし・保存なし（描くたびに同じ結果を再計算する）。
 * 差別化の掛け算：色12 × 模様10 × 頭文字 × 模様の大きさ3 × 向き2。
 */
enum class CoverPattern {
    GRID, WAVES, PEAKS, DOTS, STRIPES, DIAGONAL, RINGS, TRIANGLES, CHECKER, CROSSES,
}

data class CoverSpec(
    val colorIndex: Int,
    val pattern: CoverPattern,
    val glyph: String,
    /** 模様の大きさ（0=細かい / 1=標準 / 2=大きい）。 */
    val scaleVariant: Int,
    /** 頭文字を右に置くかどうか。 */
    val flip: Boolean,
)

object CoverLogic {
    /** 地色と文字色のペア（ARGB）。大きな文字でも読める濃さのペアだけを並べる。 */
    val PALETTES: List<Pair<Long, Long>> = listOf(
        0xFFFCE7F1L to 0xFFC2185BL, // ピンク
        0xFFF1E6F7L to 0xFF6A1B9AL, // 紫
        0xFFE0F2FBL to 0xFF0277BDL, // 空色
        0xFFFFEDD9L to 0xFFA83400L, // 橙
        0xFFE3F2E1L to 0xFF256B2EL, // 緑
        0xFFFFF3BFL to 0xFF7A5B00L, // 黄
        0xFFFBE3E0L to 0xFFA52A1AL, // 朱
        0xFFE0F0EAL to 0xFF0B5D4EL, // 青緑
        0xFFE6E0F5L to 0xFF3D2C8DL, // 藍
        0xFFF5E6CCL to 0xFF7A4A00L, // 琥珀
        0xFFE8EAF6L to 0xFF283593L, // 青
        0xFFF0E6DAL to 0xFF5D4037L, // 茶
    )

    private fun pick(seed: Long, salt: Long, n: Int): Int {
        var x = seed + salt * -7046029254386353131L
        x = x xor (x ushr 29)
        x *= -4658895280553007687L
        x = x xor (x ushr 32)
        return ((x and Long.MAX_VALUE) % n).toInt()
    }

    fun specFor(id: Long, title: String, coverSeed: Int = 0): CoverSpec {
        val seed = title.hashCode().toLong() * 31L + id * 2654435761L +
            coverSeed.toLong() * 974634211L
        val glyph = title.firstOrNull { it.isLetterOrDigit() }?.toString() ?: "✎"
        return CoverSpec(
            colorIndex = pick(seed, 1, PALETTES.size),
            pattern = CoverPattern.entries[pick(seed, 2, CoverPattern.entries.size)],
            glyph = glyph,
            scaleVariant = pick(seed, 3, 3),
            flip = pick(seed, 4, 2) == 1,
        )
    }
}

@Composable
fun CoverArt(memo: Memo, modifier: Modifier = Modifier) {
    CoverArt(CoverLogic.specFor(memo.id, memo.title, memo.coverSeed), modifier)
}

/** v0.14.0：仕様（spec）を直接渡す版。編集画面のプレビューはタイトルを固定して使う。 */
/** v0.16.0：band=true のときは大きさ・角丸を呼び出し側の modifier に任せる（ヘッダー帯用）。 */
@Composable
fun CoverArt(spec: CoverSpec, modifier: Modifier = Modifier, band: Boolean = false) {
    val (bgArgb, inkArgb) = CoverLogic.PALETTES[spec.colorIndex]
    val bg = Color(bgArgb.toInt())
    val ink = Color(inkArgb.toInt())
    val patternColor = ink.copy(alpha = 0.30f)
    val scale = when (spec.scaleVariant) {
        0 -> 0.75f
        2 -> 1.35f
        else -> 1.0f
    }
    Box(
        if (band) modifier.background(bg)
        else modifier
            .fillMaxWidth()
            .height(84.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg),
    ) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val step = 26f * scale
            when (spec.pattern) {
                CoverPattern.GRID -> {
                    var x = step
                    while (x < w) { drawLine(patternColor, Offset(x, 0f), Offset(x, h), 1.5f); x += step }
                    var y = step
                    while (y < h) { drawLine(patternColor, Offset(0f, y), Offset(w, y), 1.5f); y += step }
                }
                CoverPattern.WAVES -> {
                    var row = 0
                    var y = step * 0.6f
                    while (y < h + step) {
                        val path = Path()
                        var x = 0f
                        path.moveTo(0f, y)
                        while (x <= w) {
                            path.lineTo(x, y + sin((x / step + row * 1.7f).toDouble()).toFloat() * step * 0.22f)
                            x += 6f
                        }
                        drawPath(path, patternColor, style = Stroke(width = 2f))
                        y += step
                        row++
                    }
                }
                CoverPattern.PEAKS -> {
                    val base = h
                    var x = -step
                    var i = 0
                    while (x < w + step) {
                        val peakH = step * (1.1f + (i % 3) * 0.45f)
                        val path = Path().apply {
                            moveTo(x, base)
                            lineTo(x + step, base - peakH)
                            lineTo(x + step * 2, base)
                            close()
                        }
                        drawPath(path, patternColor)
                        x += step * 2
                        i++
                    }
                }
                CoverPattern.DOTS -> {
                    var row = 0
                    var y = step / 2
                    while (y < h) {
                        var x = step / 2 + if (row % 2 == 0) 0f else step / 2
                        while (x < w) {
                            drawCircle(patternColor, radius = step * 0.14f, center = Offset(x, y))
                            x += step
                        }
                        y += step
                        row++
                    }
                }
                CoverPattern.STRIPES -> {
                    var y = step * 0.4f
                    while (y < h) {
                        drawLine(patternColor, Offset(0f, y), Offset(w, y), step * 0.30f)
                        y += step
                    }
                }
                CoverPattern.DIAGONAL -> {
                    var d = -h
                    while (d < w) {
                        drawLine(patternColor, Offset(d, h), Offset(d + h, 0f), 2f)
                        d += step
                    }
                }
                CoverPattern.RINGS -> {
                    val center = if (spec.flip) Offset(w * 0.18f, h * 0.2f) else Offset(w * 0.82f, h * 0.2f)
                    var r = step * 0.5f
                    while (r < w) {
                        drawCircle(patternColor, radius = r, center = center, style = Stroke(width = 2f))
                        r += step * 0.7f
                    }
                }
                CoverPattern.TRIANGLES -> {
                    var row = 0
                    var y = 0f
                    while (y < h + step) {
                        var x = if (row % 2 == 0) 0f else step / 2
                        while (x < w + step) {
                            val path = Path().apply {
                                moveTo(x, y + step)
                                lineTo(x + step / 2, y)
                                lineTo(x + step, y + step)
                                close()
                            }
                            drawPath(path, patternColor, style = Stroke(width = 1.8f))
                            x += step
                        }
                        y += step
                        row++
                    }
                }
                CoverPattern.CHECKER -> {
                    var row = 0
                    var y = 0f
                    while (y < h) {
                        var col = 0
                        var x = 0f
                        while (x < w) {
                            if ((row + col) % 2 == 0) {
                                drawRect(patternColor, topLeft = Offset(x, y), size = Size(step, step))
                            }
                            x += step
                            col++
                        }
                        y += step
                        row++
                    }
                }
                CoverPattern.CROSSES -> {
                    val arm = step * 0.26f
                    var row = 0
                    var y = step / 2
                    while (y < h) {
                        var x = step / 2 + if (row % 2 == 0) 0f else step / 2
                        while (x < w) {
                            drawLine(patternColor, Offset(x - arm, y), Offset(x + arm, y), 2.4f)
                            drawLine(patternColor, Offset(x, y - arm), Offset(x, y + arm), 2.4f)
                            x += step
                        }
                        y += step
                        row++
                    }
                }
            }
        }
        Text(
            spec.glyph,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = ink,
            modifier = Modifier
                .align(if (spec.flip) Alignment.BottomEnd else Alignment.BottomStart)
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

/**
 * v0.16.0（本人指示）：カバーは編集系画面の「ヘッダー帯」として出す。
 * 画像・動画の添付があるメモはそちらがサムネになるので帯は出さない。
 * 全体設定でカバーがオフの時も出さない。判定はこの関数に集約する。
 */
fun coverApplies(memo: Memo, coverEnabled: Boolean): Boolean =
    coverEnabled && memo.attachments.none { it.isImage || it.isVideo }

/** ヘッダー帯の上に置く小さな丸ボタン（どの模様の上でも読めるよう紙色の地つき）。 */
@Composable
private fun HeaderChip(
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Palette.Paper.copy(alpha = if (enabled) 0.94f else 0.6f))
            .border(1.dp, Palette.Line, CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * v0.16.0：画面上部のヘッダー帯＝カバーそのもの。
 * 左に「戻る」、右上に「別のデザインにする」（アイコンのみ）と、編集画面では「戻す」。
 * v0.14.0 の固定ルールは維持：タイトルは開いた時点のもので固定し、
 * 入力中は変わらない（coverSeed の変更だけその場で反映）。
 */
@Composable
fun CoverHeaderBand(
    memo: Memo,
    onReroll: () -> Unit,
    onBack: () -> Unit,
    canUndo: Boolean = false,
    onUndo: (() -> Unit)? = null,
) {
    val frozenTitle = androidx.compose.runtime.remember(memo.id) { memo.title }
    val spec = CoverLogic.specFor(memo.id, frozenTitle, memo.coverSeed)
    Box(Modifier.fillMaxWidth().height(112.dp)) {
        CoverArt(spec, Modifier.matchParentSize(), band = true)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            HeaderChip(contentDescription = "前の画面に戻る", onClick = onBack) {
                Text("←", fontSize = 20.sp, color = Palette.InkSoft)
            }
            Spacer(Modifier.weight(1f))
            if (onUndo != null) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Palette.Paper.copy(alpha = if (canUndo) 0.94f else 0.6f))
                        .border(1.dp, Palette.Line, RoundedCornerShape(999.dp))
                        .clickable(enabled = canUndo, onClick = onUndo)
                        .semantics { contentDescription = "編集を1つ元に戻す" }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Text(
                        "↩ 戻す",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (canUndo) Palette.Accent else Palette.InkSoft.copy(alpha = 0.45f),
                    )
                }
                Spacer(Modifier.width(8.dp))
            }
            HeaderChip(contentDescription = "別のデザインにする", onClick = onReroll) {
                ActionIcon(ActionIconKind.Refresh, Palette.Accent)
            }
        }
    }
}
