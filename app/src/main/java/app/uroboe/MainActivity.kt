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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.material3.Switch
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        setContent {
            UroboeTheme {
                LoadMemos(
                    cached = MemoStoreHolder.current(),
                    load = { MemoStoreHolder.get(applicationContext) },
                ) { store ->
                    SideEffect { storeRef = store }
                    LaunchedEffect(store) { Reminder.schedule(applicationContext) }
                    UroboeApp(store)
                }
            }
        }
    }
}

/** 初回のファイル検査と読み込みだけを画面描画から分離する。回転時は同じストアを即座に使う。 */
@Composable
internal fun LoadMemos(cached: MemoStore?, load: () -> MemoStore, content: @Composable (MemoStore) -> Unit) {
    var store by remember { mutableStateOf(cached) }
    var failed by remember { mutableStateOf(false) }
    var showIndicator by remember { mutableStateOf(false) }
    val loaded = store
    if (loaded != null) {
        content(loaded)
        return
    }
    LaunchedEffect(failed) {
        if (failed) return@LaunchedEffect
        val indicator = launch { delay(120); showIndicator = true }
        try {
            store = withContext(Dispatchers.IO) { load() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        } finally {
            indicator.cancel()
            showIndicator = false
        }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).safeDrawingPadding(),
        contentAlignment = Alignment.Center) {
        if (failed) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                Text("メモを読み込めませんでした")
                TextButton(onClick = { failed = false }) { Text("もう一度読み込む") }
            }
        } else if (showIndicator) LoadingIndicator()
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
    var askNotificationSettings by rememberSaveable { mutableStateOf(false) }
    var enableAfterSettings by rememberSaveable { mutableStateOf(false) }
    var canNotify by remember { mutableStateOf(Reminder.canDeliver(context)) }
    var reminderOffered by remember { mutableStateOf(prefs.getBoolean("reminder_offered", false)) }
    fun enableReminder() {
        canNotify = Reminder.canDeliver(context)
        if (!canNotify) {
            askNotificationSettings = true
            return
        }
        Reminder.setEnabled(context, true)
        reminderOn = true
        store.postNotice("新しく浮かんだ日の夕方にお知らせします")
    }
    val reminderPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // 拒否やキャンセルはここで完了。再びオンを選んだ時だけ設定への道を示す。
        prefs.edit().putBoolean("reminder_permission_declined", !granted).apply()
        if (granted) enableReminder() else store.postNotice("夕方のお知らせはオフです")
    }
    val toggleReminder = {
        reminderOffered = true
        prefs.edit().putBoolean("reminder_offered", true).apply()
        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        when (Reminder.toggleStep(reminderOn, needsPermission)) {
            Reminder.ToggleStep.TurnOff -> {
                Reminder.setEnabled(context, false); reminderOn = false
                store.postNotice("夕方のお知らせをオフにしました")
            }
            Reminder.ToggleStep.TurnOn -> enableReminder()
            Reminder.ToggleStep.NeedPermission -> {
                val declined = prefs.getBoolean("reminder_permission_declined", false)
                val launched = !declined && Build.VERSION.SDK_INT >= 33 && runCatching {
                    reminderPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }.isSuccess
                if (!launched) askNotificationSettings = true
            }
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
    var confirmWipe by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showGuide by rememberSaveable { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    var fileProgress by remember { mutableStateOf<String?>(null) }
    var fileMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var stopping by remember { mutableStateOf(false) }
    val fileCancelled = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    DisposableEffect(Unit) { onDispose { fileCancelled.set(true) } }
    val resolver = context.applicationContext.contentResolver

    fun cancelFileOperation() {
        fileCancelled.set(true)
        stopping = true
    }

    fun <T> fileOperation(
        label: String,
        error: String,
        operation: () -> T,
        cancelledMessage: String? = null,
        onFinally: () -> Unit = {},
        onResult: (T) -> Unit = {},
    ) {
        if (fileProgress != null) return
        fileCancelled.set(false)
        fileProgress = label
        scope.launch {
            try {
                onResult(withContext(Dispatchers.IO) { operation() })
            } catch (cancelled: CancellationException) {
                ensureActive()
                fileMessage = cancelledMessage
            } catch (_: Exception) {
                fileMessage = error
            } finally {
                onFinally()
                fileProgress = null
                stopping = false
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
            if (fileCancelled.get() && result.importedCount < uris.size) {
                if (result.importedCount > 0) fileMessage = "取り込みを中止しました。取り込み済みの${result.importedCount}件は残っています。"
            } else if (result.importedCount < uris.size) {
                fileMessage = if (result.importedCount == 0) {
                    "ファイルを添付できませんでした。ファイルへのアクセスと上限（10件・1件25MB）を確認してください。"
                } else {
                    "${result.importedCount}件を添付しました。一部は読み込めないか、上限（10件・1件25MB）を超えています。"
                }
            }
            now = store.effectiveNow()
        }
    }

    // 手放したことがあれば、空の一覧を「まだ無い」ではなく「終わった」と見せる
    var hasLetGo by remember { mutableStateOf(prefs.getBoolean("has_let_go", false)) }
    fun markLetGo(value: Boolean) {
        hasLetGo = value
        prefs.edit().putBoolean("has_let_go", value).apply()
    }

    /** 「やった」は確認で止めず、その場で終える。間違えたら通知の「元に戻す」で戻せる。 */
    fun completeMemo(memo: Memo): Boolean {
        val at = store.effectiveNow()
        val done = store.completeMemo(memo.id, MemoLogic.completeResultLabel(memo, at))
        if (done) markLetGo(true) else fileMessage = "メモの完了を保存できませんでした"
        now = at
        return done
    }

    fun openMemoAttachment(attachment: Attachment) {
        if (!openAttachment(context, store.attachmentFile(attachment), attachment.mimeType)) {
            fileMessage = "添付ファイルを開けませんでした"
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) fileOperation("データを書き出し中", "書き出しに失敗しました。空き容量と添付ファイルを確認してください。", {
            checkNotNull(resolver.openOutputStream(uri, "wt")).use { store.writeBackup(it) { fileCancelled.get() } }
        }, cancelledMessage = "書き出しを中止しました。途中のファイルは復元に使わず、もう一度書き出してください。") { store.postNotice("添付を含むデータを書き出しました") }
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
    val onHome = !showGuide && !writeOpen && detailMemo == null
    // 編集画面の背面は遷移用。入力のたびに一覧・検索を作り直さない。
    val frozenHome = remember(onHome) { data }
    val homeData = if (onHome) data else frozenHome
    var revealId by rememberSaveable { mutableStateOf<Long?>(null) }
    val editingUndo = notice?.takeIf {
        it.restoresAttachments && it.snapshot?.id == (if (writeOpen) writeMemoId else detailId)
    }
    fun undoNotice(current: UndoNotice) {
        if (store.notice.value?.id != current.id) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (!store.undoLatestNotice(current.id)) {
            fileMessage = "元に戻せませんでした。空き容量と添付の件数を確認してください。"
        }
        now = store.effectiveNow()
    }
    val accessibility = LocalAccessibilityManager.current
    var homeMenuVisible by remember { mutableStateOf(false) }
    var memoMenuVisible by remember { mutableStateOf(false) }
    val obscured = homeMenuVisible || memoMenuVisible || askNotificationSettings ||
        fileMessage != null || fileProgress != null || showAbout || confirmDeleteId != null || confirmWipe
    LaunchedEffect(notice, onHome, isStarted, accessibility, obscured, lastSaveFailed) {
        val current = notice
        if (current != null && (onHome || editingUndo != null) && isStarted &&
            !obscured && !(lastSaveFailed && current.snapshot != null)
        ) {
            val undoable = current.snapshot != null
            val baseTimeout = when {
                // 確認で止めない代わりに、「やった」は長めに戻せるようにする
                current.restoresCompletedMemo || current.restoresAttachments -> 10_000L
                current.somedayOfferId != null -> 8_000L
                undoable -> 4500L
                else -> 2800L
            }
            delay(accessibility?.calculateRecommendedTimeoutMillis(
                baseTimeout, containsText = true, containsControls = undoable || current.somedayOfferId != null,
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
                    canNotify = Reminder.canDeliver(context)
                    if (enableAfterSettings) {
                        enableAfterSettings = false
                        if (canNotify && !reminderOn) enableReminder()
                    }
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
    val reunion = remember(homeData.memos, now, dismissedKeys) {
        MemoLogic.reunionOfToday(homeData.memos, now, dismissed = dismissedKeys)
    }
    // v0.20.0：普通のメモが1週間そのままなら「いつかやる？」と1件だけ聞く（答えるのは1日1回まで）
    val somedayPromptDay by store.somedayPromptDay.collectAsState()
    val somedayPrompt = remember(homeData.memos, now, somedayPromptDay) {
        val today = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
        MemoLogic.somedayPromptCandidate(homeData.memos, now, answeredToday = somedayPromptDay == today)
    }.takeIf { reunion == null } // 問いかけのカードは一度に1枚まで
    // v0.23.0：はじめて「いつかやる」に預けたとき、夕方のお知らせを1度だけ案内する
    val offerReminder = !reminderOn && !reminderOffered && reunion == null && somedayPrompt == null &&
        homeData.memos.any { it.isSomeday }
    fun answerReminderOffer(accept: Boolean) {
        reminderOffered = true
        prefs.edit().putBoolean("reminder_offered", true).apply()
        if (accept) toggleReminder()
    }

    // v0.6.0：画面遷移は M3 モーション（フェード＋わずかな横スライド）でつなぐ
    // v0.7.1（U-4）：「動きを減らす」設定時は即時表示に切り替える
    val reduceMotion = rememberReduceMotion()
    // v0.19.0：検索（開いている間だけ有効。閉じると元の並びに戻る）
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(homeData.memos.isEmpty()) {
        if (homeData.memos.isEmpty()) {
            searchQuery = ""
            searchOpen = false
        }
    }
    LaunchedEffect(searchOpen, writeOpen, detailId) {
        if (searchOpen || writeOpen || detailId != null) {
            store.notice.value?.takeIf { it.somedayOfferId != null }?.let { store.dismissNotice(it.id) }
        }
    }
    val screenKey = when {
        showGuide -> 0
        writeOpen -> 1
        detailMemo != null -> 2
        else -> 3
    }
    val focus = LocalFocusManager.current
    fun retrySave() {
        scope.launch {
            if (!withContext(Dispatchers.IO) { store.retrySave() }) {
                fileMessage = "まだ保存できません。空き容量を確認するか、一覧のメニューからデータを書き出してください。"
            }
        }
    }
    val homeGrid = rememberLazyGridState()
    val searchGrid = rememberLazyGridState()
    val gridState = if (searchOpen) searchGrid else homeGrid
    LaunchedEffect(searchQuery, searchOpen) {
        if (searchOpen) searchGrid.scrollToItem(0)
    }
    val showFabLabel by remember(gridState) { derivedStateOf { !gridState.canScrollBackward } }
    BackHandler(enabled = screenKey == 3 && searchOpen) {
        searchOpen = false
        searchQuery = ""
    }
    CoverTransitionHost(enabled = !reduceMotion, detail = detailMemo?.id) {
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
                            AnimatedContent(
                                targetState = searchOpen,
                                transitionSpec = {
                                    if (reduceMotion) (EnterTransition.None togetherWith ExitTransition.None) using null
                                    else ((scaleIn(MotionTokens.baseFade(), initialScale = 0.92f,
                                        transformOrigin = TransformOrigin(1f, 0.5f)) + fadeIn(MotionTokens.fastFade()))
                                        togetherWith fadeOut(MotionTokens.fastFade())) using null
                                },
                                contentAlignment = Alignment.CenterStart,
                                label = "search",
                            ) { open ->
                                if (open) {
                                    val searchFocus = remember { FocusRequester() }
                                    LaunchedEffect(Unit) { runCatching { searchFocus.requestFocus() } }
                                    TextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it.take(100) },
                                        singleLine = true,
                                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                            imeAction = androidx.compose.ui.text.input.ImeAction.Search,
                                        ),
                                        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                                        modifier = Modifier.fillMaxWidth().focusRequester(searchFocus),
                                        placeholder = { Text("メモをさがす") },
                                    )
                                } else {
                                    Text("うろぼえ")
                                }
                            }
                        },
                        actions = {
                            // 検索は、メモがあるときだけ。メニューは空のときも右上に置く（下までスクロールさせない）
                            if (searchOpen || homeData.memos.isNotEmpty()) {
                                IconButton(onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (searchOpen) { searchQuery = "" }
                                    searchOpen = !searchOpen
                                }) {
                                    if (searchOpen) Icon(Icons.Default.Close, "検索を閉じる") else Icon(Icons.Default.Search, "検索")
                                }
                            }
                            HomeMenuButton(
                                onMenuVisibilityChange = { homeMenuVisible = it },
                                coverEnabled = coverEnabled,
                                reminderEnabled = reminderOn && canNotify,
                                onToggleCover = { store.setCoverEnabled(!coverEnabled) },
                                onToggleReminder = {
                                    if (reminderOn && !canNotify) askNotificationSettings = true else toggleReminder()
                                },
                                onAbout = { showAbout = true },
                                onExport = {
                                    runCatching { exportLauncher.launch("uroboe-backup.zip") }
                                        .onFailure { fileMessage = "保存先を開けませんでした" }
                                },
                                onRestore = {
                                    runCatching {
                                        restoreLauncher.launch(arrayOf("application/zip", "application/json", "text/plain", "application/octet-stream"))
                                    }.onFailure { fileMessage = "バックアップを選ぶ画面を開けませんでした" }
                                },
                                onWipe = { confirmWipe = true },
                            )
                        },

                    )
                },
                floatingActionButton = {
                    if (homeData.memos.isNotEmpty()) ExtendedFloatingActionButton(
                        expanded = reduceMotion || showFabLabel,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            writeOpen = true
                        },
                        icon = { Icon(Icons.Default.Add, null) },
                        text = { Text("メモを書く") },
                        modifier = Modifier.imePadding().semantics { contentDescription = "新しいメモを書く" },
                    )
                },
            ) { padding ->
                Box(Modifier.padding(padding).fillMaxSize()) {
                    SingleScreen(
                        gridState = gridState,
                        data = homeData,
                        now = now,
                        saveFailed = lastSaveFailed,
                        onRetrySave = ::retrySave,
                        onMenuVisibilityChange = { memoMenuVisible = it },
                        revealId = revealId,
                        onRevealed = { revealId = null },
                        reunion = if (searchOpen) null else reunion,
                        searchOpen = searchOpen,
                        searchQuery = searchQuery,
                        attachmentFile = { att -> store.attachmentFile(att) },
                        onReunionWillDo = { memo ->
                            store.setWillDo(memo.id)
                            store.dismissReunion(MemoLogic.reunionDismissKey(memo, now))
                            now = store.effectiveNow()
                            store.postNotice(MemoLogic.WILL_DO_RESULT, "元に戻す", memo)
                        },
                        reminderOffer = offerReminder && !searchOpen && notice == null && !lastSaveFailed,
                        onReminderOfferAnswer = { answerReminderOffer(it) },
                        hasLetGo = hasLetGo,
                        somedayPrompt = somedayPrompt.takeIf { notice?.somedayOfferId == null && !lastSaveFailed },
                        onSomedayPromptAnswer = { memo, accept ->
                            store.answerSomedayPrompt(memo.id, accept)
                            now = store.effectiveNow()
                            if (accept) {
                                store.postNotice(MemoLogic.somedayResultLabel, "元に戻す", memo)
                            }
                        },
                        onReunionDismiss = { memo ->
                            store.dismissReunion(MemoLogic.reunionDismissKey(memo, now))
                        },
                        onOpenDetail = { focus.clearFocus(); detailId = it },
                        onWrite = { writeOpen = true },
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
                            store.postNotice(MemoLogic.NORMAL_RESULT, "元に戻す", memo)
                        },
                        onMoveToSomedayBox = { memo ->
                            store.setLowPriority(memo.id, false)
                            now = store.effectiveNow()
                            store.postNotice(MemoLogic.somedayResultLabel, "元に戻す", memo)
                        },
                        onRequestDelete = { memo ->
                            confirmDeleteId = memo.id
                        },
                        onWillDo = { memo ->
                            store.setWillDo(memo.id)
                            now = store.effectiveNow()
                            store.postNotice(MemoLogic.WILL_DO_RESULT, "元に戻す", memo)
                        },
                        onClearWillDo = { memo ->
                            store.clearWillDo(memo.id)
                            now = store.effectiveNow()
                            store.postNotice(MemoLogic.CLEAR_WILL_DO_RESULT, "元に戻す", memo)
                        },
                        onComplete = { memo ->
                            completeMemo(memo)
                        },
                        coverEnabled = coverEnabled,
                    )
                    // v0.6.0：通知は M3 スナックバーの見た目（暗色面＋明色文字）にし、下からスライドインさせる。
                    // 退場アニメーションのために最後の通知を保持しておく（中身が先に消えると空の箱が下がってしまうため）
                    var lastNotice by remember { mutableStateOf<UndoNotice?>(null) }
                    SideEffect { if (notice != null) lastNotice = notice }
                    AnimatedVisibility(
                        visible = notice != null,
                        // v0.11.0：スナックバーは割り込まれる動きなのでバネ（snappy）。フェードは fast
                        enter = if (reduceMotion) EnterTransition.None
                            else slideInVertically(MotionTokens.snappy()) { it } + fadeIn(MotionTokens.fastFade()),
                        exit = if (reduceMotion) ExitTransition.None
                            else slideOutVertically(MotionTokens.snappy()) { it } + fadeOut(MotionTokens.fastFade()),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        (notice ?: lastNotice)?.let { current ->
                            Snackbar(
                                modifier = Modifier.imePadding().padding(start = 16.dp, end = 16.dp,
                                    bottom = if (homeData.memos.isEmpty()) 16.dp else 88.dp)
                                    .semantics { liveRegion = LiveRegionMode.Polite },
                                actionOnNewLine = LocalDensity.current.fontScale >= LARGE_FONT_SCALE ||
                                    LocalConfiguration.current.screenWidthDp < 360,
                                action = if (current.undoLabel != null && current.snapshot != null) {
                                    {
                                        TextButton(
                                            onClick = {
                                                undoNotice(current)
                                            },
                                            // v0.7.1（U-13）：消える前に押しやすいよう高さ48dpを確保する
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                current.undoLabel,
                                                color = MaterialTheme.colorScheme.inversePrimary,
                                            )
                                        }
                                    }
                                } else if (current.somedayOfferId != null) {
                                    {
                                        TextButton(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                if (store.notice.value?.id != current.id) return@TextButton
                                                val memo = store.data.value.memos.firstOrNull { it.id == current.somedayOfferId && it.lowPriority }
                                                if (memo != null) {
                                                    store.setLowPriority(memo.id, false)
                                                    now = store.effectiveNow()
                                                    store.postNotice(MemoLogic.somedayResultLabel, "元に戻す", memo)
                                                }
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        ) { Text("いつかやるへ", color = MaterialTheme.colorScheme.inversePrimary) }
                                    }
                                } else null,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (current.restoresCompletedMemo) {
                                        ActionIcon(ActionIconKind.CheckCircle, MaterialTheme.colorScheme.inversePrimary)
                                        Spacer(Modifier.width(10.dp))
                                    }
                                    Text(current.text)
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
                // ホームは下に残し、作成は FAB 側、詳細は奥行き方向に開く。
                val fab = if (homeData.memos.isEmpty()) TransformOrigin.Center else TransformOrigin(0.9f, 0.94f)
                val enter = when {
                    reduceMotion || targetState == 3 -> EnterTransition.None
                    targetState == 1 && initialState == 3 ->
                        scaleIn(MotionTokens.screenEnter(), initialScale = 0.8f, transformOrigin = fab) +
                            fadeIn(MotionTokens.fastFade())
                    targetState == 2 -> scaleIn(MotionTokens.screenEnter(), initialScale = 0.92f) +
                        fadeIn(MotionTokens.fastFade())
                    else -> slideInVertically(MotionTokens.screenEnter()) { it / 8 } + fadeIn(MotionTokens.fastFade())
                }
                val exit = when {
                    reduceMotion || initialState == 3 -> ExitTransition.None
                    initialState == 1 -> scaleOut(MotionTokens.screenExit(), targetScale = 0.8f, transformOrigin = fab) +
                        fadeOut(MotionTokens.screenExit())
                    initialState == 2 -> scaleOut(MotionTokens.screenExit(), targetScale = 0.92f) +
                        fadeOut(MotionTokens.screenExit())
                    else -> fadeOut(MotionTokens.fastFade())
                }
                (enter togetherWith exit) using null
            },
            label = "screenTransition",
        ) { key ->
            when (key) {
                0 -> GuideScreen(onDismiss = { showGuide = false })
                1 -> WriteScreen(
                    createdId = writeMemoId,
                    onCreatedIdChange = { writeMemoId = it },
                    backHandlerEnabled = screenKey == 1,
                    onRetrySave = if (lastSaveFailed) ::retrySave else null,
                    createdMemo = writeMemoId?.let { id -> data.memos.firstOrNull { it.id == id } },
                    onDismiss = {
                        focus.clearFocus(force = true)
                        writeMemoId?.let { store.discardEmptyDraft(it) }
                        store.flushPendingSave()
                        val created = writeMemoId?.let { id -> store.data.value.memos.find { it.id == id } }
                        if (created != null) {
                            searchQuery = ""
                            searchOpen = false
                            revealId = created.id
                            store.postSomedayOffer(created.id)
                        }
                        writeOpen = false
                        writeMemoId = null
                        now = store.effectiveNow()
                    },
                    onCreate = { body -> store.addMemo(body, typing = true).id },
                    onCreateWithBlock = { type ->
                        store.addMemo("", blocks = listOf(MemoLogic.newBlock(type, store.newBlockId()))).id
                    },
                    onUpdate = { id, body -> store.editBody(id, body, null, null) },
                    onDiscardNew = { id -> store.discardEmptyDraft(id, clearBody = true) },
                    attachmentFile = { att -> store.attachmentFile(att) },
                    onImportAttachments = { id, body, uris -> addAttachments(id, uris, body, draft = true) },
                    onRemoveAttachment = { id, att ->
                        if (!store.removeAttachment(id, att.id)) fileMessage = "添付を外せませんでした。元のファイルは残っています。"
                    },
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
                        onRetrySave = if (lastSaveFailed) ::retrySave else null,
                        now = now,
                        onBack = {
                            store.flushPendingSave()
                            detailId = null
                            now = store.effectiveNow()
                        },
                        onEdit = { body, q, a -> store.editBody(detailMemo.id, body, q, a) },
                        attachmentFile = { att -> store.attachmentFile(att) },
                        onImportAttachments = { uris -> addAttachments(detailMemo.id, uris) },
                        onRemoveAttachment = { att ->
                        if (!store.removeAttachment(detailMemo.id, att.id)) fileMessage = "添付を外せませんでした。元のファイルは残っています。"
                    },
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
                            store.postNotice(MemoLogic.WILL_DO_RESULT, "元に戻す", snapshot)
                        },
                        onClearWillDo = {
                            val snapshot = detailMemo
                            store.clearWillDo(detailMemo.id)
                            detailId = null
                            now = store.effectiveNow()
                            store.postNotice(MemoLogic.CLEAR_WILL_DO_RESULT, "元に戻す", snapshot)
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
                            if (completeMemo(detailMemo)) detailId = null
                        },
                        onToggleLowPriority = { lowPriority ->
                            val snapshot = detailMemo
                            store.setLowPriority(detailMemo.id, lowPriority)
                            detailId = null
                            now = store.effectiveNow()
                            if (lowPriority) {
                                store.postNotice(MemoLogic.NORMAL_RESULT, "元に戻す", snapshot)
                            } else {
                                store.postNotice(MemoLogic.somedayResultLabel, "元に戻す", snapshot)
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
        editingUndo?.let { current ->
            Snackbar(
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding()
                    .padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                action = {
                    TextButton(onClick = { undoNotice(current) }) {
                        Text("元に戻す", color = MaterialTheme.colorScheme.inversePrimary)
                    }
                },
            ) { Text(current.text) }
        }
    }

    confirmDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmDeleteId = null },
            title = { Text("このメモを削除しますか？") },
            text = {
                Column {
                    data.memos.firstOrNull { it.id == id }?.let {
                        Text(it.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text("一覧から完全に消えます。元に戻せません。")
                }
            },
            confirmButton = {
                TextButton(
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (store.deleteNow(id)) {
                            markLetGo(true)
                            if (detailId == id) detailId = null
                            now = store.effectiveNow()
                        } else {
                            fileMessage = "メモの削除を保存できませんでした"
                        }
                        confirmDeleteId = null
                    }
                ) {
                    Text("削除する")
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
            title = { Text("データをすべて消しますか？") },
            text = { Text("すべてのメモと記録が完全に消えます。元に戻せません。") },
            confirmButton = {
                TextButton(colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error), onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (store.deleteAll()) markLetGo(false) else fileMessage = "データの削除を保存できませんでした"
                    confirmWipe = false
                }) {
                    Text("すべて消す")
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
            title = { Text(if (stopping) "中止しています" else label) },
            text = { CircularProgressIndicator() },
            confirmButton = {
                TextButton(enabled = !stopping, onClick = { cancelFileOperation() }) { Text("中止") }
            },
        )
    }
    fileMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { fileMessage = null },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { fileMessage = null }) { Text("閉じる") } },
        )
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("うろぼえ について") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("バージョン 0.23.0")
                    Spacer(Modifier.height(12.dp))
                    Text("メモはこの端末だけに保存されます。アプリを削除すると、メモも消えます。")
                    Spacer(Modifier.height(12.dp))
                    Text("機種変更の前に「データを書き出す」で控えを作り、新しい端末で「データを復元する」を選んでください。")
                }
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) { Text("閉じる") }
            },
            dismissButton = {
                TextButton(onClick = { showAbout = false; showGuide = true }) { Text("使い方を見る") }
            },
        )
    }

    if (askNotificationSettings) {
        AlertDialog(
            onDismissRequest = { askNotificationSettings = false },
            title = { Text("通知の許可が必要です") },
            text = {
                Text("端末の設定で通知を許可すると、新しくメモが浮かんだ日の夕方にお知らせします。")
            },
            confirmButton = {
                TextButton(onClick = {
                    askNotificationSettings = false
                    enableAfterSettings = true
                    runCatching { context.startActivity(Reminder.settingsIntent(context)) }
                        .onFailure {
                            enableAfterSettings = false
                            store.postNotice("設定画面を開けませんでした")
                        }
                }) { Text("設定を開く") }
            },
            dismissButton = {
                TextButton(onClick = {
                    askNotificationSettings = false
                    if (reminderOn) toggleReminder()
                }) { Text(if (reminderOn) "お知らせをオフにする" else "今はしない") }
            },
        )
    }
}



