@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package app.uroboe

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

private data class CoverTransition(val scope: SharedTransitionScope, val detail: Long?)
private val LocalCoverTransition = compositionLocalOf<CoverTransition?> { null }

@Composable
internal fun CoverTransitionHost(enabled: Boolean, detail: Long?, content: @Composable BoxScope.() -> Unit) {
    SharedTransitionLayout {
        CompositionLocalProvider(LocalCoverTransition provides if (enabled) CoverTransition(this, detail) else null) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface), content = content)
        }
    }
}

// 一覧は詳細の背後に残るため、遷移中に同じ表紙を二重描画しないよう表示側を指定する。
@Composable
internal fun Modifier.sharedCover(id: Long, inDetail: Boolean): Modifier {
    val transition = LocalCoverTransition.current ?: return this
    return with(transition.scope) {
        this@sharedCover.sharedElementWithCallerManagedVisibility(
            rememberSharedContentState("cover-$id"),
            visible = (transition.detail == id) == inDetail,
            boundsTransform = { _, _ -> MotionTokens.screenEnter() },
        )
    }
}
