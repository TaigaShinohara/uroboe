package app.uroboe

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

enum class UroboeButtonKind { Primary, Secondary, Neutral, Danger }

@Composable
fun UroboeButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: UroboeButtonKind = UroboeButtonKind.Secondary,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    when (kind) {
        UroboeButtonKind.Primary -> Button(
            onClick, modifier, enabled, contentPadding = contentPadding, content = content,
        )
        UroboeButtonKind.Secondary -> FilledTonalButton(
            onClick, modifier, enabled, contentPadding = contentPadding, content = content,
        )
        UroboeButtonKind.Neutral -> OutlinedButton(
            onClick, modifier, enabled, contentPadding = contentPadding, content = content,
        )
        UroboeButtonKind.Danger -> TextButton(
            onClick, modifier, enabled,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            contentPadding = contentPadding, content = content,
        )
    }
}
