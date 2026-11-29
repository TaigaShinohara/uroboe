package app.uroboe

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** v0.9.0：ファイルサイズの短い表記。 */
fun sizeLabel(bytes: Long): String = when {
    bytes < 1024 -> "${bytes}B"
    bytes < 1024 * 1024 -> "${bytes / 1024}KB"
    else -> String.format("%.1fMB", bytes / (1024.0 * 1024.0))
}

/** v0.9.0：画像ファイルを縮小デコードする（ホームのサムネイル・編集画面のプレビュー用）。 */
@Composable
fun rememberBitmap(file: File?, maxDimPx: Int = 600): Bitmap? {
    val path = file?.absolutePath
    val modified = file?.lastModified() ?: 0L
    val bitmap by produceState<Bitmap?>(initialValue = null, path, modified) {
        value = if (path == null) null else withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                var sample = 1
                while (bounds.outWidth / sample > maxDimPx || bounds.outHeight / sample > maxDimPx) {
                    sample *= 2
                }
                BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
            }.getOrNull()
        }
    }
    return bitmap
}

/**
 * ホームのカードに出すビジュアル。
 * 画像の添付があれば先頭画像をサムネイルで大きく、残り件数をバッジで（v0.9.0）。
 * 画像が無ければ v0.10.0 の自動カバー（題名から決まる色・模様・頭文字）を出し、
 * ファイルの添付があれば、その下にファイル名チップを1行出す。
 */
@Composable
fun HomeAttachmentPreview(
    memo: Memo,
    fileFor: (Attachment) -> File?,
) {
    val firstImage = memo.attachments.firstOrNull { it.isImage }
    Column {
        Spacer(Modifier.height(6.dp))
        if (firstImage == null) {
            CoverArt(memo)
            if (memo.attachments.isEmpty()) return@Column
            Spacer(Modifier.height(6.dp))
        }
        if (firstImage != null) {
            val bitmap = rememberBitmap(fileFor(firstImage))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Palette.Line),
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = firstImage.fileName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(84.dp),
                    )
                }
                if (memo.attachments.size > 1) {
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Palette.Ink.copy(alpha = 0.75f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            "＋${memo.attachments.size - 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = androidx.compose.ui.graphics.Color.White,
                        )
                    }
                }
            }
        } else {
            val first = memo.attachments.first()
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(
                    if (memo.attachments.size > 1) {
                        "📎 ${first.fileName} ほか${memo.attachments.size - 1}件"
                    } else {
                        "📎 ${first.fileName}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** v0.9.0：編集画面の添付一覧（タップで開く、×で外す）。 */
@Composable
fun AttachmentEditorList(
    memo: Memo,
    fileFor: (Attachment) -> File?,
    onOpen: (Attachment) -> Unit,
    onRemove: (Attachment) -> Unit,
) {
    if (memo.attachments.isEmpty()) return
    Column {
        for (att in memo.attachments) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onOpen(att) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (att.isImage) {
                    val bitmap = rememberBitmap(fileFor(att), maxDimPx = 200)
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = att.fileName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        att.fileName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        sizeLabel(att.sizeBytes) + " ・ タップで開く",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = { onRemove(att) }) {
                    Text("外す", color = Palette.Orange)
                }
            }
        }
    }
}

/** v0.9.0：添付を他アプリで開く（FileProvider 経由で一時的に読み取りを許可する）。 */
fun openAttachment(context: Context, file: File, mimeType: String) {
    if (!file.exists()) return
    val uri: Uri = FileProvider.getUriForFile(context, "app.uroboe.fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "開くアプリを選ぶ"))
    }
}

/**
 * v0.9.0：ピッカーで選ばれた URI 群をメモへ取り込む。
 * 表示名・種類を引いて端末内へコピーする。取り込めた添付を返す。
 */
fun importUris(context: Context, store: MemoStore, memoId: Long, uris: List<Uri>): List<Attachment> {
    val imported = ArrayList<Attachment>()
    val resolver = context.contentResolver
    for (uri in uris) {
        var displayName: String? = null
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) displayName = cursor.getString(idx)
            }
        }
        val name = displayName ?: uri.lastPathSegment?.substringAfterLast('/') ?: "ファイル"
        val mime = resolver.getType(uri)
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                name.substringAfterLast('.', "").lowercase()
            )
            ?: "application/octet-stream"
        val stream = runCatching { resolver.openInputStream(uri) }.getOrNull() ?: continue
        val att = stream.use { store.importAttachment(memoId, it, name, mime) }
        if (att != null) imported += att
    }
    return imported
}
