package app.uroboe

import android.media.MediaPlayer
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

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
                    .clip(RoundedCornerShape(999.dp))
                    .background(Palette.AccentBg)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    block.summary,
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.Accent,
                    maxLines = 1,
                )
            }
        }
        if (memo.blocks.size > 3) {
            Text(
                "＋${memo.blocks.size - 3}",
                style = MaterialTheme.typography.labelMedium,
                color = Palette.InkSoft,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

// v0.19.0：ダークモードで色が固定されないよう、読む時点の Palette を引く getter にする
private val blockFieldStyle get() = TextStyle(fontSize = 15.sp, color = Palette.Ink, lineHeight = 22.sp)
private val blockHintColor get() = Palette.InkSoft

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
        textStyle = if (bold) blockFieldStyle.copy(fontWeight = FontWeight.Bold) else blockFieldStyle,
        cursorBrush = SolidColor(Palette.Accent),
        modifier = modifier,
        decorationBox = { inner ->
            if (value.isEmpty()) {
                Text(placeholder, fontSize = 15.sp, color = blockHintColor)
            }
            inner()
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
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Palette.CardWhite)
            .border(1.dp, Palette.Line, RoundedCornerShape(14.dp))
            .padding(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ActionIcon(blockIconKind(block.type), Palette.Accent)
            Spacer(Modifier.width(6.dp))
            Text(
                MemoLogic.blockTypeLabel(block.type),
                style = MaterialTheme.typography.titleSmall,
                color = Palette.Accent,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDelete) {
                Text("削除", color = Palette.Orange, fontSize = 12.5.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        content()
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
    // v0.16.0（本人指示）：写真／ファイル／ブロック追加はアイコンのみで一列に並べる。
    // 両方渡されたときだけ、その一列（AddActionsRow）をこのセクションの末尾に出す。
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
                onAddPhoto = onAddPhoto,
                onAddFile = onAddFile,
                onAddBlock = { type ->
                    if (blocks.size < 40) onBlocksChange(blocks + MemoLogic.newBlock(type, onNewBlockId()))
                },
            )
            Spacer(Modifier.height(10.dp))
        }
        for (block in blocks) {
            key(block.id) {
                BlockShell(block = block, onDelete = { blockToDelete = block.id }) {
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
        if (onAddPhoto == null || onAddFile == null) {
            BlockAddButton("部品を追加") { type ->
                if (blocks.size < 40) onBlocksChange(blocks + MemoLogic.newBlock(type, onNewBlockId()))
            }
        }
        if (blocks.size >= 40) {
            Text("部品は40個までです。今あるものは、そのまま残せます。", color = Palette.InkSoft, style = MaterialTheme.typography.bodySmall)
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
                    ActionIcon(ActionIconKind.Plus, Palette.InkSoft)
                    Spacer(Modifier.width(6.dp))
                    Text(label, color = Palette.InkSoft, fontSize = 13.sp)
                }
            }
        } else {
            UroboeButton(
                onClick = { menuOpen = true },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ActionIcon(ActionIconKind.Plus, Palette.Accent)
                    Spacer(Modifier.width(6.dp))
                    Text(label, color = Palette.Accent)
                }
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            for (type in BlockType.entries) {
                DropdownMenuItem(
                    text = { Text(MemoLogic.blockTypeLabel(type)) },
                    leadingIcon = { ActionIcon(blockIconKind(type), Palette.Accent) },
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
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val pad = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
    @Composable
    fun labeled(icon: ActionIconKind, label: String) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ActionIcon(icon, Palette.Accent)
            Spacer(Modifier.height(2.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Palette.Accent)
        }
    }
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        UroboeButton(
            onClick = onAddPhoto,
            contentPadding = pad,
            modifier = Modifier.weight(1f).semantics { contentDescription = "写真を追加" },
        ) {
            labeled(ActionIconKind.Photo, "写真")
        }
        UroboeButton(
            onClick = onAddFile,
            contentPadding = pad,
            modifier = Modifier.weight(1f).semantics { contentDescription = "ファイルを追加" },
        ) {
            labeled(ActionIconKind.File, "ファイル")
        }
        Box(Modifier.weight(1f)) {
            UroboeButton(
                onClick = { menuOpen = true },
                contentPadding = pad,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "部品を追加" },
            ) {
                labeled(ActionIconKind.Plus, "部品")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                for (type in BlockType.entries) {
                    DropdownMenuItem(
                        text = { Text(MemoLogic.blockTypeLabel(type)) },
                        leadingIcon = { ActionIcon(blockIconKind(type), Palette.Accent) },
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
        confirmButton = { UroboeButton(onClick = onConfirm, kind = UroboeButtonKind.Danger) { Text("削除する", fontWeight = FontWeight.Bold) } },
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
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Palette.Accent,
                modifier = Modifier.width(64.dp),
                textAlign = TextAlign.End,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (step in listOf(0, 25, 50, 75, 100)) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (block.progress == step) Palette.Accent else Palette.AccentBg)
                        .clickable { onChange(block.copy(progress = step)) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        "$step%",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (block.progress == step) Palette.CardWhite else Palette.Accent,
                    )
                }
            }
            if (block.progress == 100) {
                Text(
                    "完了！",
                    style = MaterialTheme.typography.labelLarge,
                    color = Palette.Accent,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                )
            }
        }
    }
}

/** v0.15.0：星の評価（★1〜5）。 */
@Composable
private fun RatingBlockEditor(block: MemoBlock, onChange: (MemoBlock) -> Unit) {
    Column {
        BlockTextField(
            value = block.title,
            placeholder = "何の評価？（例：読んだ本）",
            onChange = { onChange(block.copy(title = it)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            for (star in 1..5) {
                val filled = star <= block.rating
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onChange(block.copy(rating = star)) }
                        .semantics { contentDescription = "星$star" },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (filled) "★" else "☆",
                        fontSize = 30.sp,
                        color = if (filled) Palette.Orange else Palette.InkSoft,
                    )
                }
            }
            if (block.rating > 0) {
                TextButton(onClick = { onChange(block.copy(rating = 0)) }) {
                    Text("クリア", color = Palette.InkSoft, fontSize = 12.5.sp)
                }
            } else {
                Text(
                    "星をタップで評価",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.InkSoft,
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
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, Palette.Line, RoundedCornerShape(8.dp))
                    .background(Palette.Paper)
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
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Palette.Accent,
                )
                if (block.unit.isNotBlank()) {
                    Text(
                        " ${block.unit}",
                        fontSize = 15.sp,
                        color = Palette.InkSoft,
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
                        color = Palette.InkSoft,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
            if (block.measureValues.size > 1) {
                Text(
                    "これまで：" + block.measureValues.takeLast(5).joinToString(" → ") { MemoLogic.formatMeasure(it) },
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.InkSoft,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, Palette.Line, RoundedCornerShape(8.dp))
                    .background(Palette.Paper)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                BasicTextField(
                    value = input,
                    onValueChange = { v -> input = v.filter { it.isDigit() || it == '.' || it == '-' }.take(12) },
                    textStyle = TextStyle(fontSize = 17.sp, color = Palette.Ink),
                    cursorBrush = SolidColor(Palette.Accent),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (input.isEmpty()) {
                            Text("数値を入力", fontSize = 15.sp, color = blockHintColor)
                        }
                        inner()
                    },
                )
            }
            Spacer(Modifier.width(8.dp))
            UroboeButton(onClick = {
                val v = input.toDoubleOrNull() ?: return@UroboeButton
                onChange(block.copy(measureValues = (block.measureValues + v).takeLast(50)))
                input = ""
            }) {
                Text("記録する", color = Palette.Accent)
            }
        }
        if (block.measureValues.isNotEmpty()) {
            TextButton(onClick = {
                onChange(block.copy(measureValues = block.measureValues.dropLast(1)))
            }) {
                Text("最後の記録を消す", color = Palette.InkSoft, fontSize = 12.5.sp)
            }
        }
    }
}

@Composable
private fun CheckBlockEditor(block: MemoBlock, onChange: (MemoBlock) -> Unit) {
    Column {
        block.items.forEachIndexed { index, item ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = item.checked,
                    onCheckedChange = { checked ->
                        onChange(block.copy(items = block.items.mapIndexed { i, it ->
                            if (i == index) it.copy(checked = checked) else it
                        }))
                    },
                    colors = CheckboxDefaults.colors(checkedColor = Palette.Accent),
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
                // v0.14.0：消す場所を大きく（40dp）して押しやすく
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            onChange(block.copy(items = block.items.filterIndexed { i, _ -> i != index }))
                        }
                        .semantics { contentDescription = "この項目を削除" },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("×", color = Palette.InkSoft, fontSize = 18.sp)
                }
            }
        }
        TextButton(onClick = {
            if (block.items.size < 200) onChange(block.copy(items = block.items + CheckItem("")))
        }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ActionIcon(ActionIconKind.Plus, Palette.Accent)
                Spacer(Modifier.width(4.dp))
                Text("項目を追加", color = Palette.Accent, fontSize = 13.sp)
            }
        }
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
            colors = SwitchDefaults.colors(
                checkedThumbColor = Palette.CardWhite,
                checkedTrackColor = Palette.Accent,
            ),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            if (block.switchOn) "ON" else "OFF",
            style = MaterialTheme.typography.labelLarge,
            color = if (block.switchOn) Palette.Accent else Palette.InkSoft,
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
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isSel) Palette.Accent else Palette.AccentBg)
                        .selectable(selected = isSel, role = Role.Tab) { onChange(block.copy(selectedTab = index)) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        tab.title.ifBlank { "タブ${index + 1}" },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSel) Palette.CardWhite else Palette.Accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (block.tabs.size < 5) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Palette.AccentBg)
                        .clickable {
                            onChange(block.copy(
                                tabs = block.tabs + TabItem("タブ${block.tabs.size + 1}"),
                                selectedTab = block.tabs.size,
                            ))
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text("＋ タブ", style = MaterialTheme.typography.labelLarge, color = Palette.Accent)
                }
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
                TextButton(onClick = { pendingTab = selected }) { Text("このタブを削除", color = Palette.Orange, fontSize = 12.5.sp) }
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
            .clip(RoundedCornerShape(12.dp))
            .background(Palette.AccentBg)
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
    // v0.14.0：四角いボタンから、押す場所が分かりやすい丸ボタン（44dp）へ
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Palette.AccentBg)
            .clickable { onClick() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        ActionIcon(icon, Palette.Accent)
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
        Text(
            "${block.count}",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = Palette.Accent,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(64.dp),
        )
        CounterStepButton(ActionIconKind.Plus, "増やす") {
            onChange(block.copy(count = (block.count + 1).coerceAtMost(9999)))
        }
    }
}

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
            TextButton(onClick = { month = month.minusMonths(1) }) { Text("‹", fontSize = 20.sp, color = Palette.Accent) }
            Text(
                month.format(formatter),
                style = MaterialTheme.typography.titleMedium,
                color = Palette.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { month = month.plusMonths(1) }) { Text("›", fontSize = 20.sp, color = Palette.Accent) }
        }
        Row(Modifier.fillMaxWidth()) {
            // v0.14.0：曜日にも色を付ける（日＝橙、土＝紫、その他＝薄インク）
            listOf("日", "月", "火", "水", "木", "金", "土").forEachIndexed { i, dow ->
                Text(
                    dow,
                    style = MaterialTheme.typography.bodySmall,
                    color = when (i) {
                        0 -> Palette.Orange
                        6 -> Palette.Accent
                        else -> Palette.InkSoft
                    },
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        val firstDay = month.atDay(1)
        // 日曜始まり：DayOfWeek は月=1..日=7 なので日曜は 0 へ寄せる
        val leadBlanks = firstDay.dayOfWeek.value % 7
        val days = (1..month.lengthOfMonth()).toList()
        val cells: List<Int?> = List(leadBlanks) { null } + days
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                for (cell in week) {
                    if (cell == null) {
                        Spacer(Modifier.weight(1f).height(48.dp))
                    } else {
                        val date = month.atDay(cell)
                        val isSel = date == selected
                        val isToday = date == LocalDate.now()
                        Box(
                            Modifier
                                .weight(1f)
                                .height(48.dp)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (isSel) Palette.Accent else Palette.Paper)
                                .clickable {
                                    onChange(block.copy(selectedDate = date.toString()))
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "$cell",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isSel) Palette.CardWhite else Palette.Ink,
                                    fontWeight = if (isSel || isToday) FontWeight.Bold else FontWeight.Normal,
                                )
                                // v0.14.0：今日には小さい丸印を付けて見つけやすく
                                if (isToday) {
                                    Box(
                                        Modifier
                                            .size(5.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (isSel) Palette.CardWhite else Palette.Accent),
                                    )
                                }
                            }
                        }
                    }
                }
                if (week.size < 7) {
                    repeat(7 - week.size) { Spacer(Modifier.weight(1f).height(48.dp)) }
                }
            }
        }
        if (selected != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "選んだ日：${selected.year}/${selected.monthValue}/${selected.dayOfMonth}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.Accent,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onChange(block.copy(selectedDate = null)) }) {
                    Text("外す", color = Palette.Orange, fontSize = 12.5.sp)
                }
            }
        } else {
            Text(
                "日をタップすると、その日を選べます",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.InkSoft,
            )
        }
    }
}

