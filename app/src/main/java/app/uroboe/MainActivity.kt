package app.uroboe

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ripple
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var storeRef: MemoStore? = null

    override fun onStop() {
        // v0.7.2（S-4）：間引いた保存を、アプリが裏へ回る前に確定させる
        storeRef?.flushPendingSave()
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = androidx.activity.SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT,
            ),
        )
        val store = MemoStoreHolder.get(applicationContext)
        storeRef = store
        Reminder.schedule(applicationContext) // オンのときだけ張り直す（オフなら何もしない）
        setContent {
            UroboeTheme {
                // v0.8.0（M3 Expressive 試行②）：起動ローディング。
                // 初回フレームが 120ms 以内に描けなければ、モーフィング型インジケーターを出す
                // （遅延表示はチラつき防止の定石。人工的な待ち時間は足さない）
                var firstFrameDrawn by remember { mutableStateOf(false) }
                var showStartupLoading by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    val showJob = launch {
                        delay(120)
                        showStartupLoading = true
                    }
                    withFrameNanos { }
                    firstFrameDrawn = true
                    showJob.cancel()
                }
                Box(Modifier.fillMaxSize()) {
                    UroboeApp(store)
                    if (!firstFrameDrawn && showStartupLoading) {
                        Box(
                            Modifier.fillMaxSize().background(Palette.Paper),
                            contentAlignment = Alignment.Center,
                        ) {
                            MorphingLoadingIndicator()
                        }
                    }
                }
            }
        }
    }
}

/**
 * v0.7.1（U-4）：OS の「アニメーションをオフ／動きを減らす」設定への追随。
 * システムのアニメーション倍率が 0 のときは、遷移・段階表示を即時表示に切り替える。
 */
