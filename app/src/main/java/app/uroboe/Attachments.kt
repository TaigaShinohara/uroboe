package app.uroboe

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** v0.9.0：ファイルサイズの短い表記。 */
fun sizeLabel(bytes: Long): String = when {
    bytes < 1024 -> "${bytes}B"
    bytes < 1024 * 1024 -> "${bytes / 1024}KB"
    else -> String.format("%.1fMB", bytes / (1024.0 * 1024.0))
}

/** 画像の読み込み結果。読み込み中は failed=false かつ bitmap=null。失敗したら動画へ落とす。 */
data class DecodedImage(val bitmap: Bitmap?, val failed: Boolean)

/** v0.9.0：画像ファイルを縮小デコードする（ホームのサムネイル・編集画面のプレビュー用）。 */
@Composable
fun rememberBitmap(file: File?, maxDimPx: Int = 600): DecodedImage {
    val path = file?.absolutePath
    var bitmap by remember(path, maxDimPx) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(path, maxDimPx) { mutableStateOf(false) }
    LaunchedEffect(path, maxDimPx) {
        val decoded = if (path == null) null else withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                var sample = 1
                while (bounds.outWidth / sample > maxDimPx || bounds.outHeight / sample > maxDimPx) {
                    sample *= 2
                }
                BitmapFactory.decodeFile(path, BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                })
            }.getOrNull()
        }
        bitmap = decoded
        failed = path != null && decoded == null
    }
    return DecodedImage(bitmap, failed)
}

/** v0.10.1：動画ファイルの1場面を取り出す（サムネイル用）。 */
@Composable
fun rememberVideoFrame(file: File?): Bitmap? {
    val path = file?.absolutePath
    var bitmap by remember(path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(path) {
        bitmap = if (path == null) null else withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(path)
                    val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    if (width <= 0 || height <= 0) return@runCatching null
                    val scale = minOf(1.0, 600.0 / maxOf(width, height))
                    val option = MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                    val frame = if (Build.VERSION.SDK_INT >= 27) {
                        val w = (width * scale).toInt().coerceAtLeast(1)
                        val h = (height * scale).toInt().coerceAtLeast(1)
                        retriever.getScaledFrameAtTime(1_000_000L, option, w, h)
                            ?: retriever.getScaledFrameAtTime(0L, option, w, h)
                    } else {
                        retriever.getFrameAtTime(1_000_000L, option) ?: retriever.getFrameAtTime(0L, option)
                    }
                    if (frame == null || scale == 1.0 || Build.VERSION.SDK_INT >= 27) {
                        frame
                    } else {
                        val w = (width * scale).toInt().coerceAtLeast(1)
                        val h = (height * scale).toInt().coerceAtLeast(1)
                        val scaled = Bitmap.createScaledBitmap(frame, w, h, true)
                        if (scaled != frame) frame.recycle()
                        scaled
                    }
                } finally {
                    retriever.release()
                }
            }.getOrNull()
        }
    }
    return bitmap
}

/**
 * ホームのカードに出すビジュアル。優先順位は
 * ①画像の添付（先頭画像のサムネイル、v0.9.0）
 * ②動画の添付（1場面のサムネイル、v0.10.1）
 * ③自動カバー（題名から決まる色・模様・頭文字、v0.10.0。全体設定でオフにもできる）
 * 画像・動画が読み込めなかった時は次の候補へ落とす。
 * ファイルの添付があれば、カバーの下にファイル名チップを1行出す。
 */