@Composable
private fun CellsBlockEditor(block: MemoBlock, onChange: (MemoBlock) -> Unit) {
    val rows = block.cells
    val cols = rows.maxOfOrNull { it.size } ?: 0
    Column {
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
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.dp, Palette.Line, RoundedCornerShape(6.dp))
                            .background(Palette.Paper)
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
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                // v0.14.0：行ごとの削除（末尾までスクロールしなくても消せる）
                if (rows.size > 1) {
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                onChange(block.copy(cells = rows.filterIndexed { ri, _ -> ri != r }))
                            }
                            .semantics { contentDescription = "この行を削除" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("×", color = Palette.InkSoft, fontSize = 16.sp)
                    }
                }
            }
        }
        Row {
            if (rows.size < 8) {
                TextButton(onClick = {
                    onChange(block.copy(cells = rows + listOf(List(cols.coerceAtLeast(1)) { "" })))
                }) { Text("＋ 行", color = Palette.Accent, fontSize = 13.sp) }
            }
            if (cols in 1..3) {
                TextButton(onClick = {
                    onChange(block.copy(cells = rows.map { it + "" }))
                }) { Text("＋ 列", color = Palette.Accent, fontSize = 13.sp) }
            }
            if (rows.size > 1) {
                TextButton(onClick = {
                    onChange(block.copy(cells = rows.dropLast(1)))
                }) { Text("− 行", color = Palette.InkSoft, fontSize = 13.sp) }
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
                    ActionIcon(ActionIconKind.File, Palette.Accent)
                    Spacer(Modifier.width(6.dp))
                    Text("音声・動画ファイルを選ぶ", color = Palette.Accent)
                }
            }
            Text(
                "選んだファイルは添付としてこのメモに保存されます",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.InkSoft,
            )
        } else {
            Text(
                attachment.fileName,
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.Ink,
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
                        ActionIcon(ActionIconKind.BlockPlay, Palette.Accent)
                        Spacer(Modifier.width(6.dp))
                        Text("開いて再生する", color = Palette.Accent)
                    }
                }
            }
            TextButton(onClick = { onPickPlayerMedia(block.id) }) {
                Text("別のファイルに変える", color = Palette.InkSoft, fontSize = 12.5.sp)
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
        Text("この音声を再生できませんでした", color = Palette.Orange)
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
            Text(if (playing) "❚❚" else "▶", fontSize = 16.sp)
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
            color = Palette.InkSoft,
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
        Text("この動画を再生できませんでした", color = Palette.Orange)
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
            modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(10.dp)).background(Palette.Ink),
        )
    }
}