@Composable
internal fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        runCatching {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }.getOrDefault(1f) == 0f
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun UroboeApp(store: MemoStore) {
    val context = LocalContext.current
    // v0.7.0：アプリ全体の触覚フィードバックの入口
    val haptic = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences("uroboe_prefs", Context.MODE_PRIVATE) }
    val data by store.data.collectAsState()
    val coverEnabled by store.coverEnabled.collectAsState()
    // v0.19.0：夕方のお知らせ。オンにする瞬間にだけ通知の許可を尋ねる（拒否されたらオンにしない）
    var reminderOn by remember { mutableStateOf(Reminder.isEnabled(context)) }
    val reminderPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            Reminder.setEnabled(context, true); reminderOn = true
            store.postNotice("夕方のお知らせをオンにしました（忘れかけがある日だけ、1日1回まで）")
        } else {
            store.postNotice("通知が許可されなかったため、オンにしませんでした")
        }
    }
    val toggleReminder = {
        if (reminderOn) {
            Reminder.setEnabled(context, false); reminderOn = false
            store.postNotice("夕方のお知らせをオフにしました")
        } else if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            runCatching { reminderPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        } else {
            Reminder.setEnabled(context, true); reminderOn = true
            store.postNotice("夕方のお知らせをオンにしました（忘れかけがある日だけ、1日1回まで）")
        }
    }
    val notice by store.notice.collectAsState()
    val lastSaveFailed by store.lastSaveFailed.collectAsState()
    var now by remember { mutableStateOf(store.effectiveNow()) }
    var isStarted by remember { mutableStateOf(true) }

    var writeOpen by rememberSaveable { mutableStateOf(false) }
    // v0.9.0：書く画面で作られたメモのID（添付・ブロックの即時保存に必要なので App 側で持つ）
    var writeMemoId by rememberSaveable { mutableStateOf<Long?>(null) }
    var detailId by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmCompleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var completeClosesDetail by rememberSaveable { mutableStateOf(false) }
    var confirmWipe by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showOnboarding by rememberSaveable { mutableStateOf(!prefs.getBoolean("onboarded", false)) }

    val scope = rememberCoroutineScope()
    var fileProgress by remember { mutableStateOf<String?>(null) }
    var fileMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var fileJob by remember { mutableStateOf<Job?>(null) }
    val fileCancelled = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    val resolver = context.applicationContext.contentResolver

    fun cancelFileOperation() {
        fileCancelled.set(true)
        fileJob?.cancel()
        fileJob = null
        fileProgress = null
    }

    fun <T> fileOperation(
        label: String,
        error: String,
        operation: () -> T,
        onFinally: () -> Unit = {},
        onResult: (T) -> Unit = {},
    ) {
        if (fileProgress != null) return
        fileCancelled.set(false)
        fileProgress = label
        fileJob = scope.launch {
            try {
                onResult(withContext(Dispatchers.IO) { operation() })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                fileMessage = error
            } finally {
                onFinally()
                fileProgress = null
                fileJob = null
            }
        }
    }

    fun addAttachments(id: Long?, uris: List<Uri>, draftBody: String = "", playerId: String? = null, draft: Boolean = false) {
        val createdDraftId = java.util.concurrent.atomic.AtomicReference<Long?>(null)
        fileOperation(
            label = "添付を取り込み中",
            error = "ファイルを添付できませんでした",
            operation = {
                importUris(
                    context.applicationContext, store, id, uris, draftBody, playerId,
                    isCancelled = { fileCancelled.get() },
                    onDraftCreated = { createdDraftId.set(it) },
                )
            },
            onFinally = {
                if (draft && writeOpen && writeMemoId == null) {
                    createdDraftId.get()?.let { writeMemoId = it }
                }
            },
        ) { result ->
            if (draft && writeOpen) writeMemoId = result.memoId
            if (result.importedCount < uris.size) {
                fileMessage = if (result.importedCount == 0) {
                    "ファイルを添付できませんでした。ファイルへのアクセスと上限（10件・1件25MB）を確認してください。"
                } else {
                    "${result.importedCount}件を添付しました。一部は読み込めないか、上限（10件・1件25MB）を超えています。"
                }
            }
            now = store.effectiveNow()
        }
    }

    fun openMemoAttachment(attachment: Attachment) {
        if (!openAttachment(context, store.attachmentFile(attachment), attachment.mimeType)) {
            fileMessage = "添付ファイルを開けませんでした"
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) fileOperation("データを書き出し中", "書き出しに失敗しました。空き容量と添付ファイルを確認してください。", {
            checkNotNull(resolver.openOutputStream(uri, "wt")).use { store.writeBackup(it) }
        }) { store.postNotice("添付を含むデータを書き出しました") }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) fileOperation("データを復元中", "このファイルから復元できませんでした。うろぼえのバックアップと添付を確認してください。", {
            checkNotNull(resolver.openInputStream(uri)).use { store.restoreBackup(it) { fileCancelled.get() } }
        }) { restored ->
            store.postNotice(if (restored == 0) "追加できるメモはありませんでした" else "${restored}件のメモを復元しました")
        }
    }

    val detailMemo = detailId?.let { id -> data.memos.firstOrNull { it.id == id } }
    var lastDetailMemo by remember { mutableStateOf<Memo?>(null) }
    SideEffect { if (detailMemo != null) lastDetailMemo = detailMemo }
    LaunchedEffect(detailId, detailMemo) {
        if (detailId != null && detailMemo == null) detailId = null
    }

    // バナー自動消去（別画面にいる間はタイマーを進めず、一覧に戻ってからカウント）
    val onHome = !showOnboarding && !writeOpen && detailMemo == null
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(notice?.id, onHome, isStarted, accessibility) {
        val current = notice
        if (current != null && onHome && isStarted) {
            val undoable = current.snapshot != null
            val baseTimeout = if (undoable) 4500L else 2800L
            delay(accessibility?.calculateRecommendedTimeoutMillis(
                baseTimeout, containsText = true, containsControls = undoable,
            ) ?: baseTimeout)
            store.dismissNotice(current.id)
        }
    }

    val activity = LocalActivity.current as? ComponentActivity
    DisposableEffect(activity) {
        if (activity == null) return@DisposableEffect onDispose { }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    isStarted = true
                    now = store.effectiveNow()
                }
                Lifecycle.Event.ON_RESUME -> {
                    now = store.effectiveNow()
                }
                Lifecycle.Event.ON_STOP -> {
                    isStarted = false
                }
                else -> Unit
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    // フォアグラウンド表示中のみ60秒ごとに画面の経過時刻を更新（ディスク保存は行わない）
    LaunchedEffect(isStarted) {
        while (isStarted) {
            delay(60_000)
            now = store.effectiveNow()
        }
    }

    // v0.7.3：今日の再会（暦の節目）。「今日だけ閉じた」メモは出さない
    val dismissedKeys by store.dismissedKeys.collectAsState()
    val reunion = remember(data.memos, now, dismissedKeys) {
        MemoLogic.reunionOfToday(data.memos, now, dismissed = dismissedKeys)
    }
    // v0.20.0：普通のメモが1週間そのままなら「いつかやる？」と1件だけ聞く（答えるのは1日1回まで）
    val somedayPromptDay by store.somedayPromptDay.collectAsState()
    val somedayPrompt = remember(data.memos, now, somedayPromptDay) {
        val today = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
        MemoLogic.somedayPromptCandidate(data.memos, now, answeredToday = somedayPromptDay == today)
    }
    val longPressUsed = prefs.getBoolean("long_press_used", false)
    val hintUntil = prefs.getLong("long_press_hint_until", 0L).let { stored ->
        if (stored != 0L) stored else {
            val until = System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000
            prefs.edit().putLong("long_press_hint_until", until).apply()
            until
        }
    }
    var showLongPressHint by remember { mutableStateOf(!longPressUsed && System.currentTimeMillis() < hintUntil) }

    // v0.6.0：画面遷移は M3 モーション（フェード＋わずかな横スライド）でつなぐ
    // v0.7.1（U-4）：「動きを減らす」設定時は即時表示に切り替える
    val reduceMotion = rememberReduceMotion()
    // v0.19.0：検索（開いている間だけ有効。閉じると元の並びに戻る）
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val searching = searchOpen && searchQuery.isNotBlank()
    val screenKey = when {
        showOnboarding -> 0
        writeOpen -> 1
        detailMemo != null -> 2
        else -> 3
    }
    Box(Modifier.fillMaxSize().background(Palette.Paper)) {
        // Home stays composed under detail so a back gesture previews the actual list.
        val homeSemantics = if (screenKey == 3) Modifier else Modifier.clearAndSetSemantics {
            invisibleToUser()
        }
        Box(Modifier.fillMaxSize().then(homeSemantics)) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        title = {
                            if (searchOpen) {
                                val searchFocus = remember { FocusRequester() }
                                LaunchedEffect(Unit) { runCatching { searchFocus.requestFocus() } }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it.take(100) },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Palette.Ink),
                                    cursorBrush = androidx.compose.ui.graphics.SolidColor(Palette.Accent),
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        imeAction = androidx.compose.ui.text.input.ImeAction.Search,
                                    ),
                                    modifier = Modifier.fillMaxWidth().focusRequester(searchFocus),
                                    decorationBox = { inner ->
                                        Box(contentAlignment = Alignment.CenterStart) {
                                            if (searchQuery.isEmpty()) {
                                                Text("メモをさがす", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            inner()
                                        }
                                    },
                                )
                            } else {
                                Text("うろぼえ", style = MaterialTheme.typography.headlineSmall)
                            }
                        },
                        actions = {
                            // v0.19.0：検索。分類やタグは作らず、探すときだけ開く小さな入口
                            if (data.memos.isNotEmpty()) {
                                TextButton(onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (searchOpen) { searchQuery = "" }
                                    searchOpen = !searchOpen
                                }) {
                                    Text(if (searchOpen) "とじる" else "検索", color = Palette.Accent)
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Palette.Paper,
                            titleContentColor = Palette.Ink,
                        ),
                    )
                },
                floatingActionButton = {
                    ExtendedFloatingActionButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            writeOpen = true
                        },
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        icon = { Text("＋", fontSize = 20.sp, fontWeight = FontWeight.Bold) },
                        text = { Text("メモを書く", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.semantics { contentDescription = "新しいメモを書く" },
                    )
                },
            ) { padding ->
                Box(Modifier.padding(padding).fillMaxSize()) {
                    SingleScreen(
                        data = data,
                        now = now,
                        saveFailed = lastSaveFailed,
                        // 検索中は再会カードと長押しのヒントを出さない（結果だけを見せる）
                        reunion = if (searching) null else reunion,
                        searchQuery = if (searching) searchQuery else "",
                        attachmentFile = { att -> store.attachmentFile(att) },
                        onReunionRestart = { memo ->
                            store.restartCurve(memo.id)
                            now = store.effectiveNow()
                            store.postNotice("「いつかやる」に入れ直しました（忘れかけた頃にまた浮かびます）", "元に戻す", memo)
                        },
                        somedayPrompt = somedayPrompt,
                        onSomedayPromptAnswer = { memo, accept ->
                            store.answerSomedayPrompt(memo.id, accept)
                            now = store.effectiveNow()
                            if (accept) {
                                store.postNotice("「いつかやる」に入れました（忘れかけた頃に上へ浮かびます）", "元に戻す", memo)
                            }
                        },
                        onReunionDismiss = { memo ->
                            store.dismissReunion(MemoLogic.reunionDismissKey(memo, now))
                        },
                        onOpenDetail = { detailId = it },
                        showLongPressHint = showLongPressHint && !searching,
                        onLongPressUsed = {
                            prefs.edit().putBoolean("long_press_used", true).apply()
                            showLongPressHint = false
                        },
                        onDefer = { memo ->
                            val at = store.effectiveNow()
                            val label = MemoLogic.deferResultLabel(memo, at)
                            store.deferToNextStage(memo.id, at)
                            now = store.effectiveNow()
                            store.postNotice(label, "元に戻す", memo)
                        },
                        onMoveToNormal = { memo ->
                            store.setLowPriority(memo.id, true)
                            now = store.effectiveNow()
                            store.postNotice("普通のメモに戻しました（もう上には浮かびません）", "元に戻す", memo)
                        },
                        onMoveToSomedayBox = { memo ->
                            store.setLowPriority(memo.id, false)
                            now = store.effectiveNow()
                            store.postNotice("「いつかやる」に入れました（忘れかけた頃に上へ浮かびます）", "元に戻す", memo)
                        },
                        onRequestDelete = { memo ->
                            confirmDeleteId = memo.id
                        },
                        onWillDo = { memo ->
                            store.setWillDo(memo.id)
                            now = store.effectiveNow()
                            store.postNotice("「そろそろやる」に決めました", "元に戻す", memo)
                        },
                        onClearWillDo = { memo ->
                            store.clearWillDo(memo.id)
                            now = store.effectiveNow()
                            store.postNotice("固定を外しました（浮上の時期はそのままです）", "元に戻す", memo)
                        },
                        onComplete = { memo ->
                            completeClosesDetail = false
                            confirmCompleteId = memo.id
                        },
                        onWipe = { confirmWipe = true },
                        onAbout = { showAbout = true },
                        coverEnabled = coverEnabled,
                        onToggleCover = { store.setCoverEnabled(!coverEnabled) },
                        reminderEnabled = reminderOn,
                        onToggleReminder = { toggleReminder() },
                        onExport = {
                            runCatching { exportLauncher.launch("uroboe-backup.zip") }
                                .onFailure { fileMessage = "保存先を開けませんでした" }
                        },
                        onRestore = {
                            runCatching { restoreLauncher.launch(arrayOf("application/zip", "application/json", "text/plain", "application/octet-stream")) }
                                .onFailure { fileMessage = "バックアップを選ぶ画面を開けませんでした" }
                        },
                    )
                    // v0.6.0：通知は M3 スナックバーの見た目（暗色面＋明色文字）にし、下からスライドインさせる。
                    // 退場アニメーションのために最後の通知を保持しておく（中身が先に消えると空の箱が下がってしまうため）
                    var lastNotice by remember { mutableStateOf<UndoNotice?>(null) }
                    LaunchedEffect(notice) { if (notice != null) lastNotice = notice }
                    AnimatedVisibility(
                        visible = notice != null,
                        // v0.11.0：スナックバーは割り込まれる動きなのでバネ（snappy）。フェードは fast
                        enter = if (reduceMotion) EnterTransition.None
                            else slideInVertically(MotionTokens.snappy()) { it } + fadeIn(MotionTokens.fastFade()),
                        exit = if (reduceMotion) ExitTransition.None
                            else slideOutVertically(MotionTokens.snappy()) { it } + fadeOut(MotionTokens.fastFade()),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        lastNotice?.let { current ->
                            Surface(
                                modifier = Modifier
                                    .padding(start = 16.dp, end = 16.dp, bottom = 88.dp)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.inverseSurface,
                                shadowElevation = 6.dp,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(
                                        start = 16.dp,
                                        end = if (current.snapshot != null) 8.dp else 16.dp,
                                        top = 8.dp,
                                        bottom = 8.dp,
                                    ),
                                ) {
                                    Text(
                                        current.text,
                                        color = MaterialTheme.colorScheme.inverseOnSurface,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (current.undoLabel != null && current.snapshot != null) {
                                        Spacer(Modifier.width(6.dp))
                                        TextButton(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                if (!store.undoLatestNotice(current.id) && store.lastSaveFailed.value) {
                                                    fileMessage = "取り消しを保存できませんでした"
                                                }
                                                now = store.effectiveNow()
                                            },
                                            // v0.7.1（U-13）：消える前に押しやすいよう高さ48dpを確保する
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                current.undoLabel,
                                                color = MaterialTheme.colorScheme.inversePrimary,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (screenKey != 3) {
            Box(Modifier.matchParentSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            })
        }
        AnimatedContent(
            modifier = Modifier.fillMaxSize(),
            targetState = screenKey,
            transitionSpec = {
                if (reduceMotion) {
                    EnterTransition.None togetherWith ExitTransition.None using SizeTransform(clip = false)
                } else {
                    // v0.11.0（pleasant_motion）：画面遷移は1回再生のイージング。時間はトークン（slow／exit）
                    ((fadeIn(MotionTokens.screenEnterFade()) + slideInHorizontally(MotionTokens.screenEnterOffset()) { it / 10 }) togetherWith
                        fadeOut(MotionTokens.screenExitFade())) using SizeTransform(clip = false)
                }
            },
            label = "screenTransition",
        ) { key ->
            when (key) {
                0 -> OnboardingScreen(
                    onDone = {
                        prefs.edit().putBoolean("onboarded", true).apply()
                        showOnboarding = false
                    },
                    canExitToHome = prefs.getBoolean("onboarded", false),
                    onExit = { showOnboarding = false },
                    onSelectType = { prefs.edit().putInt("user_type", it).apply() },
                )
                // v0.5.1：保存ボタンは廃止し、書く画面も自動保存にした（詳細画面と同方式）
                1 -> WriteScreen(
                    createdId = writeMemoId,
                    onCreatedIdChange = { writeMemoId = it },
                    backHandlerEnabled = screenKey == 1,
                    createdMemo = writeMemoId?.let { id -> data.memos.firstOrNull { it.id == id } },
                    onDismiss = {
                        writeMemoId?.let { store.discardEmptyDraft(it) }
                        store.flushPendingSave()
                        writeOpen = false
                        writeMemoId = null
                        now = store.effectiveNow()
                    },
                    onCreate = { body -> store.addMemo(body).id },
                    onCreateWithBlock = { type ->
                        store.addMemo("", blocks = listOf(MemoLogic.newBlock(type, store.newBlockId()))).id
                    },
                    onUpdate = { id, body -> store.editBody(id, body, null, null) },
                    onDiscardNew = { id -> store.discardEmptyDraft(id, clearBody = true) },
                    attachmentFile = { att -> store.attachmentFile(att) },
                    onImportAttachments = { id, body, uris -> addAttachments(id, uris, body, draft = true) },
                    onRemoveAttachment = { id, att -> store.removeAttachment(id, att.id) },
                    onOpenAttachment = ::openMemoAttachment,
                    onBlocksChange = { id, blocks -> store.updateBlocks(id, blocks) },
                    onNewBlockId = { store.newBlockId() },
                    onImportPlayerMedia = { id, blockId, uri -> addAttachments(id, listOf(uri), playerId = blockId) },
                    coverEnabled = coverEnabled,
                    onRerollCover = { id -> store.rerollCover(id) },
                )
                2 -> (detailMemo ?: lastDetailMemo)?.let { detailMemo ->
                    EditScreen(
                        memo = detailMemo,
                        backHandlerEnabled = screenKey == 2,
                        now = now,
                        onBack = {
                            store.flushPendingSave()
                            detailId = null
                            now = store.effectiveNow()
                        },
                        onEdit = { body, q, a -> store.editBody(detailMemo.id, body, q, a) },
                        attachmentFile = { att -> store.attachmentFile(att) },
                        onImportAttachments = { uris -> addAttachments(detailMemo.id, uris) },
                        onRemoveAttachment = { att -> store.removeAttachment(detailMemo.id, att.id) },
                        onOpenAttachment = ::openMemoAttachment,
                        onBlocksChange = { blocks -> store.updateBlocks(detailMemo.id, blocks) },
                        onNewBlockId = { store.newBlockId() },
                        onImportPlayerMedia = { blockId, uri -> addAttachments(detailMemo.id, listOf(uri), playerId = blockId) },
                        coverEnabled = coverEnabled,
                        onRerollCover = { store.rerollCover(detailMemo.id) },
                        onWillDo = {
                            val snapshot = detailMemo
                            store.setWillDo(detailMemo.id)
                            detailId = null
                            now = store.effectiveNow()
                            // v0.10.2：ボタンの説明文はスナックバー側で伝える（ボタンは1行化した）
                            store.postNotice("「そろそろやる」に決めました（いちばん上に固定されます）", "元に戻す", snapshot)
                        },
                        onClearWillDo = {
                            val snapshot = detailMemo
                            store.clearWillDo(detailMemo.id)
                            detailId = null
                            now = store.effectiveNow()
                            store.postNotice("固定を外しました（浮上の時期はそのままです）", "元に戻す", snapshot)
                        },
                        onDefer = {
                            val snapshot = detailMemo
                            val at = store.effectiveNow()
                            val label = MemoLogic.deferResultLabel(detailMemo, at)
                            store.deferToNextStage(detailMemo.id, at)
                            detailId = null
                            now = store.effectiveNow()
                            store.postNotice(label, "元に戻す", snapshot)
                        },
                        onComplete = {
                            completeClosesDetail = true
                            confirmCompleteId = detailMemo.id
                        },
                        onToggleLowPriority = { lowPriority ->
                            val snapshot = detailMemo
                            store.setLowPriority(detailMemo.id, lowPriority)
                            detailId = null
                            now = store.effectiveNow()
                            if (lowPriority) {
                                store.postNotice("普通のメモに戻しました（もう上には浮かびません）", "元に戻す", snapshot)
                            } else {
                                store.postNotice("「いつかやる」に入れました（忘れかけた頃に上へ浮かびます）", "元に戻す", snapshot)
                            }
                        },
                        onRequestDelete = {
                            confirmDeleteId = detailMemo.id
                        },
                    )
                }
                else -> Box(Modifier.fillMaxSize())
            }
        }
    }

    confirmCompleteId?.let { id ->
        val target = data.memos.firstOrNull { it.id == id }
        AlertDialog(
            onDismissRequest = { confirmCompleteId = null },
            containerColor = Palette.CardWhite,
            title = { Text("「やった」で一覧から消しますか？") },
            text = { Text("一覧から消します。直後なら元に戻せます。") },
            confirmButton = {
                UroboeButton(onClick = {
                    confirmCompleteId = null
                    if (target != null && store.completeMemo(id, "「やった」で片づけました")) {
                        if (completeClosesDetail) detailId = null
                        now = store.effectiveNow()
                    } else if (target != null) {
                        fileMessage = "メモの完了を保存できませんでした"
                    }
                }) { Text("やった", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmCompleteId = null }) { Text("やめる") }
            },
        )
    }

    confirmDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmDeleteId = null },
            containerColor = Palette.CardWhite,
            title = { Text("このメモを削除しますか？") },
            text = { Text("一覧から完全に消えます。元に戻せません。") },
            confirmButton = {
                UroboeButton(
                    kind = UroboeButtonKind.Danger,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (store.deleteNow(id)) {
                            if (detailId == id) detailId = null
                            now = store.effectiveNow()
                        } else {
                            fileMessage = "メモの削除を保存できませんでした"
                        }
                        confirmDeleteId = null
                    }
                ) {
                    Text("削除する", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteId = null }) { Text("やめる") }
            },
        )
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            containerColor = Palette.CardWhite,
            title = { Text("データをすべて消しますか？") },
            text = { Text("すべてのメモと記録が完全に消えます。元に戻せません。") },
            confirmButton = {
                UroboeButton(kind = UroboeButtonKind.Danger, onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (!store.deleteAll()) fileMessage = "データの削除を保存できませんでした"
                    confirmWipe = false
                }) {
                    Text("すべて消す", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmWipe = false }) { Text("やめる") }
            },
        )
    }

    fileProgress?.let { label ->
        AlertDialog(
            onDismissRequest = { cancelFileOperation() },
            title = { Text(label) },
            text = { CircularProgressIndicator() },
            confirmButton = {
                UroboeButton(onClick = { cancelFileOperation() }, kind = UroboeButtonKind.Neutral) { Text("中止") }
            },
        )
    }
    fileMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { fileMessage = null },
            text = { Text(message) },
            confirmButton = { UroboeButton(onClick = { fileMessage = null }) { Text("閉じる") } },
        )
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            containerColor = Palette.CardWhite,
            title = { Text("うろぼえ について") },
            text = {
                Text(
                    "「いつかやろう」を「そろそろやろう」に変えるメモ帳。\nバージョン 0.20.1\n\n" +
                        "書いたメモは、ふつうのメモ帳のように新しい順に並びます。「いつかやる」に入れたメモだけが、忘却曲線に沿って忘れかけた頃に上へ浮かびます。勝手には消えません。\n\n" +
                        "メモには写真やファイルを添付できて、チェックボックス・カウンター・カレンダーなどの部品（ブロック）も置けます。添付はこの端末の中にコピーして保存します。写真や動画のあるメモはそれがサムネになり、無いメモには題名から自動で決まる色と模様の表紙が付きます。表紙はメモを開いて「別のデザインにする」で変えられて、「その他」から全体をオフにもできます。\n\n" +
                        "メモを長押しするとメニューが出て、「いつかやるへ」「やった」などを選べます。浮かんできたメモは「そろそろやる」「まだやらない」「普通のメモへ」も選べます。データはこの端末の中だけにあります。通信はしません。\n\n" +
                        "機種変更やアプリの入れ直しでは、メモは移りません。移したいときは、画面いちばん下の「その他」→「データを書き出す」で控えを保存し、新しい端末の「データを復元する」で戻してください。\n\n" +
                        "アプリを削除（アンインストール）すると、メモもすべて消えます。"
                )
            },
            confirmButton = {
                UroboeButton(onClick = { showAbout = false }) { Text("閉じる") }
            },
            dismissButton = {
                // v0.5：「使い方」はヘッダーから移し、ここから開けるようにした
                TextButton(onClick = { showAbout = false; showOnboarding = true }) { Text("使い方を見る") }
            },
        )
    }
}

