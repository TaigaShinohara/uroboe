package app.uroboe

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset

/** Material 3 の標準曲線と、画面に出入りする面の強調曲線。 */
object MotionTokens {
    private val standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    private val enter = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    private val exit = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    fun <T> snappy(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 484f)
    fun <T> firm(): SpringSpec<T> = spring(dampingRatio = 1f, stiffness = 1024f)
    fun <T> screenEnter() = tween<T>(350, easing = enter)
    fun <T> screenExit() = tween<T>(200, easing = exit)
    fun baseFade() = tween<Float>(250, easing = standard)
    fun fastFade() = tween<Float>(150, easing = standard)
    fun shift() = tween<IntOffset>(250, easing = standard)
}

internal val LocalReduceMotion = compositionLocalOf { false }

@Composable
internal fun rememberReduceMotion() = LocalReduceMotion.current

/** アプリ起動中の設定変更も拾い、画面やカードごとの監視を避ける。 */
@Composable
internal fun systemReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    val setting = Settings.Global.ANIMATOR_DURATION_SCALE
    fun disabled() = Settings.Global.getFloat(resolver, setting, 1f) == 0f
    var reduced by remember(resolver) { mutableStateOf(disabled()) }
    DisposableEffect(resolver) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { reduced = disabled() }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(setting), false, observer)
        reduced = disabled()
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return reduced
}

/** 描画だけを縮め、押せる領域と周囲の配置を維持する。 */
@Composable
internal fun Modifier.pressMotion(source: InteractionSource, pressedScale: Float): Modifier {
    if (rememberReduceMotion()) return this
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) pressedScale else 1f, MotionTokens.firm(), label = "press",
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
internal fun <T : Comparable<T>> ChangingValue(
    value: T,
    modifier: Modifier = Modifier,
    horizontal: Boolean = false,
    content: @Composable (T) -> Unit,
) {
    val reduced = rememberReduceMotion()
    AnimatedContent(
        targetState = value,
        modifier = modifier,
        contentAlignment = Alignment.Center,
        transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1
            val incoming = if (horizontal) slideInHorizontally(MotionTokens.shift()) { direction * it / 3 }
                else slideInVertically(MotionTokens.shift()) { direction * it }
            val outgoing = if (horizontal) slideOutHorizontally(MotionTokens.shift()) { -direction * it / 3 }
                else slideOutVertically(MotionTokens.shift()) { -direction * it }
            if (reduced) (EnterTransition.None togetherWith ExitTransition.None) using null
            else ((incoming + fadeIn(MotionTokens.fastFade())) togetherWith
                (outgoing + fadeOut(MotionTokens.fastFade()))) using null
        },
        label = "changingValue",
    ) { content(it) }
}

/** 新しく挿入した要素だけを表示位置に導く。再編集で繰り返さない。 */
@Composable
internal fun Modifier.arrive(added: Boolean): Modifier {
    val reduced = rememberReduceMotion()
    if (!added) return this
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(reduced) {
        if (reduced) progress.snapTo(1f) else progress.animateTo(1f, MotionTokens.baseFade())
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * minOf(size.height / 4, 48f * density)
    }
}
