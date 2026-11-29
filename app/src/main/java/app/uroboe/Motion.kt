package app.uroboe

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset

/**
 * モーショントークン（v0.11.0、pleasant_motion スキルの既定値を転記）。
 *
 * 物差しは「意味のある動きか」。数値はここに集約し、画面ごとに発明しない。
 * バネの w/z から Compose へ：stiffness = w²、dampingRatio = z。
 * - snappy（w22, z0.80）：既定のバネ。並び替え・開閉・スナックバーなど割り込まれる動き
 * - soft（w13, z0.86）：大きい面のゆったりした追随
 * - firm（w32, z1.00）：行き過ぎゼロ。押下フィードバック
 * - bouncy（w17, z0.58）はご褒美専用で、このアプリには使わない（盛らない方針）
 * 時間トークン：fast 150ms（フィードバック）／base 250ms（状態変化）／slow 350ms（画面遷移）。
 * 1回再生し切る動き（画面遷移・ページ切り替え）はイージング（FastOutSlowIn＝速く出て柔らかく止まる）。
 * 監査表とゲート判定は docs/MOTION_v0.11.0.md。
 */
object MotionTokens {
    const val FAST_MS = 150
    const val BASE_MS = 250
    const val SLOW_MS = 350
    const val SCREEN_EXIT_MS = 200

    fun <T> snappy(): SpringSpec<T> = spring(dampingRatio = 0.80f, stiffness = 484f)
    fun <T> soft(): SpringSpec<T> = spring(dampingRatio = 0.86f, stiffness = 169f)
    fun <T> firm(): SpringSpec<T> = spring(dampingRatio = 1.00f, stiffness = 1024f)

    /** 画面遷移の入場フェード（slow・イージング） */
    fun screenEnterFade() = tween<Float>(SLOW_MS, easing = FastOutSlowInEasing)
    /** 画面遷移の入場スライド（slow・イージング） */
    fun screenEnterOffset() = tween<IntOffset>(SLOW_MS, easing = FastOutSlowInEasing)
    /** 画面遷移の退場フェード */
    fun screenExitFade() = tween<Float>(SCREEN_EXIT_MS, easing = FastOutSlowInEasing)
    /** 状態変化のフェード（base・イージング） */
    fun baseFade() = tween<Float>(BASE_MS, easing = FastOutSlowInEasing)
    /** 状態変化のスライド（base・イージング） */
    fun baseOffset() = tween<IntOffset>(BASE_MS, easing = FastOutSlowInEasing)
    /** 小さなフェード（fast・イージング） */
    fun fastFade() = tween<Float>(FAST_MS, easing = FastOutSlowInEasing)
}