/**
 * 新コンセプト「忘れかけた1枚が静かに上へ浮かぶ」を表す共通モチーフ。
 * elevatedTop = true のとき最上段がピンクで浮かび上がる。オンボーディング冒頭では
 * false（浮かぶ前）の段階表現を使う（ART_DIRECTION の段階表現の注記を参照）。
 */
@Composable
private fun FloatingMemoMotif(
    centered: Boolean = true,
    elevatedTop: Boolean = true,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(7.dp),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        // 最上段：浮かび上がる1枚
        Box(
            Modifier
                .width(if (elevatedTop) 164.dp else 148.dp)
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(if (elevatedTop) Palette.Accent else Palette.Ink.copy(alpha = 0.72f))
        )
        // 下の2枚：静かに控えるメモ
        Box(
            Modifier
                .width(132.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Palette.Line)
        )
        Box(
            Modifier
                .width(104.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Palette.Line)
        )
    }
}

@Composable
private fun SectionTitle(
    text: String,
    countLabel: String,
    color: Color = Palette.Accent,
) {
    // v0.5：見出し下のヒント文は整理で削除した
    Row(
        Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            color = color,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(countLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MemoCardShell(
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    containerColor: Color = Palette.CardWhite,
    elevationDp: Float = 1f,
    content: @Composable () -> Unit,
) {
    // v0.7.0：押している間だけ少し沈む「押し感」を付け、触った手応えを返す
    // v0.7.1（U-4）：OS の「動きを減らす」設定時は沈み込みを止める
    val reduceMotion = rememberReduceMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) 0.97f else 1f,
        // v0.11.0：押下は割り込まれるフィードバックなのでバネ firm（行き過ぎゼロでキビキビ戻る）
        animationSpec = MotionTokens.firm(),
        label = "cardPressScale",
    )
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .then(
                if (onClick != null || onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = ripple(),
                        // v0.7.1（U-9）：読み上げでも操作の意味が分かるようラベルを付ける
                        onClickLabel = "詳細を開く",
                        onLongClickLabel = "メニューを開く",
                        onClick = { onClick?.invoke() },
                        onLongClick = onLongClick,
                    )
                } else Modifier
            ),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = elevationDp.dp),
    ) {
        Column(Modifier.padding(13.dp)) { content() }
    }
}

// ---------------- M3 Expressive 試行（v0.8.0） ----------------
// Claude アプリの全面採用事例（Xポスト 2124961333494124589）の棚卸しを受けての最小試行。
// 公式 Expressive API は material3 1.4 系 alpha のため、本体（1.3 系）では
// 実証済みの振る舞い（ExpressiveUI の知見：押下＝形のモーフ、ボタングループのスクイーズ、
// モーフィングローダー）を Compose の基礎部品で再現する。全面適用はせず要所だけ。

/**
 * 試行①：つながったボタングループ。
 * 主ボタンと副ボタンを1つのグループとしてつなげ、押している間は
 * そのボタンが少し広がり（スクイーズ）、角が四角寄りにモーフする。
 * グループ全体の幅は変わらない。動きを減らす設定ではアニメーションを止める。
 */