@Composable
private fun SectionTitle(
    text: String,
    count: Int,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    // v0.5：見出し下のヒント文は整理で削除した
    Row(
        Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 6.dp).semantics { heading() },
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
        ChangingValue(count) {
            Text("${it}件", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MemoCardShell(
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
    content: @Composable () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    Card(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp).pressMotion(interactions, 0.98f),
        colors = if (containerColor == Color.Unspecified) CardDefaults.cardColors()
            else CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Column(
            Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .combinedClickable(
                    interactionSource = interactions,
                    indication = ripple(),
                    onClickLabel = "詳細を開く",
                    onLongClickLabel = "メニューを開く",
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
                .padding(16.dp),
        ) { content() }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PromptActions(
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String,
    onSecondary: () -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onPrimary) { Text(primaryLabel) }
        TextButton(onClick = onSecondary) { Text(secondaryLabel) }
    }
}

@Composable
fun LoadingIndicator() {
    CircularProgressIndicator(Modifier.semantics { contentDescription = "読み込み中" })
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
    onWillDo: () -> Unit,
    onDismiss: () -> Unit,
    attachmentFile: (Attachment) -> File? = { null },
    coverEnabled: Boolean = true,
) {
    val memo = reunion.memo
    MemoCardShell(
        onClick = onOpen,
        onLongClick = onLongClick,

    ) {
        Row(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            ) {
                Text(
                    "きょうの再会",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            memo.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (memo.isQuiz) {
            Spacer(Modifier.height(3.dp))
            Text(
                "クイズ形式 ・ 開いて答えを見る",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            reunion.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // v0.9.0：再会カードでも添付とブロック要約を見せる
        HomeAttachmentPreview(memo, attachmentFile, coverEnabled)
        BlockSummaryChips(memo)
        Spacer(Modifier.height(8.dp))

        PromptActions(
            primaryLabel = "そろそろやる",
            onPrimary = onWillDo,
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
    footer: String? = null,
    quiet: Boolean = false,
    attachmentFile: (Attachment) -> File? = { null },
    coverEnabled: Boolean = true,
) {
    MemoCardShell(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,

    ) {
        Text(
            memo.title,
            style = (if (quiet) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium)
                .copy(lineBreak = LineBreak.Heading),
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

    ) {
        Row(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            ) {
                Text("いつかやる？", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            memo.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            MemoLogic.normalElapsedLabel(memo, now) + "メモです。預けておけば、忘れかけた頃に浮かびます。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        PromptActions(
            primaryLabel = "いつかやるへ",
            onPrimary = onAccept,
            secondaryLabel = "このまま",
            onSecondary = onKeep,
        )
    }
}

/** 夕方のお知らせの案内。はじめて預けたあとに1度だけ出し、断ったら二度と出さない。 */
@Composable
private fun ReminderOfferCard(onAnswer: (Boolean) -> Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "浮かんだ日は、夕方にお知らせしますか？",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            PromptActions(
                primaryLabel = "お知らせして",
                onPrimary = { onAnswer(true) },
                secondaryLabel = "いらない",
                onSecondary = { onAnswer(false) },
            )
        }
    }
}

/**
 * v0.23.0：戻ってきたメモ。いつの自分が書いたかを添え、開かずにその場で選べる。
 * 「まだやらない」は「そろそろやる」と同じ大きさで並べ、断っている感じにしない。
 */
@Composable
private fun SurfacedCard(
    memo: Memo,
    now: Long,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onWillDo: () -> Unit,
    onDefer: () -> Unit,
    onComplete: () -> Unit,
    attachmentFile: (Attachment) -> File?,
    coverEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val declared = memo.willDoAt != null
    MemoCardShell(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Text(
            memo.title,
            style = MaterialTheme.typography.titleMedium.copy(lineBreak = LineBreak.Heading),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            MemoLogic.writtenLabel(memo, now) + if (declared) " ・ そろそろやる" else "",
            style = MaterialTheme.typography.bodySmall,
        )
        // 写真は思い出す手がかりになるので残す。模様だけの表紙は、選ぶ場所では出さない
        if (memo.attachments.isNotEmpty()) HomeAttachmentPreview(memo, attachmentFile, coverEnabled = false)
        BlockSummaryChips(memo)
        Spacer(Modifier.height(12.dp))
        val primary: @Composable (Modifier) -> Unit = { m ->
            UroboeButton(
                onClick = {
                    haptic.performHapticFeedback(
                        if (declared) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove,
                    )
                    if (declared) onComplete() else onWillDo()
                },
                kind = UroboeButtonKind.Primary,
                modifier = m,
            ) { Text(if (declared) "やった" else "そろそろやる") }
        }
        val later: @Composable (Modifier) -> Unit = { m ->
            UroboeButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDefer()
                },
                kind = UroboeButtonKind.Neutral,
                modifier = m,
            ) { Text("まだやらない") }
        }
        if (LocalDensity.current.fontScale >= LARGE_FONT_SCALE || LocalConfiguration.current.screenWidthDp < 350) {
            primary(Modifier.fillMaxWidth())
            later(Modifier.fillMaxWidth())
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                primary(Modifier.weight(1f))
                later(Modifier.weight(1f))
            }
        }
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
    val color = when {
        danger -> MaterialTheme.colorScheme.error
        primary -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    ListItem(
        headlineContent = { Text(text, color = color) },
        supportingContent = { Text(caption) },
        leadingContent = { ActionIcon(icon, color) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button) {
            haptic.performHapticFeedback(hapticType)
            onClick()
        },
    )
}


/**
 * ホーム右上の「メニュー」。書き出し・復元・夕方のお知らせ・このアプリについて。
 * 一覧の一番下に置かない（メモが増えると、初めての人はたどり着けない）。
 */
@Composable
fun HomeMenuButton(
    coverEnabled: Boolean,
    reminderEnabled: Boolean,
    onToggleCover: () -> Unit,
    onToggleReminder: () -> Unit,
    onAbout: () -> Unit,
    onExport: () -> Unit,
    onRestore: () -> Unit,
    onWipe: () -> Unit,
    onMenuVisibilityChange: (Boolean) -> Unit = {},
) {
    var menuOpen by remember { mutableStateOf(false) }
    if (menuOpen) DisposableEffect(Unit) {
        onMenuVisibilityChange(true)
        onDispose { onMenuVisibilityChange(false) }
    }
    Box {
        IconButton(onClick = { menuOpen = true }) {
            Icon(Icons.Default.MoreVert, "メニュー")
        }
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
        ) {
            SettingItem("表紙", coverEnabled) { menuOpen = false; onToggleCover() }
            SettingItem("夕方のお知らせ", reminderEnabled) { menuOpen = false; onToggleReminder() }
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

@Composable
private fun SettingItem(label: String, checked: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        trailingIcon = { Switch(checked, onCheckedChange = null) },
        modifier = Modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
        onClick = onClick,
    )
}

@Composable
private fun SaveWarning(onRetry: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 16.dp).semantics { liveRegion = LiveRegionMode.Assertive },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("保存できません。空き容量を確認してください。", Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = onRetry) { Text("再保存", color = MaterialTheme.colorScheme.onErrorContainer) }
    }
}

@Composable
private fun SearchResults(
    memos: List<Memo>,
    query: String,
    gridState: LazyGridState,
    onOpen: (Memo) -> Unit,
    onMenu: (Memo) -> Unit,
) {
    val filter = remember(query) { MemoLogic.SearchQuery(query) }
    var results by remember(memos, query) { mutableStateOf<List<Memo>?>(null) }
    LaunchedEffect(memos, filter) {
        results = withContext(Dispatchers.Default) {
            memos.filter { ensureActive(); filter.matches(it) }.sortedByDescending { it.updatedAt }
        }
    }
    val matches = results
    if (matches == null) {
        var loading by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { delay(120); loading = true }
        if (loading) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(1),
        state = gridState,
        modifier = Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 108.dp),
    ) {
        if (matches.isEmpty()) item {
            Text("一致するメモがありません", Modifier.padding(vertical = 24.dp)
                .semantics { liveRegion = LiveRegionMode.Polite })
        }
        items(matches, key = { it.id }) { memo ->
            MemoCardShell(onClick = { onOpen(memo) }, onLongClick = { onMenu(memo) }) {
                Text(memo.title, style = MaterialTheme.typography.titleMedium, maxLines = 2,
                    overflow = TextOverflow.Ellipsis)
                val excerpt = remember(memo, filter) { filter.excerpt(memo) }
                if (excerpt != null) Text(excerpt, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun Modifier.memoMotion(scope: LazyGridItemScope, reduced: Boolean): Modifier = with(scope) {
    if (reduced) this@memoMotion else this@memoMotion.animateItem(
        fadeInSpec = MotionTokens.fastFade(),
        placementSpec = MotionTokens.snappy(),
        fadeOutSpec = MotionTokens.fastFade(),
    )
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
    onReunionWillDo: (Memo) -> Unit = {},
    // v0.23.0：夕方のお知らせの案内（1度だけ）
    reminderOffer: Boolean = false,
    onReminderOfferAnswer: (Boolean) -> Unit = {},
    // v0.23.0：メモを手放したことがあるか（空の一覧の見せ方だけに使う）
    hasLetGo: Boolean = false,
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
    onWrite: () -> Unit = {},
    // v0.10.1：自動カバーの全体オン/オフ（カードの表紙。切替は右上のメニュー）
    coverEnabled: Boolean = true,
    searchQuery: String = "",
    searchOpen: Boolean = searchQuery.isNotBlank(),
    revealId: Long? = null,
    onRevealed: () -> Unit = {},
    onRetrySave: () -> Unit = {},
    onMenuVisibilityChange: (Boolean) -> Unit = {},
    gridState: LazyGridState = rememberLazyGridState(),
) {
    val shownMemos = data.memos
    val promptMemo = somedayPrompt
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
    val normalMemos = remember(shownMemos) { MemoLogic.sortNormal(shownMemos) }
    // 提案カードに出しているメモも、一覧には二重表示しない
    val gridNormalMemos = remember(normalMemos, promptMemo) {
        if (promptMemo != null) normalMemos.filter { it.id != promptMemo.id } else normalMemos
    }
    // v0.19.0：箱が増えても一覧を押し流さないよう、最初は一定数だけ出す（件数は見出しに常時出る）
    var somedayExpanded by rememberSaveable { mutableStateOf(false) }
    val boxVisible = if (somedayExpanded || boxMemos.size <= SOMEDAY_COLLAPSED_COUNT + 2) boxMemos
        else boxMemos.take(SOMEDAY_COLLAPSED_COUNT)
    // v0.6.2：スワイプは誤操作が多いという本人の声で廃止し、長押しメニューに置き換えた
    var menuMemo by remember { mutableStateOf<Memo?>(null) }
    val haptic = LocalHapticFeedback.current
    val openMenu: (Memo) -> Unit = { memo ->
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        menuMemo = memo
    }
    // v0.7.0：カードのタップにも軽い触覚を返し、「触れた」感触をそろえる
    val openDetail: (Memo) -> Unit = { memo ->
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onOpenDetail(memo.id)
    }

    // v0.5.2：本人の指示でメモは二列グリッド表示に変更（見出し類は全幅）
    val reduced = rememberReduceMotion()
    val width = LocalConfiguration.current.screenWidthDp
    val columns = when {
        LocalDensity.current.fontScale >= LARGE_FONT_SCALE -> (width / 340).coerceIn(1, 3)
        width < 350 -> 1
        width < 600 -> 2
        else -> (width / 200).coerceIn(3, 5)
    }
    LaunchedEffect(revealId, searchOpen) {
        val target = revealId ?: return@LaunchedEffect
        if (searchOpen) return@LaunchedEffect
        val index = gridNormalMemos.indexOfFirst { it.id == target }
        if (index >= 0) {
            val above = listOf(reunion != null, promptMemo != null, reminderOffer).count { it } +
                if (surfacedMemos.isEmpty()) 0 else 1 + surfacedMemos.size
            gridState.scrollToItem(if (index == 0) above else above + 1 + index)
        }
        onRevealed()
    }
    Column(Modifier.fillMaxSize()) {
        if (saveFailed) SaveWarning(onRetrySave)
        if (searchOpen) {
            SearchResults(shownMemos, searchQuery, gridState, openDetail, openMenu)
        } else if (data.memos.isEmpty()) {
            EmptyHome(hasLetGo, onWrite)
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // v0.7.3：今日が暦の節目のメモがあれば、並び順には混ぜず一番上に別枠で出す
                if (reunion != null) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        ReunionCard(
                            reunion = reunion,
                            onOpen = { openDetail(reunion.memo) },
                            onLongClick = { openMenu(reunion.memo) },
                            onWillDo = { onReunionWillDo(reunion.memo) },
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
                if (reminderOffer) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        ReminderOfferCard(onAnswer = onReminderOfferAnswer)
                    }
                }
                // 選ぶものが上にあるときは、使い方の一言で割り込まない
                if (surfacedMemos.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SectionTitle(
                            text = "そろそろやろう",
                            count = surfacedMemos.size,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    items(surfacedMemos, key = { it.id }, span = { GridItemSpan(maxLineSpan) }) { memo ->
                        SurfacedCard(
                            memo = memo,
                            now = now,
                            onClick = { openDetail(memo) },
                            onLongClick = { openMenu(memo) },
                            onWillDo = { onWillDo(memo) },
                            onDefer = { onDefer(memo) },
                            onComplete = { onComplete(memo) },
                            attachmentFile = attachmentFile,
                            coverEnabled = coverEnabled,
                            modifier = Modifier.memoMotion(this, reduced),
                        )
                    }
                }
                // 普通のメモ（新しい順）。アプリの入口は、ふつうのメモ帳として使える
                // ほかの区分にメモがあるときは、空の見出しを残さない
                if (gridNormalMemos.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SectionTitle(
                            text = "メモ",
                            count = gridNormalMemos.size,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    items(gridNormalMemos, key = { it.id }) { memo ->
                        MemoGridCard(
                            memo = memo,
                            footer = MemoLogic.normalElapsedLabel(memo, now),
                            onClick = { openDetail(memo) },
                            onLongClick = { openMenu(memo) },
                            attachmentFile = attachmentFile,
                            coverEnabled = coverEnabled,
                            modifier = Modifier.memoMotion(this, reduced),
                        )
                    }
                }
                // いつかやる（忘却曲線順）。忘れかけたものは上の「そろそろやろう」へ浮かぶ
                if (boxMemos.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SectionTitle(
                            text = "いつかやる",
                            count = boxMemos.size,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(boxVisible, key = { it.id }) { memo ->
                        MemoGridCard(
                            memo = memo,
                            footer = MemoLogic.dueStatusLabel(memo, now),
                            quiet = true,
                            onClick = { openDetail(memo) },
                            onLongClick = { openMenu(memo) },
                            attachmentFile = attachmentFile,
                            coverEnabled = coverEnabled,
                            modifier = Modifier.memoMotion(this, reduced),
                        )
                    }
                    if (boxVisible.size < boxMemos.size || somedayExpanded) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            TextButton(onClick = { somedayExpanded = !somedayExpanded }) {
                                Text(
                                    if (somedayExpanded) "たたむ" else "すべて見る（残り${boxMemos.size - boxVisible.size}件）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // v0.6.2：長押しメニュー（M3 ボトムシート）。スワイプ廃止後の状態変更の入口
    val currentMenuMemo = menuMemo
    if (currentMenuMemo != null) {
        DisposableEffect(Unit) {
            onMenuVisibilityChange(true)
            onDispose { onMenuVisibilityChange(false) }
        }
        ModalBottomSheet(
            onDismissRequest = { menuMemo = null },
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text(
                    currentMenuMemo.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                MemoActionRows(
                    memo = currentMenuMemo,
                    onWillDo = { menuMemo = null; onWillDo(currentMenuMemo) },
                    onClearWillDo = { menuMemo = null; onClearWillDo(currentMenuMemo) },
                    onDefer = { menuMemo = null; onDefer(currentMenuMemo) },
                    onToggleLowPriority = { normal ->
                        menuMemo = null
                        if (normal) onMoveToNormal(currentMenuMemo) else onMoveToSomedayBox(currentMenuMemo)
                    },
                    onComplete = { menuMemo = null; onComplete(currentMenuMemo) },
                )
                DeleteRow { menuMemo = null; onRequestDelete(currentMenuMemo) }
            }
        }
    }
}

/** メモの状態を変える操作。長押しと、開いたメモのメニューで同じ並び・同じ言葉を使う。 */
@Composable
private fun MemoActionRows(
    memo: Memo,
    onWillDo: () -> Unit,
    onClearWillDo: () -> Unit,
    onDefer: () -> Unit,
    onToggleLowPriority: (Boolean) -> Unit,
    onComplete: () -> Unit,
) {
    val done: @Composable (Boolean) -> Unit = { primary ->
        MenuActionRow("やった", "一覧から消える", ActionIconKind.CheckCircle, primary = primary,
            hapticType = HapticFeedbackType.LongPress, onClick = onComplete)
    }
    if (memo.lowPriority) {
        MenuActionRow("いつかやるへ", "忘れかけた頃に浮かぶ", ActionIconKind.Bookmark, primary = true) { onToggleLowPriority(false) }
        done(false)
        return
    }
    val declared = memo.willDoAt != null
    if (declared) done(true)
    else MenuActionRow("そろそろやる", "いちばん上に置く", ActionIconKind.ToTop, primary = true, onClick = onWillDo)
    MenuActionRow("まだやらない", "忘れかけた頃に、また浮かぶ", ActionIconKind.Clock, onClick = onDefer)
    if (declared) MenuActionRow("上から外す", "次に浮かぶ時期はそのまま", ActionIconKind.Undo, onClick = onClearWillDo)
    MenuActionRow("普通のメモへ", "もう浮かばない", ActionIconKind.Undo) { onToggleLowPriority(true) }
    if (!declared) done(false)
}

@Composable
private fun DeleteRow(onClick: () -> Unit) =
    MenuActionRow("削除する", "もう要らないとき。元には戻せません", ActionIconKind.Trash, danger = true, onClick = onClick)

// ---------------- 書く（全画面・Google Keep風の枠なし1欄） ----------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    onRetrySave: (() -> Unit)? = null,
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
    var body by rememberSaveable { mutableStateOf(createdMemo?.body.orEmpty()) }
    // IME が同じフレームに複数回入力を確定しても、親の再描画を待たず同じ下書きを更新する。
    var inputId by remember(createdId) { mutableStateOf(createdId) }
    fun bindDraft(id: Long?) {
        inputId = id
        onCreatedIdChange(id)
    }
    // プロセス再生成時、保存された入力と復旧した下書きの差分だけ反映する。
    LaunchedEffect(Unit) {
        if (createdId != null && createdMemo == null) {
            bindDraft(if (body.isNotBlank()) onCreate(body) else null)
        } else if (createdMemo != null && createdMemo.body != body && body.isNotBlank()) {
            onUpdate(createdMemo.id, body)
        }
    }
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
            Modifier.fillMaxSize().navigationBarsPadding().imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 最初の文字で入力欄が動かないよう、新規では表紙をヘッダー内に収める。
            val bandMemo = createdMemo
            if (bandMemo != null && coverApplies(bandMemo, coverEnabled)) {
                CoverHeaderBand(
                    memo = bandMemo,
                    compact = true,
                    onReroll = { onRerollCover(bandMemo.id) },
                    onBack = onDismiss,
                    writing = true,
                )
            } else {
                PlainHeaderBar(onBack = onDismiss, writing = createdMemo != null) {
                    if (createdMemo == null) Text("自動保存", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (onRetrySave != null) SaveWarning(onRetrySave)
            Column(Modifier.widthIn(max = 760.dp).fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 12.dp)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                ) {
                    OutlinedTextField(
                        value = body,
                        onValueChange = { raw ->
                            val text = raw.take(MAX_BODY_CHARS)
                            body = text
                            // v0.7.2（S-5）：保存する文字列と画面に出ている文字列を一致させる（trim は空判定にだけ使う）
                            val id = inputId
                            if (text.isNotBlank()) {
                                if (id == null) bindDraft(onCreate(text)) else onUpdate(id, text)
                            } else if (id != null) {
                                val memo = createdMemo
                                if (memo == null || (memo.attachments.isEmpty() && memo.blocks.isEmpty())) {
                                    if (onDiscardNew(id)) bindDraft(null)
                                } else {
                                    onUpdate(id, text)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                        minLines = 4,
                        placeholder = { Text("思いついたことを、ここに") },
                    )
                    Spacer(Modifier.height(10.dp))
                    val memo = createdMemo
                    val addPhoto = {
                        photoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    val addFile = { fileLauncher.launch(arrayOf("*/*")) }
                    if (memo == null) {
                        AddActionsRow(
                            onAddPhoto = addPhoto,
                            onAddFile = addFile,
                            onAddBlock = { type -> bindDraft(onCreateWithBlock(type)) },
                        )
                    } else {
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
                            onAddPhoto = addPhoto,
                            onAddFile = addFile,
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
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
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
                style = MaterialTheme.typography.labelLarge,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
    UroboeButton(
        onClick = wrappedClick,
        modifier = modifier,
        kind = kind,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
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
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    onRetrySave: (() -> Unit)? = null,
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
    // 本文が隠れないよう、狭い画面では操作を常時見える上部バーに集約する。
    val compact = LocalConfiguration.current.screenHeightDp < 480 ||
        (LocalDensity.current.fontScale >= 1.5f && LocalConfiguration.current.screenHeightDp < 720) ||
        (LocalDensity.current.fontScale >= 1.8f && LocalConfiguration.current.screenWidthDp < 480)
    val actionsVisible = !imeVisible && !forceActionsHidden && !compact
    var body by rememberSaveable(memo.id) { mutableStateOf(memo.body) }
    var question by rememberSaveable(memo.id) { mutableStateOf(memo.question ?: "") }
    var answer by rememberSaveable(memo.id) { mutableStateOf(memo.answer ?: "") }
    var quizAnswerRevealed by rememberSaveable(memo.id) { mutableStateOf(false) }
    val undoSaver = androidx.compose.runtime.saveable.listSaver<List<Triple<String, String, String>>, String>(
        save = { stack ->
            // 画面復帰用の履歴は末尾から最大32,000文字に制限する。
            var budget = 32_000
            stack.takeLastWhile {
                budget -= it.first.length + it.second.length + it.third.length
                budget >= 0
            }.flatMap { listOf(it.first, it.second, it.third) }
        },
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
    // 保存失敗後の再生成でも、復帰した編集を再入力せず保存できるようにする。
    LaunchedEffect(memo.id) {
        if (body != memo.body || question != memo.question.orEmpty() || answer != memo.answer.orEmpty()) {
            persist(body, question, answer)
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
    val reduceBackMotion = rememberReduceMotion()
    val backProgress = remember(memo.id, reduceBackMotion) { Animatable(0f) }
    val backScope = rememberCoroutineScope()
    PredictiveBackHandler(enabled = backHandlerEnabled) { progressFlow ->
        try {
            progressFlow.collect { event ->
                if (!reduceBackMotion) backProgress.snapTo(event.progress)
            }
            onBack()
        } catch (e: CancellationException) {
            if (!reduceBackMotion) backScope.launch {
                backProgress.animateTo(0f, MotionTokens.firm())
            }
            throw e
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize().graphicsLayer {
            val p = backProgress.value.coerceIn(0f, 1f)
            scaleX = 1f - 0.06f * p
            scaleY = 1f - 0.06f * p
            alpha = 1f - 0.25f * p
        },
    ) {
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // v0.16.0（本人指示）：カバーがあるメモは、カバーをヘッダー帯として出す。
            // v0.18.0（本人指示）：ヘッダーには戻る／戻す／メニューを置き、
            // 下へスクロールしたら隠れ、上へ戻したらスッと現れる。見切れ対策は Header.kt。
            HideOnScrollHeader(visible = compact || imeVisible || header.visible) {
                if (coverApplies(memo, coverEnabled)) {
                    CoverHeaderBand(
                        memo = memo,
                        compact = compact || imeVisible,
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
            if (onRetrySave != null) SaveWarning(onRetrySave)
            Column(Modifier.widthIn(max = 760.dp).fillMaxSize().nestedScroll(header.connection).padding(horizontal = 20.dp)) {
            // v0.5：状態は1行に統合（日付 ・ 寝かせ具合）。西暦と「作成：」は落とした
            val dueLabel = MemoLogic.dueStatusLabel(memo, now)
            val dueEmphasis = memo.willDoAt != null || MemoLogic.isDueForReview(memo, now)
            val dateShort = SimpleDateFormat("M月d日", Locale.JAPAN).format(Date(memo.createdAt))
            val statusLine = if (memo.lowPriority) {
                dateShort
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
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (dueEmphasis) FontWeight.Bold else FontWeight.Normal,
                    color = if (dueEmphasis) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp, bottom = 12.dp),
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
                    OutlinedTextField(
                        value = question,
                        onValueChange = { val v = it.take(MAX_BODY_CHARS); if (v != question) { pushHistory(1); question = v; persist(body, v, answer) } },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 1,
                        placeholder = { Text("質問") },
                    )
                    CharLimitNote(question.length)
                    Spacer(Modifier.height(12.dp))
                    // v0.7.0：答えは「開く」動き（広がり＋フェード）で出す（v0.7.1 U-4：減速設定時は即時）
                    val reduceMotionQuiz = rememberReduceMotion()
                    AnimatedVisibility(
                        visible = !quizAnswerRevealed,
                        exit = if (reduceMotionQuiz) ExitTransition.None else fadeOut(MotionTokens.fastFade()),
                    ) {
                        UroboeButton(
                            onClick = { quizAnswerRevealed = true },
                        ) {
                            Text("タップで答えを表示・編集")
                        }
                    }
                    AnimatedVisibility(
                        visible = quizAnswerRevealed,
                        enter = if (reduceMotionQuiz) EnterTransition.None
                            else expandVertically(MotionTokens.snappy()) + fadeIn(MotionTokens.fastFade()),
                    ) {
                        OutlinedTextField(
                            value = answer,
                            onValueChange = { val v = it.take(MAX_BODY_CHARS); if (v != answer) { pushHistory(2); answer = v; persist(body, question, v) } },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 4,
                            placeholder = { Text("答え") },
                        )
                    }
                    if (quizAnswerRevealed) CharLimitNote(answer.length)
                } else {
                    OutlinedTextField(
                        value = body,
                        onValueChange = { val v = it.take(MAX_BODY_CHARS); if (v != body) { pushHistory(0); body = v; persist(v, question, answer) } },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        placeholder = { Text("メモ") },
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
                // v0.16.0（本人指示）：写真／ファイル／ブロック追加はアイコンとラベルの一列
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
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            // v0.8.1：キーボード表示中は操作ボタン一式を隠す（actionsVisible）
            AnimatedVisibility(
                visible = actionsVisible,
                enter = if (reduceBackMotion) EnterTransition.None else
                    slideInVertically(MotionTokens.snappy()) { it / 2 } + fadeIn(MotionTokens.fastFade()),
                // IME にすぐ場所を譲る。退出中に誤タップできる時間も作らない。
                exit = ExitTransition.None,
            ) {
                DetailActions(memo, onWillDo, onDefer, onComplete, onToggleLowPriority)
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
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(
                memo.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            MemoActionRows(
                memo = memo,
                onWillDo = { onDismiss(); onWillDo() },
                onClearWillDo = { onDismiss(); onClearWillDo() },
                onDefer = { onDismiss(); onDefer() },
                onToggleLowPriority = { onDismiss(); onToggleLowPriority(it) },
                onComplete = { onDismiss(); onComplete() },
            )
            if (canReroll) {
                // 画面にとどまる操作なので、メニューだけ閉じる
                MenuActionRow("別のデザインにする", "表紙の色と模様を変える", ActionIconKind.Refresh) {
                    onDismiss(); onReroll()
                }
            }
            DeleteRow { onDismiss(); onRequestDelete() }
        }
    }
}

@Composable
private fun DetailActions(
    memo: Memo,
    onWillDo: () -> Unit,
    onDefer: () -> Unit,
    onComplete: () -> Unit,
    onToggleLowPriority: (Boolean) -> Unit,
) {
    // 一覧と同じ二択にする。所属の変更や削除は上部メニューから。
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp).height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val button = Modifier.weight(1f).fillMaxHeight()
        if (memo.lowPriority) {
            DetailActionButton("いつかやるへ", ActionIconKind.Bookmark, { onToggleLowPriority(false) },
                UroboeButtonKind.Primary, button)
            DetailActionButton("やった", ActionIconKind.CheckCircle, onComplete,
                UroboeButtonKind.Secondary, button, HapticFeedbackType.LongPress)
        } else {
            if (memo.willDoAt != null) {
                DetailActionButton("やった", ActionIconKind.CheckCircle, onComplete,
                    UroboeButtonKind.Primary, button, HapticFeedbackType.LongPress)
            } else {
                DetailActionButton("そろそろやる", ActionIconKind.ToTop, onWillDo,
                    UroboeButtonKind.Primary, button)
            }
            DetailActionButton("まだやらない", ActionIconKind.Clock, onDefer, UroboeButtonKind.Neutral, button)
        }
    }
}

@Composable
private fun EmptyHome(hasLetGo: Boolean, onWrite: () -> Unit) {
    val config = LocalConfiguration.current
    val title = MaterialTheme.typography.headlineSmall
    val available = minOf(440, config.screenWidthDp - 32) - 32
    val wrapTitle = with(LocalDensity.current) { title.fontSize.toDp().value * 11 > available }
    Box(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 440.dp).padding(horizontal = 16.dp),
        ) {
            if (hasLetGo) {
                ActionIcon(ActionIconKind.CheckCircle, MaterialTheme.colorScheme.primary, Modifier.size(40.dp))
                Spacer(Modifier.height(16.dp))
            }
            Text(
                when {
                    hasLetGo -> "ぜんぶ手放しました"
                    wrapTitle -> "忘れても、\nだいじょうぶ"
                    else -> "忘れても、だいじょうぶ"
                },
                style = title.copy(lineBreak = LineBreak.Heading),
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(12.dp))
            Text(
                if (hasLetGo) "また何か浮かんだら、ここに。" else
                    "メモはこの端末に残ります。\n「いつかやる」に入れると、3日後にまた浮かびます。",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            UroboeButton(
                onClick = onWrite,
                kind = UroboeButtonKind.Primary,
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "新しいメモを書く" },
            ) {
                Icon(Icons.Default.Edit, null)
                Spacer(Modifier.width(8.dp))
                Text("メモを書く")
            }
        }
    }
}

@Composable
fun GuideScreen(onDismiss: () -> Unit) {
    BackHandler { onDismiss() }
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("メモの使い方", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            Text("書いたメモは自動で保存されます。写真やファイル、チェックリストなどの部品も追加できます。")
            Text("あとで思い出したいメモは、開くか長押しして「いつかやるへ」。最初は3日後に一覧の上に浮かびます。")
            Text("「そろそろやる」で上に残し、「まだやらない」でまた後に。「やった」で一覧から消え、直後なら元に戻せます。")
            Text("表紙の色や模様は、メモを開いたときのメニューから変えられます。")
            UroboeButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("とじる") }
        }
    }
}