@Composable
fun HomeAttachmentPreview(
    memo: Memo,
    fileFor: (Attachment) -> File?,
    coverEnabled: Boolean = true,
) {
    val firstImage = memo.attachments.firstOrNull { it.isImage }
    val firstVideo = memo.attachments.firstOrNull { it.isVideo }
    val decodedImage = firstImage?.let { rememberBitmap(fileFor(it)) }
    val imageBitmap = decodedImage?.bitmap
    val imageFailed = decodedImage?.failed == true
    val videoBitmap = if (firstImage == null || imageFailed) {
        firstVideo?.let { rememberVideoFrame(fileFor(it)) }
    } else {
        null
    }
    val thumbBitmap = imageBitmap ?: videoBitmap
    val thumbName = if (imageBitmap != null) firstImage.fileName else firstVideo?.fileName
    Column {
        if (thumbBitmap != null) {
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            ) {
                Image(
                    bitmap = thumbBitmap.asImageBitmap(),
                    contentDescription = thumbName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(84.dp),
                )
                if (imageBitmap == null) {
                    // 動画サムネには再生マークを付ける
                    Box(
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            "▶ 動画",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.surface,
                        )
                    }
                }
                if (memo.attachments.size > 1) {
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            "＋${memo.attachments.size - 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.surface,
                        )
                    }
                }
            }
        } else if (coverEnabled) {
            Spacer(Modifier.height(6.dp))
            CoverArt(memo)
        }
        if (thumbBitmap == null && memo.attachments.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            val first = memo.attachments.first()
            Box(
                Modifier
                    .clip(androidx.compose.foundation.shape.CircleShape)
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
    val existing = remember(memo.id) { memo.attachments.map { it.id }.toSet() }
    if (memo.attachments.isEmpty()) return
    var pendingRemoval by remember { mutableStateOf<Attachment?>(null) }
    Column {
        for (att in memo.attachments) {
            androidx.compose.runtime.key(att.id) {
                Row(
                    Modifier.arrive(att.id !in existing)
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClickLabel = "添付を開く") { onOpen(att) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (att.isImage) {
                        val bitmap = rememberBitmap(fileFor(att), maxDimPx = 200).bitmap
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = att.fileName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(44.dp).clip(MaterialTheme.shapes.small),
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
                            sizeLabel(att.sizeBytes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { pendingRemoval = att }) {
                        Text("外す", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
    pendingRemoval?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text("この添付を外しますか？") },
            text = { Text(target.fileName, maxLines = 3, overflow = TextOverflow.Ellipsis) },
            confirmButton = {
                UroboeButton(onClick = {
                    pendingRemoval = null
                    onRemove(target)
                }, kind = UroboeButtonKind.Danger) { Text("外す") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null }) { Text("やめる") }
            },
        )
    }
}

/** v0.9.0：添付を他アプリで開く（FileProvider 経由で一時的に読み取りを許可する）。 */
fun openAttachment(context: Context, file: File, mimeType: String): Boolean = runCatching {
    check(file.isFile)
    val uri = FileProvider.getUriForFile(context, "app.uroboe.fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "開くアプリを選ぶ"))
}.isSuccess

internal data class AttachmentImport(val memoId: Long?, val importedCount: Int)

/** Called on the IO dispatcher. A failed document does not abort the rest of the selection. */
internal fun importUris(
    context: Context,
    store: MemoStore,
    memoId: Long?,
    uris: List<Uri>,
    draftBody: String = "",
    playerBlockId: String? = null,
    isCancelled: () -> Boolean = { false },
    onDraftCreated: (Long) -> Unit = {},
): AttachmentImport {
    var destination = memoId
    var count = 0
    val resolver = context.contentResolver
    for (uri in uris) {
        if (isCancelled()) break
        val imported = runCatching {
            val cursor = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            val displayName = try {
                val index = cursor?.getColumnIndex(OpenableColumns.DISPLAY_NAME) ?: -1
                if (cursor != null && index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            } finally {
                cursor?.close()
            }
            val name = displayName ?: uri.lastPathSegment?.substringAfterLast('/') ?: "ファイル"
            val mime = resolver.getType(uri)?.takeUnless { it == "application/octet-stream" }
                ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
                ?: "application/octet-stream"
            resolver.openInputStream(uri)?.use { stream ->
                val id = destination
                if (id == null) {
                    store.importIntoDraft(draftBody, stream, name, mime, isCancelled = isCancelled)?.also {
                        destination = it.first
                        onDraftCreated(it.first)
                    }?.second
                } else {
                    store.importAttachment(id, stream, name, mime, playerBlockId = playerBlockId, isCancelled = isCancelled)
                }
            }
        }.getOrNull()
        if (imported != null) count++
    }
    return AttachmentImport(destination, count)
}