@Composable
private fun ExpressiveActionGroup(
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String,
    onSecondary: () -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    val primarySource = remember { MutableInteractionSource() }
    val secondarySource = remember { MutableInteractionSource() }
    val primaryPressed by primarySource.collectIsPressedAsState()
    val secondaryPressed by secondarySource.collectIsPressedAsState()

    fun targetWeight(base: Float, pressed: Boolean, otherPressed: Boolean): Float = when {
        reduceMotion -> base
        pressed -> base * 1.15f
        otherPressed -> base * 0.87f
        else -> base
    }
    val primaryWeight by animateFloatAsState(
        targetWeight(1.55f, primaryPressed, secondaryPressed),
        animationSpec = if (reduceMotion) tween(0) else MotionTokens.snappy(), label = "groupPrimaryWeight",
    )
    val secondaryWeight by animateFloatAsState(
        targetWeight(1f, secondaryPressed, primaryPressed),
        animationSpec = if (reduceMotion) tween(0) else MotionTokens.snappy(), label = "groupSecondaryWeight",
    )
    val primaryOuter by animateDpAsState(
        if (primaryPressed && !reduceMotion) 10.dp else 24.dp,
        animationSpec = if (reduceMotion) tween(0) else MotionTokens.snappy(), label = "groupPrimaryCorner",
    )
    val secondaryOuter by animateDpAsState(
        if (secondaryPressed && !reduceMotion) 10.dp else 24.dp,
        animationSpec = if (reduceMotion) tween(0) else MotionTokens.snappy(), label = "groupSecondaryCorner",
    )

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Surface(
            onClick = onPrimary,
            interactionSource = primarySource,
            shape = RoundedCornerShape(
                topStart = primaryOuter, bottomStart = primaryOuter,
                topEnd = 4.dp, bottomEnd = 4.dp,
            ),
            color = Palette.Accent,
            modifier = Modifier.weight(primaryWeight).heightIn(min = 48.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                Text(
                    primaryLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = Palette.OnAccent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Surface(
            onClick = onSecondary,
            interactionSource = secondarySource,
            shape = RoundedCornerShape(
                topStart = 4.dp, bottomStart = 4.dp,
                topEnd = secondaryOuter, bottomEnd = secondaryOuter,
            ),
            color = Palette.CardWhite,
            modifier = Modifier.weight(secondaryWeight).heightIn(min = 48.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                Text(
                    secondaryLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = Palette.InkSoft,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** モーフィングローダーの形サンプル（中心からの半径倍率を角度ごとに返す） */
private fun morphRadius(kind: Int, theta: Double): Double {
    val c = kotlin.math.cos(theta)
    val s = kotlin.math.sin(theta)
    return when (kind) {
        0 -> 1.0 // 円
        1 -> 0.92 / maxOf(kotlin.math.abs(c), kotlin.math.abs(s)) * 0.92 // 角丸四角の近似
        2 -> 1.0 - 0.28 * kotlin.math.cos(3 * theta) * 0.5 - 0.14 // 三角寄り
        3 -> 1.0 / (kotlin.math.abs(c) + kotlin.math.abs(s)) // ひし形
        4 -> 1.0 - 0.16 * kotlin.math.cos(5 * theta) // 五弁の花寄り
        5 -> 0.96 - 0.10 * kotlin.math.cos(2 * theta) // 楕円（ピル寄り）
        else -> 1.0 - 0.20 * kotlin.math.cos(4 * theta) // 四弁
    }.coerceIn(0.55, 1.25)
}

/**
 * 試行②：モーフィング型ローディングインジケーター。
 * Material の LoadingIndicator と同じ発想で、形そのものが次々と姿を変える。
 * 回転と形の変化はわざと位相をずらす（ExpressiveUI の実証知見）。
 * 動きを減らす設定では静止した円にする。
 */
@Composable
fun MorphingLoadingIndicator(modifier: Modifier = Modifier) {
    val reduceMotion = rememberReduceMotion()
    val phase: Float = if (reduceMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "morphLoading")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 7f,
            animationSpec = infiniteRepeatable(tween(4900, easing = LinearEasing), RepeatMode.Restart),
            label = "morphLoadingPhase",
        )
        animated
    }
    Canvas(
        modifier.size(48.dp)
            .semantics { contentDescription = "読み込み中" },
    ) {
        val steps = 48
        val kindFrom = phase.toInt().coerceIn(0, 6)
        val kindTo = (kindFrom + 1) % 7
        val frac = (phase - phase.toInt()).toDouble()
        val rotation = phase * 0.45 // 回転は形の変化より遅く（位相ずらし）
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseR = size.minDimension / 2f * 0.82f
        val path = Path()
        for (i in 0..steps) {
            val theta = (i.toDouble() / steps) * 2.0 * Math.PI + rotation
            val rFrom = morphRadius(kindFrom, theta - rotation)
            val rTo = morphRadius(kindTo, theta - rotation)
            val r = baseR * (rFrom + (rTo - rFrom) * frac)
            val x = cx + (r * kotlin.math.cos(theta)).toFloat()
            val y = cy + (r * kotlin.math.sin(theta)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, color = Palette.Accent)
    }
}

/**
 * v0.7.3：「きょうの再会」カード。暦の節目（100日／半年／○年目の同じ日）を迎えたメモを、
 * 忘却曲線ソートには混ぜず、ホームの一番上に別枠で1件だけ静かに置く。
 * 文面は「戻ってきた」を祝う側に倒し、できていないことを責める要素は置かない。
 */
@Composable
private fun ReunionCard(
    reunion: MemoLogic.Reunion,
    onOpen: () -> Unit,
    onLongClick: () -> Unit,
    onRestart: () -> Unit,
    onDismiss: () -> Unit,
    attachmentFile: (Attachment) -> File? = { null },
    coverEnabled: Boolean = true,
) {
    val memo = reunion.memo
    MemoCardShell(
        onClick = onOpen,
        onLongClick = onLongClick,
        containerColor = Palette.AccentBg,
        elevationDp = 0f,
    ) {
        Row(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Palette.Accent)
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            ) {
                Text(
                    "きょうの再会",
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.OnAccent,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            memo.title,
            style = MaterialTheme.typography.titleMedium,
            color = Palette.Ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (memo.isQuiz) {
            Spacer(Modifier.height(3.dp))
            Text(
                "クイズ形式 ・ 開いて答えを見る",
                style = MaterialTheme.typography.bodySmall,
                color = Palette.InkSoft,
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            reunion.message,
            style = MaterialTheme.typography.bodySmall,
            color = Palette.InkSoft,
        )
        // v0.9.0：再会カードでも添付とブロック要約を見せる
        HomeAttachmentPreview(memo, attachmentFile, coverEnabled)
        BlockSummaryChips(memo)
        Spacer(Modifier.height(8.dp))
        // v0.8.0（M3 Expressive 試行①）：2つの操作をつながったボタングループにする
        ExpressiveActionGroup(
            primaryLabel = "いつかやるに入れ直す",
            onPrimary = onRestart,
            secondaryLabel = "とじる",
            onSecondary = onDismiss,
        )
    }
}

/** v0.19.0：箱（いつかやる）を畳んだときに見せる件数。 */
private const val SOMEDAY_COLLAPSED_COUNT = 6

/**
 * v0.20.0：ホームのメモカード（浮上中／普通のメモ／いつかやる で共通）。
 * [quiet] は「いつかやる」の箱に入っているカード（紙なじみの落ち着いた面・文字を一段小さく）。
 */
@Composable
private fun MemoGridCard(
    memo: Memo,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    pillText: String? = null,
    footer: String? = null,
    quiet: Boolean = false,
    attachmentFile: (Attachment) -> File? = { null },
    coverEnabled: Boolean = true,
) {
    MemoCardShell(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        containerColor = if (quiet) Palette.SomedayCard else Palette.CardWhite,
        elevationDp = if (quiet) 0f else 1f,
    ) {
        // v0.5：経過日数は整理で削除。ピルがある時だけ右上に出す
        if (pillText != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        pillText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
        }
        Text(
            memo.title,
            style = if (quiet) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        // v0.4.2（B-2修正）：プレビューは題名（最初の空でない行）を除いた残りを表示し、1行目の二重表示を防ぐ
        val previewBody = if (memo.isQuiz) "" else memo.body.lineSequence()
            .dropWhile { it.isBlank() }
            .drop(1)
            .joinToString("\n")
            .trim()
        if (previewBody.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                previewBody,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // v0.5.3：二列化で横幅が狭いため、本文は3行（箱の中は2行）まで出す
                maxLines = if (quiet) 2 else 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (memo.isQuiz) {
            Spacer(Modifier.height(3.dp))
            Text(
                // v0.7.1（U-8）：実挙動（開いた先で答えを表示）に文言を合わせる
                "クイズ形式 ・ 開いて答えを見る",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (footer != null) {
            Spacer(Modifier.height(3.dp))
            Text(
                footer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // v0.9.0：添付プレビューとブロック要約
        HomeAttachmentPreview(memo, attachmentFile, coverEnabled)
        BlockSummaryChips(memo)
    }
}

/**
 * v0.20.0：普通のメモが1週間そのままのとき、「いつかやる？」と1件だけ聞くカード。
 * 責めずに選ばせる。どちらを選んでも、そのメモには二度聞かない。
 */
@Composable
private fun SomedayPromptCard(
    memo: Memo,
    now: Long,
    onOpen: () -> Unit,
    onLongClick: () -> Unit,
    onAccept: () -> Unit,
    onKeep: () -> Unit,
) {
    MemoCardShell(
        onClick = onOpen,
        onLongClick = onLongClick,
        containerColor = Palette.AccentBg,
        elevationDp = 0f,
    ) {
        Row(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Palette.Accent)
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            ) {
                Text("いつかやる？", style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            memo.title,
            style = MaterialTheme.typography.titleMedium,
            color = Palette.Ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            MemoLogic.normalElapsedLabel(memo, now) + "メモです。いつかやるなら、忘れかけた頃に上へ出します。",
            style = MaterialTheme.typography.bodySmall,
            color = Palette.InkSoft,
        )
        Spacer(Modifier.height(8.dp))
        ExpressiveActionGroup(
            primaryLabel = "いつかやるへ",
            onPrimary = onAccept,
            secondaryLabel = "このまま",
            onSecondary = onKeep,
        )
    }
}

// ---------------- 単一画面（上部＝そろそろやろう、メモ＝新しい順、いつかやる＝忘却曲線順） ----------------

@Composable
fun MenuActionRow(
    text: String,
    caption: String,
    // v0.8.2：各アクション専用の線アイコン（本人の希望）。色は見出し文字と揃える
    icon: ActionIconKind,
    primary: Boolean = false,
    danger: Boolean = false,
    // v0.7.1（U-3）：触覚は詳細画面の同じ操作と重さを揃える（「やった」は重い側）
    hapticType: HapticFeedbackType = HapticFeedbackType.TextHandleMove,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptic.performHapticFeedback(hapticType)
            onClick()
        },
        shape = MaterialTheme.shapes.large,
        color = when {
            danger -> MaterialTheme.colorScheme.errorContainer
            primary -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        val titleColor = when {
            danger -> MaterialTheme.colorScheme.onErrorContainer
            primary -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        }
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionIcon(icon, titleColor)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(text, style = MaterialTheme.typography.labelLarge, color = titleColor)
                Text(
                    caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SingleScreen(
    data: StoreData,
    now: Long,
    saveFailed: Boolean,
    reunion: MemoLogic.Reunion? = null,
    // v0.9.0：添付の実ファイル解決（テストでは差し替え可能）
    attachmentFile: (Attachment) -> File? = { null },
    onReunionRestart: (Memo) -> Unit = {},
    onReunionDismiss: (Memo) -> Unit = {},
    // v0.20.0：「いつかやる？」の提案（無ければ null）と、その答え（true＝いつかやるへ）
    somedayPrompt: Memo? = null,
    onSomedayPromptAnswer: (Memo, Boolean) -> Unit = { _, _ -> },
    onOpenDetail: (Long) -> Unit,
    onDefer: (Memo) -> Unit,
    onMoveToNormal: (Memo) -> Unit,
    onMoveToSomedayBox: (Memo) -> Unit,
    onRequestDelete: (Memo) -> Unit,
    onWillDo: (Memo) -> Unit,
    onClearWillDo: (Memo) -> Unit = {},
    onComplete: (Memo) -> Unit,
    showLongPressHint: Boolean = false,
    onLongPressUsed: () -> Unit = {},
    onWipe: () -> Unit,
    onAbout: () -> Unit,
    onExport: () -> Unit,
    onRestore: () -> Unit = {},
    // v0.10.1：自動カバーの全体オン/オフ
    coverEnabled: Boolean = true,
    onToggleCover: () -> Unit = {},
    // v0.19.0：夕方のお知らせ（初期値オフ）
    reminderEnabled: Boolean = false,
    onToggleReminder: () -> Unit = {},
    // v0.19.0：検索語（空なら通常表示）
    searchQuery: String = "",
) {
    val searching = searchQuery.isNotBlank()
    val shownMemos = remember(data.memos, searchQuery) {
        if (searching) data.memos.filter { MemoLogic.matchesQuery(it, searchQuery) } else data.memos
    }
    // 検索中は提案カードを出さない（結果だけを見せる）
    val promptMemo = if (searching) null else somedayPrompt
    // v0.20.0：「いつかやる」は忘却曲線順。忘れかけたもの・宣言中のものだけを上部へ浮かべ、残りは箱に並べる
    val somedaySorted = remember(shownMemos, now) { MemoLogic.sortActiveByForgettingCurve(shownMemos, now) }
    // v0.7.3：再会カードに出ているメモはグリッド側に二重表示しない（その日の顔はカード側が担う）
    val gridSomeday = remember(somedaySorted, reunion) {
        if (reunion != null) somedaySorted.filter { it.id != reunion.memo.id } else somedaySorted
    }
    val surfacedMemos = remember(gridSomeday, now) { MemoLogic.surfacedSomeday(gridSomeday, now) }
    val boxMemos = remember(gridSomeday, surfacedMemos) {
        val shown = surfacedMemos.map { it.id }.toSet()
        gridSomeday.filter { it.id !in shown }
    }
    val highlightedDueIds = remember(surfacedMemos, now) { MemoLogic.highlightedDueIds(surfacedMemos, now) }
    val normalMemos = remember(shownMemos) { MemoLogic.sortNormal(shownMemos) }
    // 提案カードに出しているメモも、一覧には二重表示しない
    val gridNormalMemos = remember(normalMemos, promptMemo) {
        if (promptMemo != null) normalMemos.filter { it.id != promptMemo.id } else normalMemos
    }
    // v0.19.0：箱が増えても一覧を押し流さないよう、最初は一定数だけ出す（件数は見出しに常時出る）
    var somedayExpanded by remember { mutableStateOf(false) }
    val boxVisible = if (somedayExpanded || searching || boxMemos.size <= SOMEDAY_COLLAPSED_COUNT + 2) boxMemos
        else boxMemos.take(SOMEDAY_COLLAPSED_COUNT)
    // v0.6.2：スワイプは誤操作が多いという本人の声で廃止し、長押しメニューに置き換えた
    var menuMemo by remember { mutableStateOf<Memo?>(null) }
    val haptic = LocalHapticFeedback.current
    val openMenu: (Memo) -> Unit = { memo ->
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        onLongPressUsed()
        menuMemo = memo
    }
    // v0.7.0：カードのタップにも軽い触覚を返し、「触れた」感触をそろえる
    val openDetail: (Memo) -> Unit = { memo ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onOpenDetail(memo.id)
    }

    // v0.5.2：本人の指示でメモは二列グリッド表示に変更（見出し類は全幅）
    LazyVerticalGrid(
        columns = GridCells.Fixed(if (LocalDensity.current.fontScale >= LARGE_FONT_SCALE) 1 else 2),
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // ヘッダー（アプリ名）は v0.6.0 で M3 の TopAppBar 側へ移した
        if (saveFailed) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        "保存に失敗しました。空き容量を確認し、念のため一番下の「その他」→「データを書き出す」で控えを取ってください。",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        if (data.memos.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 84.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    FloatingMemoMotif(centered = true, elevatedTop = true)
                    Spacer(Modifier.height(22.dp))
                    Text("まだメモがありません", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "右下の「メモを書く」から、思いついたことを1行書いてみて",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            // v0.7.3：今日が暦の節目のメモがあれば、並び順には混ぜず一番上に別枠で出す
            if (reunion != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ReunionCard(
                        reunion = reunion,
                        onOpen = { openDetail(reunion.memo) },
                        onLongClick = { openMenu(reunion.memo) },
                        onRestart = { onReunionRestart(reunion.memo) },
                        onDismiss = { onReunionDismiss(reunion.memo) },
                        attachmentFile = attachmentFile,
                        coverEnabled = coverEnabled,
                    )
                }
            }
            // v0.20.0：提案カード（普通のメモが1週間そのままなら「いつかやる？」と1件だけ聞く）
            if (promptMemo != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SomedayPromptCard(
                        memo = promptMemo,
                        now = now,
                        onOpen = { openDetail(promptMemo) },
                        onLongClick = { openMenu(promptMemo) },
                        onAccept = { onSomedayPromptAnswer(promptMemo, true) },
                        onKeep = { onSomedayPromptAnswer(promptMemo, false) },
                    )
                }
            }
            if (showLongPressHint) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "カードを長押しすると、いつかやるへ・やった、が選べます。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    )
                }
            }
            // 上部：そろそろやろう（「いつかやる」のうち、忘れかけたもの・宣言中のものだけが浮かぶ）
            if (surfacedMemos.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionTitle(
                        text = "そろそろやろう",
                        countLabel = "${surfacedMemos.size}件",
                        color = Palette.Accent,
                    )
                }
                items(surfacedMemos, key = { "surfaced_${it.id}" }) { memo ->
                    MemoGridCard(
                        memo = memo,
                        pillText = when {
                            memo.willDoAt != null -> "そろそろやる"
                            memo.id in highlightedDueIds -> "忘れかけ"
                            else -> null
                        },
                        onClick = { openDetail(memo) },
                        onLongClick = { openMenu(memo) },
                        attachmentFile = attachmentFile,
                        coverEnabled = coverEnabled,
                        modifier = Modifier.animateItem(placementSpec = MotionTokens.snappy()).fillMaxWidth(),
                    )
                }
            }
            // 普通のメモ（新しい順）。アプリの入口は、ふつうのメモ帳として使える
            // 提案カードに出ている1件しかないときは、空の見出しを残さない
            if (gridNormalMemos.isNotEmpty() || promptMemo == null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionTitle(
                        text = "メモ",
                        countLabel = "${gridNormalMemos.size}件",
                        color = Palette.Ink,
                    )
                }
            }
            if (gridNormalMemos.isEmpty()) {
                // 検索中は、どこにも合うメモが無いときだけ一言を出す
                if (promptMemo == null && (!searching || shownMemos.isEmpty())) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            if (searching) "「${searchQuery.trim()}」に合うメモは、ここにはありません。" else "右下の「メモを書く」から、思いついたことを1行どうぞ。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
                }
            } else {
                items(gridNormalMemos, key = { "normal_${it.id}" }) { memo ->
                    MemoGridCard(
                        memo = memo,
                        footer = MemoLogic.normalElapsedLabel(memo, now),
                        onClick = { openDetail(memo) },
                        onLongClick = { openMenu(memo) },
                        attachmentFile = attachmentFile,
                        coverEnabled = coverEnabled,
                        modifier = Modifier.animateItem(placementSpec = MotionTokens.snappy()).fillMaxWidth(),
                    )
                }
            }
            // いつかやる（忘却曲線順）。忘れかけたものは上の「そろそろやろう」へ浮かぶ
            if (boxMemos.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionTitle(
                        text = "いつかやる（忘れかけたら上へ）",
                        countLabel = "${boxMemos.size}件",
                        color = Palette.InkSoft,
                    )
                }
                items(boxVisible, key = { "box_${it.id}" }) { memo ->
                    MemoGridCard(
                        memo = memo,
                        footer = MemoLogic.dueStatusLabel(memo, now),
                        quiet = true,
                        onClick = { openDetail(memo) },
                        onLongClick = { openMenu(memo) },
                        attachmentFile = attachmentFile,
                        coverEnabled = coverEnabled,
                        modifier = Modifier.animateItem(placementSpec = MotionTokens.snappy()).fillMaxWidth(),
                    )
                }
                if (boxVisible.size < boxMemos.size || somedayExpanded) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        TextButton(onClick = { somedayExpanded = !somedayExpanded }) {
                            Text(
                                if (somedayExpanded) "たたむ" else "すべて見る（残り${boxMemos.size - boxVisible.size}件）",
                                style = MaterialTheme.typography.bodySmall,
                                color = Palette.Accent,
                            )
                        }
                    }
                }
            }
        }

        // フッター（v0.5：低頻度の管理は「その他」に集約し、常時表示から外した）
        item(span = { GridItemSpan(maxLineSpan) }) {
            var menuOpen by remember { mutableStateOf(false) }
            Spacer(Modifier.height(26.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Palette.Line))
            Box(Modifier.padding(top = 6.dp)) {
                TextButton(onClick = { menuOpen = true }) {
                    Text("その他", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // v0.6.0：メニューの面色は M3 標準（surfaceContainer）に任せる
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(if (coverEnabled) "自動カバー：オン（タップでオフ）" else "自動カバー：オフ（タップでオン）") },
                        onClick = { menuOpen = false; onToggleCover() },
                    )
                    DropdownMenuItem(
                        text = { Text(if (reminderEnabled) "夕方のお知らせ：オン（タップでオフ）" else "夕方のお知らせ：オフ（タップでオン）") },
                        onClick = { menuOpen = false; onToggleReminder() },
                    )
                    DropdownMenuItem(
                        text = { Text("このアプリについて") },
                        onClick = { menuOpen = false; onAbout() },
                    )
                    DropdownMenuItem(
                        text = { Text("データを書き出す") },
                        onClick = { menuOpen = false; onExport() },
                    )
                    DropdownMenuItem(
                        text = { Text("データを復元する") },
                        onClick = { menuOpen = false; onRestore() },
                    )
                    DropdownMenuItem(
                        text = { Text("データをすべて消す", color = MaterialTheme.colorScheme.error) },
                        onClick = { menuOpen = false; onWipe() },
                    )
                }
            }
        }
    }

    // v0.6.2：長押しメニュー（M3 ボトムシート）。スワイプ廃止後の状態変更の入口
    val currentMenuMemo = menuMemo
    if (currentMenuMemo != null) {
        ModalBottomSheet(
            onDismissRequest = { menuMemo = null },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text(
                    currentMenuMemo.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                if (!currentMenuMemo.lowPriority) {
                    if (currentMenuMemo.willDoAt == null) {
                        MenuActionRow("そろそろやる", "いちばん上に固定", ActionIconKind.ToTop, primary = true) {
                            onWillDo(currentMenuMemo); menuMemo = null
                        }
                    } else {
                        MenuActionRow("固定を外す", "浮上の時期はそのまま", ActionIconKind.Undo) {
                            onClearWillDo(currentMenuMemo); menuMemo = null
                        }
                    }
                    MenuActionRow("まだやらない", "次の節目まで後まわし", ActionIconKind.Clock) {
                        onDefer(currentMenuMemo); menuMemo = null
                    }
                    MenuActionRow("普通のメモへ", "もう上には浮かばない", ActionIconKind.Undo) {
                        onMoveToNormal(currentMenuMemo); menuMemo = null
                    }
                    MenuActionRow("やった", "一覧から消える", ActionIconKind.CheckCircle, hapticType = HapticFeedbackType.LongPress) {
                        onComplete(currentMenuMemo); menuMemo = null
                    }
                } else {
                    MenuActionRow("いつかやるへ", "忘れかけた頃に上へ浮かぶ", ActionIconKind.Bookmark, primary = true) {
                        onMoveToSomedayBox(currentMenuMemo); menuMemo = null
                    }
                    MenuActionRow("やった", "一覧から消える", ActionIconKind.CheckCircle, hapticType = HapticFeedbackType.LongPress) {
                        onComplete(currentMenuMemo); menuMemo = null
                    }
                    MenuActionRow("削除する", "完全削除・戻せない", ActionIconKind.Trash, danger = true) {
                        onRequestDelete(currentMenuMemo); menuMemo = null
                    }
                }
            }
        }
    }
}

// ---------------- 書く（全画面・Google Keep風の枠なし1欄） ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WriteScreen(
    // v0.9.0：作成済みメモのIDと実体は App 側が持つ（添付・ブロックを即時保存するため）
    createdId: Long?,
    onCreatedIdChange: (Long?) -> Unit,
    createdMemo: Memo?,
    onDismiss: () -> Unit,
    onCreate: (String) -> Long,
    onUpdate: (Long, String) -> Unit,
    onDiscardNew: (Long) -> Boolean,
    onCreateWithBlock: (BlockType) -> Long,
    backHandlerEnabled: Boolean = true,
    attachmentFile: (Attachment) -> java.io.File? = { null },
    onImportAttachments: (Long?, String, List<Uri>) -> Unit = { _, _, _ -> },
    onRemoveAttachment: (Long, Attachment) -> Unit = { _, _ -> },
    onOpenAttachment: (Attachment) -> Unit = {},
    onBlocksChange: (Long, List<MemoBlock>) -> Unit = { _, _ -> },
    onNewBlockId: () -> String = { "b0" },
    onImportPlayerMedia: (Long, String, Uri) -> Unit = { _, _, _ -> },
    // v0.10.1：自動カバーの設定
    coverEnabled: Boolean = true,
    onRerollCover: (Long) -> Unit = {},
) {
    var body by rememberSaveable { mutableStateOf("") }
    // v0.5.1：自動保存。最初の入力でメモを作り、以後はその場で更新する。
    // 全部消したら作りかけのメモも消す（＝実質なかったことになる）。戻る操作はそのまま確定。
    // v0.9.0：添付やブロックがあるメモは、本文が空でも消さない（添付だけのメモも成立させる）。
    BackHandler(enabled = backHandlerEnabled) { onDismiss() }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    var pendingPlayerBlockId by rememberSaveable { mutableStateOf<String?>(null) }
    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) onImportAttachments(createdId, body, uris)
    }
    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onImportAttachments(createdId, body, uris)
    }
    val playerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val blockId = pendingPlayerBlockId
        val id = createdId
        pendingPlayerBlockId = null
        if (uri != null && blockId != null && id != null) onImportPlayerMedia(id, blockId, uri)
    }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().imePadding()
        ) {
            // v0.16.0（本人指示）：メモができてカバーが付くようになったら、ヘッダー帯に切り替える
            val bandMemo = createdMemo
            if (bandMemo != null && coverApplies(bandMemo, coverEnabled)) {
                CoverHeaderBand(
                    memo = bandMemo,
                    onReroll = { onRerollCover(bandMemo.id) },
                    onBack = { onDismiss() },
                )
            } else {
            // v0.6.0：戻るは M3 の TopAppBar に集約
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(
                        onClick = { onDismiss() },
                        modifier = Modifier.semantics { contentDescription = "前の画面に戻る" },
                    ) { Text("←", fontSize = 22.sp, color = Palette.InkSoft) }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Palette.Paper,
                    titleContentColor = Palette.Ink,
                ),
            )
            }
            // v0.20.1：帯がある時は、本文が帯の下端に張り付かないように余白を空ける
            val bandGap = if (bandMemo != null && coverApplies(bandMemo, coverEnabled)) 10.dp else 0.dp
            Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = bandGap)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                BasicTextField(
                    value = body,
                    onValueChange = { raw ->
                        val text = raw.take(MAX_BODY_CHARS)
                        body = text
                        // v0.7.2（S-5）：保存する文字列と画面に出ている文字列を一致させる（trim は空判定にだけ使う）
                        val id = createdId
                        if (text.isNotBlank()) {
                            if (id == null) onCreatedIdChange(onCreate(text)) else onUpdate(id, text)
                        } else if (id != null) {
                            val memo = createdMemo
                            if (memo == null || (memo.attachments.isEmpty() && memo.blocks.isEmpty())) {
                                if (onDiscardNew(id)) onCreatedIdChange(null)
                            } else {
                                onUpdate(id, text)
                            }
                        }
                    },
                    textStyle = TextStyle(fontSize = 17.sp, color = Palette.Ink, lineHeight = 27.sp),
                    cursorBrush = SolidColor(Palette.Accent),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 120.dp).focusRequester(focusRequester),
                    decorationBox = { inner ->
                        if (body.isEmpty()) {
                            Text("メモ", fontSize = 17.sp, color = Palette.InkSoft)
                        }
                        inner()
                    },
                )
                // v0.9.0：添付とブロック（メモができてから表示する）
                val memo = createdMemo
                if (memo != null) {
                    Spacer(Modifier.height(10.dp))
                    // v0.16.0：サムネはヘッダー帯へ移した（CoverHeaderBand）
                    AttachmentEditorList(
                        memo = memo,
                        fileFor = attachmentFile,
                        onOpen = onOpenAttachment,
                        onRemove = { att -> onRemoveAttachment(memo.id, att) },
                    )
                    BlocksSection(
                        memo = memo,
                        fileFor = attachmentFile,
                        onBlocksChange = { blocks -> onBlocksChange(memo.id, blocks) },
                        onPickPlayerMedia = { blockId ->
                            pendingPlayerBlockId = blockId
                            playerLauncher.launch(arrayOf("audio/*", "video/*"))
                        },
                        onOpenAttachment = onOpenAttachment,
                        onNewBlockId = onNewBlockId,
                        onAddPhoto = {
                            photoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onAddFile = { fileLauncher.launch(arrayOf("*/*")) },
                    )
                }
            }
            // v0.7.0：残り字数の注意は、ふわっと出入りさせる（v0.7.1 U-4：減速設定時は即時）
            val reduceMotionNote = rememberReduceMotion()
            AnimatedVisibility(
                visible = body.length >= MAX_BODY_CHARS_WARN,
                enter = if (reduceMotionNote) EnterTransition.None
                    else fadeIn(MotionTokens.fastFade()) + expandVertically(MotionTokens.snappy()),
                exit = if (reduceMotionNote) ExitTransition.None
                    else fadeOut(MotionTokens.fastFade()) + shrinkVertically(MotionTokens.snappy()),
            ) {
                Text(
                    // v0.7.2（L-3）：上限到達は黙って切り捨てず、その旨を表示する
                    if (body.length >= MAX_BODY_CHARS) "上限の${MAX_BODY_CHARS}字です" else "あと${MAX_BODY_CHARS - body.length}字まで書けます",
                    fontSize = 12.5.sp, color = Palette.InkSoft,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            // v0.16.0（本人指示）：メモがまだ無い間も、写真／ファイル／ブロック追加は
            // アイコンのみの一列で出す（メモがある間は BlocksSection 側の一列になる）
            if (createdMemo == null) {
                Box(Modifier.padding(bottom = 12.dp)) {
                    AddActionsRow(
                        onAddPhoto = {
                            photoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onAddFile = { fileLauncher.launch(arrayOf("*/*")) },
                        onAddBlock = { type -> onCreatedIdChange(onCreateWithBlock(type)) },
                    )
                }
            }
            }
        }
    }
}


