package app.uroboe

import android.media.MediaPlayer
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

/** v0.9.0：ホームのカードに出すブロック要約チップ（最大3つ）。 */
@Composable
fun BlockSummaryChips(memo: Memo) {
    if (memo.blocks.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (block in memo.blocks.take(3)) {
            Box(
                Modifier
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    block.summary,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                )
            }
        }
        if (memo.blocks.size > 3) {
            Text(
                "＋${memo.blocks.size - 3}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}


@Composable
private fun BlockTextField(
    value: String,
    placeholder: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
) {
    BasicTextField(
        value = value,
        onValueChange = { onChange(it.take(500)) },
        textStyle = (if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge)
            .copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = modifier.heightIn(min = 48.dp),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                inner()
            }
        },
    )
}

/** v0.14.0：ブロック種別ごとの線アイコン。 */
fun blockIconKind(type: BlockType): ActionIconKind = when (type) {
    BlockType.CHECK -> ActionIconKind.BlockCheck
    BlockType.TOGGLE -> ActionIconKind.BlockToggle
    BlockType.TABS -> ActionIconKind.BlockTabs
    BlockType.CARD -> ActionIconKind.BlockCard
    BlockType.COUNTER -> ActionIconKind.BlockCounter
    BlockType.CALENDAR -> ActionIconKind.BlockCalendar
    BlockType.CELLS -> ActionIconKind.BlockGrid
    BlockType.PLAYER -> ActionIconKind.BlockPlay
    BlockType.PROGRESS -> ActionIconKind.BlockProgress
    BlockType.RATING -> ActionIconKind.BlockStar
    BlockType.MEASURE -> ActionIconKind.BlockMeasure
}

/** v0.9.0：ブロック1個の外枠（種別アイコン＋ラベル＋削除）。v0.14.0 でアイコンを追加。 */
@Composable
private fun BlockShell(
    block: MemoBlock,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    OutlinedCard(modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ActionIcon(blockIconKind(block.type), MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(6.dp))
                Text(
                    MemoLogic.blockTypeLabel(block.type),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onDelete) {
                    Text("削除", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

/**
 * v0.9.0：メモ内ブロックの編集セクション一式。
 * 追加は下部のボタンから種類を選ぶ。各ブロックの状態変更は即座に保存される。
 */
@Composable
fun BlocksSection(
    memo: Memo,
    fileFor: (Attachment) -> File?,
    onBlocksChange: (List<MemoBlock>) -> Unit,
    onPickPlayerMedia: (String) -> Unit,
    onOpenAttachment: (Attachment) -> Unit,
    onNewBlockId: () -> String,
    // v0.16.0（本人指示）：写真／ファイル／ブロック追加はアイコンとラベルで一列に並べる。
    // 両方渡されたときだけ、その一列（AddActionsRow）を部品より前に出す。
    onAddPhoto: (() -> Unit)? = null,
    onAddFile: (() -> Unit)? = null,
) {
    val blocks = memo.blocks
    var blockToDelete by rememberSaveable(memo.id) { mutableStateOf<String?>(null) }
    fun change(updated: MemoBlock) {
        onBlocksChange(blocks.map { if (it.id == updated.id) updated else it })
    }
    Column {
        // v0.16.0：追加の一列はブロックより前に置く（以前の「添付の下にボタン」の並びを維持し、
        // ブロックが多いメモでも追加ボタンが画面外に沈まないようにする）
        if (onAddPhoto != null && onAddFile != null) {
            AddActionsRow(
                canAddBlock = blocks.size < 40,
                canAttach = memo.attachments.size < MemoLogic.MAX_ATTACHMENTS,
                onAddPhoto = onAddPhoto,
                onAddFile = onAddFile,
                onAddBlock = { type ->
                    if (blocks.size < 40) onBlocksChange(blocks + MemoLogic.newBlock(type, onNewBlockId()))
                },
            )
            if (memo.attachments.size >= MemoLogic.MAX_ATTACHMENTS) {
                Text("添付は10件までです", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(10.dp))
        }
        if (blocks.size >= 40) {
            Text("部品は40個までです", style = MaterialTheme.typography.bodySmall)
        }
        val existing = remember(memo.id) { blocks.map { it.id }.toSet() }
        for (block in blocks) {
            key(block.id) {
                BlockShell(
                    block = block,
                    onDelete = { blockToDelete = block.id },
                    modifier = Modifier.arrive(block.id !in existing),
                ) {
                    BlockEditor(
                        block = block,
                        memo = memo,
                        fileFor = fileFor,
                        onChange = ::change,
                        onPickPlayerMedia = onPickPlayerMedia,
                        onOpenAttachment = onOpenAttachment,
                    )
                }
            }
        }
        if ((onAddPhoto == null || onAddFile == null) && blocks.size < 40) {
            BlockAddButton("部品を追加") { type ->
                if (blocks.size < 40) onBlocksChange(blocks + MemoLogic.newBlock(type, onNewBlockId()))
            }
        }
    }
    val pending = blocks.firstOrNull { it.id == blockToDelete }
    if (pending != null) {
        ConfirmBlockRemoval(
            title = "「${MemoLogic.blockTypeLabel(pending.type)}」を削除しますか？",
            onDismiss = { blockToDelete = null },
            onConfirm = {
                onBlocksChange(blocks.filterNot { it.id == pending.id })
                blockToDelete = null
            },
        )
    }
}

@Composable
internal fun BlockAddButton(label: String, plain: Boolean = false, onAdd: (BlockType) -> Unit) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    Box {
        if (plain) {
            TextButton(
                onClick = { menuOpen = true },
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ActionIcon(ActionIconKind.Plus, MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                }
            }
        } else {
            UroboeButton(
                onClick = { menuOpen = true },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ActionIcon(ActionIconKind.Plus, LocalContentColor.current)
                    Spacer(Modifier.width(6.dp))
                    Text(label)
                }
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            for (type in BlockType.entries) {
                DropdownMenuItem(
                    text = { Text(MemoLogic.blockTypeLabel(type)) },
                    leadingIcon = { ActionIcon(blockIconKind(type), MaterialTheme.colorScheme.primary) },
                    onClick = { menuOpen = false; onAdd(type) },
                )
            }
        }
    }
}

/**
 * 写真・ファイル・部品を足す一列。言葉を添えて、初めての人にも中身が分かるようにする。
 * 読み上げ名は「写真を追加」など、ボタンに書いてある短い言葉より少し詳しい。
 */
@Composable
fun AddActionsRow(
    onAddPhoto: () -> Unit,
    onAddFile: () -> Unit,
    onAddBlock: (BlockType) -> Unit,
    canAddBlock: Boolean = true,
    canAttach: Boolean = true,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val stacked = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
    @Composable
    fun action(
        modifier: Modifier,
        icon: ActionIconKind,
        label: String,
        enabled: Boolean,
        onClick: () -> Unit,
    ) {
        TextButton(
            onClick = onClick,
            enabled = enabled,
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
            modifier = modifier.heightIn(min = 48.dp).semantics { contentDescription = "${label}を追加" },
        ) {
            if (stacked) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ActionIcon(icon, LocalContentColor.current)
                    Text(label, textAlign = TextAlign.Center)
                }
            } else {
                ActionIcon(icon, LocalContentColor.current)
                Spacer(Modifier.width(4.dp))
                Text(label)
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        action(Modifier.weight(1f), ActionIconKind.Photo, "写真", canAttach, onAddPhoto)
        action(Modifier.weight(if (stacked) 1.55f else 1.2f), ActionIconKind.File, "ファイル", canAttach, onAddFile)
        Box(Modifier.weight(1f)) {
            action(Modifier.fillMaxWidth(), ActionIconKind.Plus, "部品", canAddBlock) { menuOpen = true }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                for (type in BlockType.entries) {
                    DropdownMenuItem(
                        text = { Text(MemoLogic.blockTypeLabel(type)) },
                        leadingIcon = { ActionIcon(blockIconKind(type), MaterialTheme.colorScheme.primary) },
                        onClick = { menuOpen = false; onAddBlock(type) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfirmBlockRemoval(title: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text("中に書いた内容も削除されます。") },
        confirmButton = { UroboeButton(onClick = onConfirm, kind = UroboeButtonKind.Danger) { Text("削除する") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("やめる") } },
    )
}

@Composable
private fun BlockEditor(
    block: MemoBlock,
    memo: Memo,
    fileFor: (Attachment) -> File?,
    onChange: (MemoBlock) -> Unit,
    onPickPlayerMedia: (String) -> Unit,
    onOpenAttachment: (Attachment) -> Unit,
) {
    when (block.type) {
        BlockType.CHECK -> CheckBlockEditor(block, onChange)
        BlockType.TOGGLE -> ToggleBlockEditor(block, onChange)
        BlockType.TABS -> TabsBlockEditor(block, onChange)
        BlockType.CARD -> CardBlockEditor(block, onChange)
        BlockType.COUNTER -> CounterBlockEditor(block, onChange)
        BlockType.CALENDAR -> CalendarBlockEditor(block, onChange)
        BlockType.CELLS -> CellsBlockEditor(block, onChange)
        BlockType.PLAYER -> PlayerBlockEditor(block, memo, fileFor, onChange, onPickPlayerMedia, onOpenAttachment)
        BlockType.PROGRESS -> ProgressBlockEditor(block, onChange)
        BlockType.RATING -> RatingBlockEditor(block, onChange)
        BlockType.MEASURE -> MeasureBlockEditor(block, onChange)
    }
}

/** v0.15.0：進捗バー（0〜100%）。 */
@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun ProgressBlockEditor(block: MemoBlock, onChange: (MemoBlock) -> Unit) {
    Column {
        BlockTextField(
            value = block.title,
            placeholder = "何の進み具合？（例：本の読み進み）",
            onChange = { onChange(block.copy(title = it)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = block.progress.toFloat(),
                onValueChange = { onChange(block.copy(progress = it.toInt().coerceIn(0, 100))) },
                valueRange = 0f..100f,
                modifier = Modifier.weight(1f).semantics { contentDescription = "進み具合" },
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "${block.progress}%",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.End,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (step in listOf(0, 25, 50, 75, 100)) {
                FilterChip(
                    selected = block.progress == step,
                    onClick = { onChange(block.copy(progress = step)) },
                    label = { Text("$step%") },
                )
            }
            val reduced = rememberReduceMotion()
            AnimatedVisibility(
                visible = block.progress == 100,
                enter = if (reduced) androidx.compose.animation.EnterTransition.None else
                    scaleIn(MotionTokens.snappy(), initialScale = 0.8f) + fadeIn(MotionTokens.fastFade()),
                exit = if (reduced) androidx.compose.animation.ExitTransition.None else fadeOut(MotionTokens.fastFade()),
            ) {
                Text(
                    "完了！",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )
            }
        }
    }
}

/** v0.15.0：星の評価（★1〜5）。 */
@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun RatingBlockEditor(block: MemoBlock, onChange: (MemoBlock) -> Unit) {
    Column {
        BlockTextField(
            value = block.title,
            placeholder = "何の評価？（例：読んだ本）",
            onChange = { onChange(block.copy(title = it)) },
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow {
            for (star in 1..5) {
                val reduced = rememberReduceMotion()
                val selected = star <= block.rating
                val scale by animateFloatAsState(
                    targetValue = if (selected) 1.15f else 1f,
                    animationSpec = if (reduced) snap() else MotionTokens.snappy(),
                    label = "starSize",
                )
                val color by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    animationSpec = if (reduced) snap() else MotionTokens.firm(),
                    label = "starColor",
                )
                IconButton(
                    onClick = { onChange(block.copy(rating = star)) },
                    modifier = Modifier.semantics {
                        stateDescription = if (block.rating == 0) "未評価" else "現在の評価は5段階中${block.rating}"
                    },
                ) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = "星${star}に設定",
                        tint = color,
                        modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
                    )
                }
            }
            if (block.rating > 0) {
                Text("${block.rating} / 5", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(12.dp))
                TextButton(onClick = { onChange(block.copy(rating = 0)) }) {
                    Text("クリア", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Text(
                    "星をタップで評価",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** v0.15.0：数値の記録（履歴つき、最新と前回との差が出る）。 */
@Composable
private fun MeasureBlockEditor(block: MemoBlock, onChange: (MemoBlock) -> Unit) {
    var input by rememberSaveable(block.id) { mutableStateOf("") }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BlockTextField(
                value = block.title,
                placeholder = "何を測る？（例：体重）",
                onChange = { onChange(block.copy(title = it)) },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .width(76.dp)
                    .clip(MaterialTheme.shapes.small)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                BlockTextField(
                    value = block.unit,
                    placeholder = "単位",
                    onChange = { v -> onChange(block.copy(unit = v.take(8))) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        val latest = block.measureValues.lastOrNull()
        val previous = block.measureValues.getOrNull(block.measureValues.size - 2)
        if (latest != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Text(
                    MemoLogic.formatMeasure(latest),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (block.unit.isNotBlank()) {
                    Text(
                        " ${block.unit}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 2.dp),
                    )
                }
                if (previous != null) {
                    val delta = latest - previous
                    val deltaText = when {
                        delta > 0 -> "前回より +${MemoLogic.formatMeasure(delta)}"
                        delta < 0 -> "前回より −${MemoLogic.formatMeasure(-delta)}"
                        else -> "前回と同じ"
                    }
                    Text(
                        deltaText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
            if (block.measureValues.size > 1) {
                Text(
                    "これまで：" + block.measureValues.takeLast(5).joinToString(" → ") { MemoLogic.formatMeasure(it) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { v -> input = v.filter { it.isDigit() || it == '.' || it == '-' }.take(12) },
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                ),
                singleLine = true,
                modifier = Modifier.weight(1f),
                placeholder = { Text("数値を入力") },
            )
            Spacer(Modifier.width(8.dp))
            UroboeButton(onClick = {
                val v = input.toDoubleOrNull() ?: return@UroboeButton
                onChange(block.copy(measureValues = (block.measureValues + v).takeLast(50)))
                input = ""
            }) {
                Text("記録する")
            }
        }
        if (block.measureValues.isNotEmpty()) {
            TextButton(onClick = {
                onChange(block.copy(measureValues = block.measureValues.dropLast(1)))
            }) {
                Text("最後の記録を消す", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun CheckBlockEditor(block: MemoBlock, onChange: (MemoBlock) -> Unit) {
    var pendingItem by rememberSaveable { mutableStateOf<Int?>(null) }
    fun remove(index: Int) = onChange(block.copy(items = block.items.filterIndexed { i, _ -> i != index }))
    Column {
        block.items.forEachIndexed { index, item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = item.checked,
                    modifier = Modifier.semantics {
                        contentDescription = item.text.ifBlank { "${index + 1}番目の項目" }
                    },
                    onCheckedChange = { checked ->
                        onChange(block.copy(items = block.items.mapIndexed { i, it ->
                            if (i == index) it.copy(checked = checked) else it
                        }))
                    },

                )
                BlockTextField(
                    value = item.text,
                    placeholder = "項目",
                    onChange = { v ->
                        onChange(block.copy(items = block.items.mapIndexed { i, it ->
                            if (i == index) it.copy(text = v) else it
                        }))
                    },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = {
                    if (item.checked || item.text.isNotBlank()) pendingItem = index else remove(index)
                }) {
                    Icon(Icons.Default.Close, "${index + 1}番目の項目を削除")
                }
            }
        }
        if (block.items.size >= 200) {
            Text("項目は200個までです", style = MaterialTheme.typography.bodySmall)
        } else TextButton(onClick = {
            onChange(block.copy(items = block.items + CheckItem("")))
        }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ActionIcon(ActionIconKind.Plus, LocalContentColor.current)
                Spacer(Modifier.width(4.dp))
                Text("項目を追加", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
    pendingItem?.takeIf { it in block.items.indices }?.let { index ->
        ConfirmBlockRemoval(
            title = "${index + 1}番目の項目を削除しますか？",
            onDismiss = { pendingItem = null },
            onConfirm = { remove(index); pendingItem = null },
        )
    }
}

@Composable
private fun ToggleBlockEditor(block: MemoBlock, onChange: (MemoBlock) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BlockTextField(
            value = block.title,
            placeholder = "ラベル（例：買った？）",
            onChange = { onChange(block.copy(title = it)) },
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = block.switchOn,
            onCheckedChange = { onChange(block.copy(switchOn = it)) },

        )
        Spacer(Modifier.width(6.dp))
        Text(
            if (block.switchOn) "ON" else "OFF",
            style = MaterialTheme.typography.labelLarge,
            color = if (block.switchOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TabsBlockEditor(block: MemoBlock, onChange: (MemoBlock) -> Unit) {
    val selected = block.selectedTab.coerceIn(0, (block.tabs.size - 1).coerceAtLeast(0))
    var pendingTab by rememberSaveable { mutableStateOf<Int?>(null) }
    Column {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            block.tabs.forEachIndexed { index, tab ->
                val isSel = index == selected
                FilterChip(
                    selected = isSel,
                    onClick = { onChange(block.copy(selectedTab = index)) },
                    label = { Text(tab.title.ifBlank { "タブ${index + 1}" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
            }
            if (block.tabs.size < 5) {
                TextButton(onClick = {
                    onChange(block.copy(
                        tabs = block.tabs + TabItem("タブ${block.tabs.size + 1}"),
                        selectedTab = block.tabs.size,
                    ))
                }) { Text("＋ タブ") }
            }
        }
        Spacer(Modifier.height(10.dp))
        val tab = block.tabs.getOrNull(selected)
        if (tab != null) {
            BlockTextField(
                value = tab.title,
                placeholder = "タブの名前",
                bold = true,
                onChange = { v ->
                    onChange(block.copy(tabs = block.tabs.mapIndexed { i, t ->
                        if (i == selected) t.copy(title = v) else t
                    }))
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            BlockTextField(
                value = tab.text,
                placeholder = "このタブの中身",
                onChange = { v ->
                    onChange(block.copy(tabs = block.tabs.mapIndexed { i, t ->
                        if (i == selected) t.copy(text = v) else t
                    }))
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (block.tabs.size > 1) {
                TextButton(onClick = { pendingTab = selected }) { Text("このタブを削除", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
    val removeIndex = pendingTab
    if (removeIndex != null && removeIndex in block.tabs.indices && block.tabs.size > 1) {
        ConfirmBlockRemoval(
            title = "このタブを削除しますか？",
            onDismiss = { pendingTab = null },
            onConfirm = {
                val next = block.tabs.filterIndexed { index, _ -> index != removeIndex }
                onChange(block.copy(tabs = next, selectedTab = removeIndex.coerceAtMost(next.lastIndex)))
                pendingTab = null
            },
        )
    }
}

@Composable
private fun CardBlockEditor(block: MemoBlock, onChange: (MemoBlock) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(12.dp),
    ) {
        BlockTextField(
            value = block.title,
            placeholder = "カードの題",
            bold = true,
            onChange = { onChange(block.copy(title = it)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        BlockTextField(
            value = block.text,
            placeholder = "カードの中身",
            onChange = { onChange(block.copy(text = it)) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CounterStepButton(icon: ActionIconKind, label: String, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = label }) {
        ActionIcon(icon, LocalContentColor.current)
    }
}

@Composable
private fun CounterBlockEditor(block: MemoBlock, onChange: (MemoBlock) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BlockTextField(
            value = block.title,
            placeholder = "何を数える？",
            onChange = { onChange(block.copy(title = it)) },
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        CounterStepButton(ActionIconKind.Minus, "減らす") {
            onChange(block.copy(count = (block.count - 1).coerceAtLeast(-999)))
        }
        ChangingValue(block.count) { count ->
            Text(
                count.toString(),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
        }
        CounterStepButton(ActionIconKind.Plus, "増やす") {
            onChange(block.copy(count = (block.count + 1).coerceAtMost(9999)))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarBlockEditor(block: MemoBlock, onChange: (MemoBlock) -> Unit) {
    val selected = remember(block.selectedDate) {
        runCatching { block.selectedDate?.let { LocalDate.parse(it) } }.getOrNull()
    }
    var month by remember(block.id) {
        mutableStateOf(YearMonth.from(selected ?: LocalDate.now()))
    }
    val formatter = remember { DateTimeFormatter.ofPattern("yyyy年M月") }
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { month = month.minusMonths(1) }) { Text("‹", modifier = Modifier.clearAndSetSemantics { contentDescription = "前の月" }, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary) }
            ChangingValue(month, Modifier.weight(1f), horizontal = true) { displayed ->
                Text(
                    displayed.format(formatter),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
            TextButton(onClick = { month = month.plusMonths(1) }) { Text("›", modifier = Modifier.clearAndSetSemantics { contentDescription = "次の月" }, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary) }
        }
        val today = LocalDate.now()
        val weekdays = listOf("日", "月", "火", "水", "木", "金", "土")
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val minCell = maxOf(48.dp, 32.dp * LocalDensity.current.fontScale)
            val compact = maxWidth < minCell * 7
            val columns = if (compact) (maxWidth / minCell).toInt().coerceIn(1, 6) else 7
            val first = month.atDay(1)
            val blanks = if (compact) 0 else first.dayOfWeek.value % 7
            Column {
                if (!compact) {
                    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
                        for (day in weekdays) {
                            Text(day, Modifier.weight(1f), textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                val total = blanks + month.lengthOfMonth()
                for (start in 0 until total step columns) {
                    Row(Modifier.fillMaxWidth()) {
                        repeat(columns) { column ->
                            val day = start + column - blanks + 1
                            if (day !in 1..month.lengthOfMonth()) {
                                Spacer(Modifier.weight(1f))
                            } else {
                                val date = month.atDay(day)
                                val weekday = weekdays[date.dayOfWeek.value % 7]
                                val chosen = date == selected
                                val label = "${date.year}年${date.monthValue}月${day}日${weekday}曜日" +
                                    if (date == today) "、今日" else ""
                                Column(
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        .clip(MaterialTheme.shapes.medium)
                                        .background(if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                        .selectable(chosen, role = Role.RadioButton) {
                                            onChange(block.copy(selectedDate = date.toString()))
                                        }
                                        .semantics { contentDescription = label },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    val color = when {
                                        chosen -> MaterialTheme.colorScheme.onPrimary
                                        date.dayOfWeek.value == 7 -> MaterialTheme.colorScheme.error
                                        date.dayOfWeek.value == 6 -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                    Text(day.toString(), Modifier.clearAndSetSemantics {}, color = color,
                                        style = MaterialTheme.typography.bodyMedium)
                                    if (compact) Text(weekday, Modifier.clearAndSetSemantics {}, color = color,
                                        style = MaterialTheme.typography.labelSmall)
                                    if (date == today) Box(Modifier.size(5.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape).background(color))
                                }
                            }
                        }
                    }
                }
            }
        }
        if (selected != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "選んだ日：${selected.year}/${selected.monthValue}/${selected.dayOfMonth}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onChange(block.copy(selectedDate = null)) }) {
                    Text("外す", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            Text(
                "日をタップすると、その日を選べます",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CellsBlockEditor(block: MemoBlock, onChange: (MemoBlock) -> Unit) {
    var pendingRow by rememberSaveable { mutableStateOf<Int?>(null) }
    val rows = block.cells
    fun remove(index: Int) = onChange(block.copy(cells = rows.filterIndexed { ri, _ -> ri != index }))
    pendingRow?.takeIf { it in rows.indices && rows.size > 1 }?.let { index ->
        ConfirmBlockRemoval(
            title = "${index + 1}行目を削除しますか？",
            onDismiss = { pendingRow = null },
            onConfirm = { remove(index); pendingRow = null },
        )
    }
    val cols = rows.maxOfOrNull { it.size } ?: 0
    Column {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val tableWidth = maxOf(maxWidth, 96.dp * cols + if (rows.size > 1) 52.dp else 0.dp)
            Column(Modifier.horizontalScroll(rememberScrollState()).width(tableWidth)) {
                rows.forEachIndexed { r, row ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        row.forEachIndexed { c, cell ->
                            Box(
                                Modifier
                                    .weight(1f)
                                    .padding(vertical = 2.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                BlockTextField(
                                    value = cell,
                                    placeholder = "",
                                    onChange = { v ->
                                        onChange(block.copy(cells = rows.mapIndexed { ri, rrow ->
                                            if (ri == r) rrow.mapIndexed { ci, cv -> if (ci == c) v else cv } else rrow
                                        }))
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        .semantics { contentDescription = "${r + 1}行${c + 1}列" },
                                )
                            }
                        }
                        // v0.14.0：行ごとの削除（末尾までスクロールしなくても消せる）
                        if (rows.size > 1) {
                            IconButton(onClick = {
                                if (row.any { it.isNotBlank() }) pendingRow = r else remove(r)
                            }) {
                                Icon(Icons.Default.Close, "${r + 1}行目を削除")
                            }
                        }
                    }
                }
            }
        }
        FlowRow {
            if (rows.size < 8) {
                TextButton(onClick = {
                    onChange(block.copy(cells = rows + listOf(List(cols.coerceAtLeast(1)) { "" })))
                }) { Text("＋ 行", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) }
            }
            if (cols in 1..3) {
                TextButton(onClick = {
                    onChange(block.copy(cells = rows.map { it + "" }))
                }) { Text("＋ 列", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

@Composable
private fun PlayerBlockEditor(
    block: MemoBlock,
    memo: Memo,
    fileFor: (Attachment) -> File?,
    onChange: (MemoBlock) -> Unit,
    onPickPlayerMedia: (String) -> Unit,
    onOpenAttachment: (Attachment) -> Unit,
) {
    val attachment = memo.attachments.firstOrNull { it.id == block.attachmentId }
    Column {
        BlockTextField(
            value = block.title,
            placeholder = "プレイヤーの名前（任意）",
            onChange = { onChange(block.copy(title = it)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        if (attachment == null) {
            UroboeButton(
                onClick = { onPickPlayerMedia(block.id) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ActionIcon(ActionIconKind.File, LocalContentColor.current)
                    Spacer(Modifier.width(6.dp))
                    Text("音声・動画ファイルを選ぶ")
                }
            }
            Text(
                "選んだファイルは添付としてこのメモに保存されます",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                attachment.fileName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            val file = fileFor(attachment)
            when {
                attachment.isAudio && file != null -> AudioPlayerControls(file)
                attachment.isVideo && file != null -> VideoPlayerView(file)
                else -> UroboeButton(
                    onClick = { onOpenAttachment(attachment) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ActionIcon(ActionIconKind.BlockPlay, LocalContentColor.current)
                        Spacer(Modifier.width(6.dp))
                        Text("開いて再生する")
                    }
                }
            }
            TextButton(onClick = { onPickPlayerMedia(block.id) }) {
                Text("別のファイルに変える", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** v0.9.0：音声プレイヤー（再生／一時停止＋シークバー）。 */
@Composable
private fun AudioPlayerControls(file: File) {
    var player by remember(file.absolutePath) { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember(file.absolutePath) { mutableStateOf(false) }
    var positionMs by remember(file.absolutePath) { mutableIntStateOf(0) }
    var durationMs by remember(file.absolutePath) { mutableIntStateOf(0) }

    var failed by remember(file.absolutePath) { mutableStateOf(false) }
    val lifecycle = (LocalActivity.current as? LifecycleOwner)?.lifecycle
    DisposableEffect(file.absolutePath, lifecycle) {
        val released = java.util.concurrent.atomic.AtomicBoolean(false)
        val media = MediaPlayer()
        media.setOnPreparedListener {
            if (released.get()) return@setOnPreparedListener
            player = it
            durationMs = runCatching { it.duration.coerceAtLeast(0) }.getOrDefault(0)
        }
        media.setOnErrorListener { _, _, _ ->
            if (released.get()) return@setOnErrorListener true
            failed = true
            playing = false
            player = null
            true
        }
        media.setOnCompletionListener {
            if (released.get()) return@setOnCompletionListener
            playing = false
            positionMs = 0
            runCatching { it.seekTo(0) }
        }
        runCatching {
            media.setDataSource(file.absolutePath)
            media.prepareAsync()
        }.onFailure { failed = true }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !released.get()) {
                runCatching { if (media.isPlaying) media.pause() }
                playing = false
            }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            released.set(true)
            lifecycle?.removeObserver(observer)
            media.setOnPreparedListener(null)
            media.setOnErrorListener(null)
            media.setOnCompletionListener(null)
            runCatching { media.release() }
            player = null
        }
    }
    LaunchedEffect(playing) {
        while (playing) {
            positionMs = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
            delay(300)
        }
    }
    fun fmt(ms: Int): String {
        val s = ms / 1000
        return "%d:%02d".format(s / 60, s % 60)
    }
    if (failed) {
        Text("この音声を再生できませんでした", color = MaterialTheme.colorScheme.error)
        return
    }
    val label = if (playing) "一時停止" else "再生"
    Row(verticalAlignment = Alignment.CenterVertically) {
        UroboeButton(
            onClick = {
                val mp = player ?: return@UroboeButton
                runCatching {
                    if (playing) mp.pause() else mp.start()
                    playing = !playing
                }.onFailure { failed = true; playing = false }
            },
            enabled = player != null,
            modifier = Modifier.semantics { contentDescription = label },
        ) {
            Text(if (playing) "❚❚" else "▶", style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.width(10.dp))
        Slider(
            value = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
            onValueChange = { frac ->
                val mp = player ?: return@Slider
                if (durationMs > 0) {
                    val target = (frac * durationMs).toInt()
                    runCatching { mp.seekTo(target) }
                    positionMs = target
                }
            },
            modifier = Modifier.weight(1f).semantics { contentDescription = "再生位置" },
            enabled = player != null,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "${fmt(positionMs)} / ${fmt(durationMs)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** v0.9.0：動画プレイヤー（VideoView＋標準コントローラー）。 */
@Composable
private fun VideoPlayerView(file: File) {
    var failed by remember(file.absolutePath) { mutableStateOf(false) }
    var viewRef by remember(file.absolutePath) { mutableStateOf<VideoView?>(null) }
    val lifecycle = (LocalActivity.current as? LifecycleOwner)?.lifecycle
    DisposableEffect(file.absolutePath, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) runCatching { viewRef?.pause() }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
            viewRef?.let { view ->
                runCatching {
                    view.setOnErrorListener(null)
                    view.setMediaController(null)
                    view.stopPlayback()
                }
            }
        }
    }
    if (failed) {
        Text("この動画を再生できませんでした", color = MaterialTheme.colorScheme.error)
        return
    }
    key(file.absolutePath) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setOnErrorListener { _, _, _ ->
                        failed = true
                        true
                    }
                    val controller = MediaController(ctx)
                    controller.setAnchorView(this)
                    setMediaController(controller)
                    setVideoPath(file.absolutePath)
                    viewRef = this
                }
            },
            onRelease = { view ->
                runCatching {
                    view.setOnErrorListener(null)
                    view.setMediaController(null)
                    view.stopPlayback()
                }
            },
            modifier = Modifier.fillMaxWidth().height(210.dp).clip(MaterialTheme.shapes.medium).background(MaterialTheme.colorScheme.onSurface),
        )
    }
}