/**
 * 詳細画面の操作ボタン（v0.6.0、v0.10.2 で1行化）。
 * 当初は「押すとどうなるか」の一言キャプションを2段で添えていたが、本人の指摘
 * （2026-11-29「見づらい」）で説明文はボタンから外し、押した後のスナックバーで
 * 伝える形に変更。ボタン内は専用アイコン＋ラベル1行だけにする。
 * 強調は塗りの濃さの階層（Primary＝主役／Secondary＝完了／Neutral＝保留／Danger＝削除）に従う。枠だけのボタンは使わない。
 */
@Composable
private fun DetailActionButton(
    text: String,
    icon: ActionIconKind,
    onClick: () -> Unit,
    kind: UroboeButtonKind,
    modifier: Modifier = Modifier,
    hapticType: HapticFeedbackType = HapticFeedbackType.TextHandleMove,
) {
    // v0.7.0：ボタンの重さに合わせた触覚を返してから実行する
    val haptic = LocalHapticFeedback.current
    val wrappedClick: () -> Unit = {
        haptic.performHapticFeedback(hapticType)
        onClick()
    }
    // v0.16.0（本人指示）：アイコンを上に、テキストをその下に置く縦並び
    val content: @Composable () -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ActionIcon(icon, LocalContentColor.current)
            Spacer(Modifier.height(4.dp))
            Text(
                text,
                // v0.16.0：一列×4で最も長い「いつかやればいいへ」が、360dp幅＋文字1.3倍でも
                // 2行に収まる大きさ（実測で担保：editScreen_largeFont_longCaption）
                fontSize = 10.sp,
                lineHeight = 12.5.sp,
                fontWeight = FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                // v0.17.0：2行に割れるときは行の長さを均す（「いつかやればいい／へ」の1字ぶら下がりを防ぐ）
                style = androidx.compose.material3.LocalTextStyle.current.copy(lineBreak = LineBreak.Heading),
                // 狭い列でも切れないよう2行まで許す
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    UroboeButton(
        onClick = wrappedClick,
        modifier = modifier,
        kind = kind,
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 10.dp),
    ) { content() }
}

// ---------------- メモを開く（全画面・閲覧と編集・明示的な区切り操作） ----------------

/**
 * v0.7.2（L-3 残件）：編集画面でも、文字数の上限が近い・達したことを無言にせず知らせる。
 * 書く画面の注記と同じ文面・出し方（上限の100字手前から表示）。
 */
@Composable
private fun CharLimitNote(length: Int) {
    if (length >= MAX_BODY_CHARS_WARN) {
        Text(
            if (length >= MAX_BODY_CHARS) "上限の${MAX_BODY_CHARS}字です" else "あと${MAX_BODY_CHARS - length}字まで書けます",
            fontSize = 12.5.sp, color = Palette.InkSoft,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditScreen(
    memo: Memo,
    now: Long,
    onBack: () -> Unit,
    onEdit: (String, String?, String?) -> Unit,
    onWillDo: () -> Unit,
    onClearWillDo: () -> Unit = {},
    onDefer: () -> Unit,
    onComplete: () -> Unit,
    onToggleLowPriority: (Boolean) -> Unit,
    onRequestDelete: () -> Unit,
    // v0.8.1：テスト用。true の間は操作ボタンを隠す（キーボード表示中と同じ状態を再現する）
    forceActionsHidden: Boolean = false,
    backHandlerEnabled: Boolean = true,
    // v0.9.0：添付とブロック
    attachmentFile: (Attachment) -> File? = { null },
    onImportAttachments: (List<Uri>) -> Unit = {},
    onRemoveAttachment: (Attachment) -> Unit = {},
    onOpenAttachment: (Attachment) -> Unit = {},
    onBlocksChange: (List<MemoBlock>) -> Unit = {},
    onNewBlockId: () -> String = { "b0" },
    onImportPlayerMedia: (String, Uri) -> Unit = { _, _ -> },
    // v0.10.1：自動カバーの設定
    coverEnabled: Boolean = true,
    onRerollCover: (Long) -> Unit = {},
) {
    // v0.8.1：キーボードが出ている間は操作ボタンを隠し、本文の表示領域を全部使う
    // （本人の指摘「編集時にボタンがじゃま」「キーボードで下の方が見れない」への対応）
    val imeVisible = WindowInsets.isImeVisible
    val actionsVisible = !imeVisible && !forceActionsHidden
    var body by rememberSaveable(memo.id) { mutableStateOf(memo.body) }
    var question by rememberSaveable(memo.id) { mutableStateOf(memo.question ?: "") }
    var answer by rememberSaveable(memo.id) { mutableStateOf(memo.answer ?: "") }
    var quizAnswerRevealed by rememberSaveable(memo.id) { mutableStateOf(false) }
    val undoSaver = androidx.compose.runtime.saveable.listSaver<List<Triple<String, String, String>>, String>(
        save = { stack -> stack.flatMap { listOf(it.first, it.second, it.third) } },
        restore = { saved ->
            saved.chunked(3).mapNotNull { parts ->
                if (parts.size == 3) Triple(parts[0], parts[1], parts[2]) else null
            }
        },
    )
    var undoStack by rememberSaveable(memo.id, stateSaver = undoSaver) { mutableStateOf(emptyList()) }
    var lastField by remember(memo.id) { mutableStateOf(-1) }
    var lastPushAt by remember(memo.id) { mutableStateOf(0L) }

    // v0.18.0：ヘッダーの出し隠し（本文のスクロールに追随）とメニューの開閉
    val scrollState = rememberScrollState()
    val header = rememberHeaderVisibility(scrollState)
    var menuOpen by rememberSaveable(memo.id) { mutableStateOf(false) }

    // v0.9.0：添付ピッカー（写真／ファイル／プレイヤー用メディア）
    var pendingPlayerBlockId by rememberSaveable(memo.id) { mutableStateOf<String?>(null) }
    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris -> if (uris.isNotEmpty()) onImportAttachments(uris) }
    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> if (uris.isNotEmpty()) onImportAttachments(uris) }
    val playerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val blockId = pendingPlayerBlockId
        pendingPlayerBlockId = null
        if (uri != null && blockId != null) onImportPlayerMedia(blockId, uri)
    }

    val hasOtherContent = memo.attachments.isNotEmpty() || memo.blocks.isNotEmpty()
    val isEmptyWarning = if (memo.isQuiz) {
        // v0.7.2（S-11）：質問と答えは独立に保存されるため、警告は両方とも空のときだけ出す
        question.isBlank() && answer.isBlank()
    } else {
        body.isBlank() && !hasOtherContent
    }

    fun persist(b: String, q: String, a: String) {
        if (memo.isQuiz) {
            // S-11：答えが空の旧クイズメモでも、質問だけの編集が保存されるようにする
            if (q.isNotBlank() || a.isNotBlank()) onEdit("", q, a)
        } else if (b.isNotBlank() || hasOtherContent) {
            onEdit(b, null, null)
        }
    }
    fun pushHistory(field: Int) {
        val t = System.currentTimeMillis()
        if (field != lastField || t - lastPushAt > 1000) {
            val snapshot = Triple(body, question, answer)
            if (undoStack.lastOrNull() != snapshot) {
                undoStack = (undoStack + snapshot).takeLast(50)
            }
            lastPushAt = t
            lastField = field
        }
    }
    fun undo() {
        val prev = undoStack.lastOrNull() ?: return
        undoStack = undoStack.dropLast(1)
        body = prev.first; question = prev.second; answer = prev.third
        lastField = -1
        persist(prev.first, prev.second, prev.third)
    }
    // v0.8.0（M3 Expressive 試行③）：予測型バック。
    // 戻るジェスチャの進み具合に合わせて画面を少し縮め、指を離したら戻る。
    // 途中で指を戻してキャンセルしたら、画面もそのまま元に戻る（プレビュー表示つき）。
    // 古い端末（API 33 以下）では通常の戻る操作として働く。
    var backProgress by remember { mutableFloatStateOf(0f) }
    val reduceBackMotion = rememberReduceMotion()
    PredictiveBackHandler(enabled = backHandlerEnabled) { progressFlow ->
        try {
            progressFlow.collect { event ->
                if (!reduceBackMotion) backProgress = event.progress
            }
            onBack()
        } catch (e: CancellationException) {
            backProgress = 0f
            throw e
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize().graphicsLayer {
            val p = backProgress.coerceIn(0f, 1f)
            scaleX = 1f - 0.06f * p
            scaleY = 1f - 0.06f * p
            alpha = 1f - 0.25f * p
        },
    ) {
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().imePadding()
        ) {
            // v0.16.0（本人指示）：カバーがあるメモは、カバーをヘッダー帯として出す。
            // v0.18.0（本人指示）：ヘッダーには戻る／戻す／メニュー（ハンバーガー）を置き、
            // 下へスクロールしたら隠れ、上へ戻したらスッと現れる。見切れ対策は Header.kt。
            HideOnScrollHeader(visible = header.visible) {
                if (coverApplies(memo, coverEnabled)) {
                    CoverHeaderBand(
                        memo = memo,
                        onReroll = { onRerollCover(memo.id) },
                        onBack = onBack,
                        canUndo = undoStack.isNotEmpty(),
                        onUndo = { undo() },
                        onMenu = { menuOpen = true },
                    )
                } else {
                    PlainHeaderBar(
                        onBack = onBack,
                        onMenu = { menuOpen = true },
                        canUndo = undoStack.isNotEmpty(),
                        onUndo = { undo() },
                    )
                }
            }
            Column(Modifier.fillMaxSize().nestedScroll(header.connection).padding(horizontal = 20.dp)) {
            // v0.5：状態は1行に統合（日付 ・ 寝かせ具合）。西暦と「作成：」は落とした
            val dueLabel = MemoLogic.dueStatusLabel(memo, now)
            val dueEmphasis = memo.willDoAt != null || MemoLogic.isDueForReview(memo, now)
            val dateShort = SimpleDateFormat("M月d日", Locale.JAPAN).format(Date(memo.createdAt))
            val statusLine = if (memo.lowPriority) {
                "$dateShort ・ メモ"
            } else {
                "$dateShort ・ ${dueLabel ?: "いつかやる"}"
            }
            // v0.7.0：状態が変わったら、1行表示はフェードで切り替える（v0.7.1 U-4：減速設定時は即時）
            val reduceMotionStatus = rememberReduceMotion()
            AnimatedContent(
                targetState = statusLine,
                transitionSpec = {
                    if (reduceMotionStatus) EnterTransition.None togetherWith ExitTransition.None
                    else fadeIn(MotionTokens.fastFade()) togetherWith fadeOut(MotionTokens.fastFade())
                },
                label = "statusLine",
            ) { line ->
                Text(
                    line,
                    fontSize = 12.5.sp,
                    fontWeight = if (dueEmphasis) FontWeight.Bold else FontWeight.Normal,
                    color = if (dueEmphasis) Palette.Accent else Palette.InkSoft,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                )
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scrollState),
            ) {
                // v0.16.0：サムネはヘッダー帯へ移した（CoverHeaderBand）
                if (memo.isQuiz) {
                    BasicTextField(
                        value = question,
                        onValueChange = { val v = it.take(MAX_BODY_CHARS); if (v != question) { pushHistory(1); question = v; persist(body, v, answer) } },
                        textStyle = TextStyle(fontSize = 17.sp, color = Palette.Ink, fontWeight = FontWeight.Bold, lineHeight = 27.sp),
                        cursorBrush = SolidColor(Palette.Accent),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            if (question.isEmpty()) {
                                Text("質問", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Palette.InkSoft)
                            }
                            inner()
                        },
                    )
                    CharLimitNote(question.length)
                    Box(Modifier.fillMaxWidth().padding(vertical = 14.dp).height(1.dp).background(Palette.Line))
                    // v0.7.0：答えは「開く」動き（広がり＋フェード）で出す（v0.7.1 U-4：減速設定時は即時）
                    val reduceMotionQuiz = rememberReduceMotion()
                    AnimatedVisibility(
                        visible = !quizAnswerRevealed,
                        exit = if (reduceMotionQuiz) ExitTransition.None else fadeOut(MotionTokens.fastFade()),
                    ) {
                        UroboeButton(
                            onClick = { quizAnswerRevealed = true },
                        ) {
                            Text("タップで答えを表示・編集", fontSize = 12.5.sp)
                        }
                    }
                    AnimatedVisibility(
                        visible = quizAnswerRevealed,
                        enter = if (reduceMotionQuiz) EnterTransition.None
                            else expandVertically(MotionTokens.snappy()) + fadeIn(MotionTokens.fastFade()),
                    ) {
                        BasicTextField(
                            value = answer,
                            onValueChange = { val v = it.take(MAX_BODY_CHARS); if (v != answer) { pushHistory(2); answer = v; persist(body, question, v) } },
                            textStyle = TextStyle(fontSize = 17.sp, color = Palette.Ink, lineHeight = 26.sp),
                            cursorBrush = SolidColor(Palette.Accent),
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 160.dp),
                            decorationBox = { inner ->
                                if (answer.isEmpty()) {
                                    Text("答え", fontSize = 17.sp, color = Palette.InkSoft)
                                }
                                inner()
                            },
                        )
                    }
                    if (quizAnswerRevealed) CharLimitNote(answer.length)
                } else {
                    BasicTextField(
                        value = body,
                        onValueChange = { val v = it.take(MAX_BODY_CHARS); if (v != body) { pushHistory(0); body = v; persist(v, question, answer) } },
                        textStyle = TextStyle(fontSize = 17.sp, color = Palette.Ink, lineHeight = 27.sp),
                        cursorBrush = SolidColor(Palette.Accent),
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 200.dp),
                        decorationBox = { inner ->
                            if (body.isEmpty()) {
                                Text("メモ", fontSize = 17.sp, color = Palette.InkSoft)
                            }
                            inner()
                        },
                    )
                    CharLimitNote(body.length)
                }
                // v0.9.0：添付（写真・ファイル）とブロック
                Spacer(Modifier.height(14.dp))
                AttachmentEditorList(
                    memo = memo,
                    fileFor = attachmentFile,
                    onOpen = onOpenAttachment,
                    onRemove = onRemoveAttachment,
                )
                // v0.16.0（本人指示）：写真／ファイル／ブロック追加はアイコンのみの一列
                // （BlocksSection の末尾の AddActionsRow に集約した）
                BlocksSection(
                    memo = memo,
                    fileFor = attachmentFile,
                    onBlocksChange = onBlocksChange,
                    onPickPlayerMedia = { blockId ->
                        pendingPlayerBlockId = blockId
                        playerLauncher.launch(arrayOf("audio/*", "video/*"))
                    },
                    onOpenAttachment = onOpenAttachment,
                    onNewBlockId = onNewBlockId,
                    onAddPhoto = {
                        photoLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onAddFile = { fileLauncher.launch(arrayOf("*/*")) },
                )
                Spacer(Modifier.height(10.dp))
            }
            // v0.5：「自動で保存されます」の常駐注記は整理で削除。空の警告だけ後出しで出す
            if (isEmptyWarning) {
                Text(
                    "空のままでは保存されません（元の内容が残ります）。",
                    fontSize = 12.5.sp,
                    color = Palette.Orange,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            // v0.8.1：キーボード表示中は操作ボタン一式を隠す（actionsVisible）
            if (actionsVisible) {
                DetailActions(
                    memo = memo,
                    onWillDo = onWillDo,
                    onClearWillDo = onClearWillDo,
                    onDefer = onDefer,
                    onComplete = onComplete,
                    onToggleLowPriority = onToggleLowPriority,
                    onRequestDelete = onRequestDelete,
                )
            }
            }
        }
    }
    if (menuOpen) {
        EditMenuSheet(
            memo = memo,
            canReroll = coverApplies(memo, coverEnabled),
            onDismiss = { menuOpen = false },
            onWillDo = onWillDo,
            onClearWillDo = onClearWillDo,
            onDefer = onDefer,
            onComplete = onComplete,
            onToggleLowPriority = onToggleLowPriority,
            onRequestDelete = onRequestDelete,
            onReroll = { onRerollCover(memo.id) },
        )
    }
}

/**
 * v0.18.0（本人指示）：開いたメモのメニュー。ホームの長押しメニューと同じ形（ボトムシート）で、
 * 下の操作ボタンと同じ操作に加えて「別のデザインにする」「削除する」を持つ。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditMenuSheet(
    memo: Memo,
    canReroll: Boolean,
    onDismiss: () -> Unit,
    onWillDo: () -> Unit,
    onClearWillDo: () -> Unit,
    onDefer: () -> Unit,
    onComplete: () -> Unit,
    onToggleLowPriority: (Boolean) -> Unit,
    onRequestDelete: () -> Unit,
    onReroll: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(
                memo.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            if (!memo.lowPriority) {
                if (memo.willDoAt == null) {
                    MenuActionRow("そろそろやる", "いちばん上に固定", ActionIconKind.ToTop, primary = true) {
                        onDismiss(); onWillDo()
                    }
                } else {
                    MenuActionRow("固定を外す", "浮上の時期はそのまま", ActionIconKind.Undo) {
                        onDismiss(); onClearWillDo()
                    }
                }
                MenuActionRow("まだやらない", "次の節目まで後まわし", ActionIconKind.Clock) {
                    onDismiss(); onDefer()
                }
                MenuActionRow("普通のメモへ", "もう上には浮かばない", ActionIconKind.Undo) {
                    onDismiss(); onToggleLowPriority(true)
                }
                MenuActionRow("やった", "一覧から消える", ActionIconKind.CheckCircle, hapticType = HapticFeedbackType.LongPress) {
                    onDismiss(); onComplete()
                }
            } else {
                // v0.20.0：普通のメモは「いつかやるへ」「やった」（下の操作ボタンと同じ）
                MenuActionRow("いつかやるへ", "忘れかけた頃に上へ浮かぶ", ActionIconKind.Bookmark, primary = true) {
                    onDismiss(); onToggleLowPriority(false)
                }
                MenuActionRow("やった", "一覧から消える", ActionIconKind.CheckCircle, hapticType = HapticFeedbackType.LongPress) {
                    onDismiss(); onComplete()
                }
            }
            if (canReroll) {
                // 画面にとどまる操作なので、メニューだけ閉じる
                MenuActionRow("別のデザインにする", "表紙の色と模様を変える", ActionIconKind.Refresh) {
                    onDismiss(); onReroll()
                }
            }
            MenuActionRow("削除する", "完全削除・戻せない", ActionIconKind.Trash, danger = true) {
                onDismiss(); onRequestDelete()
            }
        }
    }
}

@Composable
private fun DetailActions(
    memo: Memo,
    onWillDo: () -> Unit,
    onClearWillDo: () -> Unit,
    onDefer: () -> Unit,
    onComplete: () -> Unit,
    onToggleLowPriority: (Boolean) -> Unit,
    onRequestDelete: () -> Unit,
) {
    // v0.16.0（本人指示）：操作ボタンは一列に並べる（アイコン上＋テキスト下）。
    // v0.20.1：文字を大きくしている時だけ2列に折り返す（並び順は同じ）。
    // v0.17.0：ラベルが2行になるボタンがあっても、同じ行の高さをそろえる
    val buttons = mutableListOf<@Composable (Modifier) -> Unit>()
    fun add(
        label: String,
        icon: ActionIconKind,
        onClick: () -> Unit,
        kind: UroboeButtonKind,
        feedback: HapticFeedbackType? = null,
    ) {
        buttons += { modifier ->
            if (feedback == null) DetailActionButton(label, icon, onClick, kind, modifier)
            else DetailActionButton(label, icon, onClick, kind, modifier, feedback)
        }
    }
    if (memo.lowPriority) {
        // v0.20.0：普通のメモは「いつかやるへ」「やった」「削除する」
        add("いつかやるへ", ActionIconKind.Bookmark, { onToggleLowPriority(false) }, UroboeButtonKind.Primary)
        add("やった", ActionIconKind.CheckCircle, onComplete, UroboeButtonKind.Secondary, HapticFeedbackType.LongPress)
        add("削除する", ActionIconKind.Trash, onRequestDelete, UroboeButtonKind.Danger)
    } else {
        val committed = memo.willDoAt != null
        if (committed) {
            add("固定を外す", ActionIconKind.Undo, onClearWillDo, UroboeButtonKind.Primary)
            add("やった", ActionIconKind.CheckCircle, onComplete, UroboeButtonKind.Secondary, HapticFeedbackType.LongPress)
        } else {
            add("そろそろやる", ActionIconKind.ToTop, onWillDo, UroboeButtonKind.Primary)
        }
        add("まだやらない", ActionIconKind.Clock, onDefer, UroboeButtonKind.Neutral)
        add("普通のメモへ", ActionIconKind.Undo, { onToggleLowPriority(true) }, UroboeButtonKind.Neutral)
        if (!committed) {
            add("やった", ActionIconKind.CheckCircle, onComplete, UroboeButtonKind.Secondary, HapticFeedbackType.LongPress)
        }
    }
    val perRow = if (LocalDensity.current.fontScale >= LARGE_FONT_SCALE) 2 else buttons.size
    Column(
        Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        buttons.chunked(perRow).forEach { row ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { button -> button(Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

// ---------------- オンボーディング ----------------

@Composable
fun OnboardingScreen(
    onDone: () -> Unit,
    canExitToHome: Boolean = false,
    onExit: () -> Unit = {},
    onSelectType: (Int) -> Unit = {},
) {
    var page by rememberSaveable { mutableStateOf(0) }
    var selectedType by rememberSaveable { mutableStateOf(-1) }
    val haptic = LocalHapticFeedback.current
    var confirmSkip by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = !confirmSkip) {
        when {
            page > 0 -> page--
            canExitToHome -> onExit()
            else -> confirmSkip = true
        }
    }
    val pages = listOf(
        Triple(
            "書くだけでいい",
            "思いついたら、1行だけ書く。\n分類も、フォルダも、整理もいりません。",
            false,
        ),
        Triple(
            "どのタイプに近い？",
            "",
            false,
        ),
        Triple(
            "「いつかやる」は、忘れかけた頃に浮かぶ",
            "書いたメモは、ふつうのメモ帳のように新しい順に並びます。\n「いつかやる」に入れたメモだけが、忘却曲線に沿って\n忘れかけた頃に上へ浮かび上がります。勝手には消えません。",
            true,
        ),
        Triple(
            "さばき方は、長押しひとつ",
            "カードを長押しするとメニューが出て、\n「いつかやるへ」「やった」などを選べます。\n浮かんできたメモには「そろそろやる」「まだやらない」も。\n開いた画面でも同じことができて、やれたら「やった」で完了です。\n機種を変えるときは「その他」からデータを書き出してください。アプリを削除すると、メモも消えます。",
            true,
        ),
    )
    val types = listOf(
        "よく忘れる" to "忘れて、いいんです。\nこのアプリが覚えていて、「そろそろ」の頃に上へ出してきます。\nよく忘れるあなたに、最適です。",
        "マルチタスクが苦手" to "同時に抱えなくて、いいんです。\n頭の中の「いつかやろう」は、ぜんぶここに預けてください。\n1つずつ向き合いたいあなたに、最適です。",
        "期限に追われたくない" to "締め切りは、ありません。\n「いつかやろう」が「そろそろやろう」に変わるまで、静かに並べて待っています。\n期限が苦手なあなたに、最適です。",
    )
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(28.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            // v0.6.0：ページ切り替えは M3 モーション（フェード＋わずかなスライド）でつなぐ
            // v0.7.1（U-4）：「動きを減らす」設定時は即時表示に切り替える
            val reduceMotion = rememberReduceMotion()
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    if (reduceMotion) EnterTransition.None togetherWith ExitTransition.None
                    else (fadeIn(MotionTokens.baseFade()) + slideInHorizontally(MotionTokens.baseOffset()) { it / 12 }) togetherWith
                        fadeOut(MotionTokens.fastFade())
                },
                label = "onboardingPage",
            ) { currentPage ->
            Column {
            FloatingMemoMotif(centered = false, elevatedTop = pages[currentPage].third)
            Spacer(Modifier.height(28.dp))
            if (currentPage == 0) {
                Text(
                    "「いつかやろう」を「そろそろやろう」に",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(10.dp))
            }
            Text(pages[currentPage].first, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(12.dp))
            if (currentPage == 1) {
                Text(
                    "どれを選んでも、メモの浮かび方は同じです。急かしたり、比べたりはしません。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    types.forEachIndexed { i, type ->
                        val selected = selectedType == i
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(MaterialTheme.shapes.large)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    MaterialTheme.shapes.large,
                                )
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = {
                                        selectedType = i
                                        onSelectType(i)
                                        // v0.7.1（U-3）：選択は軽い操作なので軽い側に統一
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    },
                                )
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                if (selected) "${type.first} ✓" else type.first,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                AnimatedVisibility(visible = selectedType >= 0) {
                    val idx = selectedType.coerceIn(0, types.lastIndex)
                    Text(types[idx].second, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (selectedType < 0) {
                    Text("当てはまるものを、タップしてみて。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Text(pages[currentPage].second, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            }
            }
            Spacer(Modifier.height(34.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pages.indices.forEach { i ->
                    // v0.6.0：ドットの伸縮もアニメーションさせる（v0.7.1 U-4：減速設定時は即時）
                    val dotWidth by animateDpAsState(
                        targetValue = if (i == page) 22.dp else 8.dp,
                        // v0.11.0：選択ドットは「ピルが選択肢間を流れる」動きなのでバネ snappy
                        animationSpec = if (reduceMotion) tween(0) else MotionTokens.snappy(),
                        label = "pageDot$i",
                    )
                    Box(
                        Modifier.width(dotWidth).height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (i == page) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            if (page < pages.lastIndex) {
                UroboeButton(
                    kind = UroboeButtonKind.Primary,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        page = (page + 1).coerceAtMost(pages.lastIndex)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("つぎへ") }
                TextButton(onClick = { confirmSkip = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("スキップ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                UroboeButton(
                    kind = UroboeButtonKind.Primary,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDone()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("はじめる") }
            }
        }
    }
    if (confirmSkip) {
        AlertDialog(
            onDismissRequest = { confirmSkip = false },
            containerColor = Palette.CardWhite,
            title = { Text("ひとつだけ、知っておいてください") },
            text = {
                Text(
                    "書いたメモは消えずに一覧に残り、忘れかけた頃に上へ浮かびます。\n" +
                        "※アプリを削除（アンインストール）するとメモもすべて消えます。"
                )
            },
            confirmButton = {
                UroboeButton(onClick = { confirmSkip = false; onDone() }, kind = UroboeButtonKind.Primary) { Text("わかってはじめる") }
            },
            dismissButton = {
                TextButton(onClick = { confirmSkip = false }) { Text("もどる") }
            },
        )
    }
}
