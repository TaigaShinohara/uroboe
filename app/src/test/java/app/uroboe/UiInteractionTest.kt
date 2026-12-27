package app.uroboe

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 実機なし検証の標準（2026-11-23）：画面遷移と操作のコールバック配線を JVM 上で確認する。
 * スワイプそのものの判定は既存の単体テスト（MemoLogicTest）と実機確認に委ね、
 * ここでは「タップで正しい行き先につながるか」を見る。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-420dpi")
class UiInteractionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun openNewMemo(): MemoStore {
        val context = composeRule.activity
        context.getSharedPreferences("uroboe_prefs", Context.MODE_PRIVATE)
            .edit().putBoolean("onboarded", true).commit()
        val store = MemoStore(context)
        composeRule.setContent { UroboeTheme { UroboeApp(store) } }
        composeRule.onNodeWithContentDescription("新しいメモを書く").performClick()
        return store
    }

    @Test
    fun searchCanBeClosedToRestoreTheList() {
        openNewMemo()
        composeRule.onNode(hasSetTextAction()).performTextInput("検索用メモ")
        composeRule.onNodeWithContentDescription("前の画面に戻る").performClick()
        composeRule.onNodeWithContentDescription("検索").performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput("該当なし")
        composeRule.onNodeWithText("検索用メモ").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("検索を閉じる").performClick()
        composeRule.onNodeWithText("検索用メモ").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w720dp-h360dp-land-420dpi")
    fun compactEditorKeepsActionsInMenu() {
        var deleted = false
        composeRule.setContent {
            UroboeTheme {
                EditScreen(
                    memo = TestFixtures.dueMemo(), now = TestFixtures.NOW,
                    onBack = {}, onEdit = { _, _, _ -> }, onWillDo = {},
                    onDefer = {}, onComplete = {}, onToggleLowPriority = {}, onRequestDelete = { deleted = true },
                )
            }
        }
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
        composeRule.onNodeWithText("そろそろやる").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("メニューを開く").performClick()
        composeRule.onNodeWithText("そろそろやる").assertIsDisplayed()
        composeRule.onNodeWithText("削除する").performScrollTo().assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertTrue(deleted) }
    }

    @Test
    fun completingLastSearchResultClearsSearchEvenAfterUndo() {
        val store = openNewMemo()
        composeRule.onNode(hasSetTextAction()).performTextInput("終了")
        composeRule.onNodeWithContentDescription("前の画面に戻る").performClick()
        composeRule.onNodeWithContentDescription("検索").performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput("終了")
        composeRule.runOnIdle { check(store.completeMemo(store.data.value.memos.single().id, "完了")) }
        composeRule.onNodeWithContentDescription("検索を閉じる").assertDoesNotExist()
        composeRule.runOnIdle { store.undoLatestNotice() }
        composeRule.onNodeWithContentDescription("検索").assertIsDisplayed()
        composeRule.onNodeWithText("終了").assertIsDisplayed()
    }

    private fun showBlock(block: MemoBlock) {
        val blocks = androidx.compose.runtime.mutableStateOf(listOf(block))
        composeRule.setContent {
            UroboeTheme(darkTheme = true) {
                BlocksSection(TestFixtures.dueMemo().copy(blocks = blocks.value), { null },
                    { blocks.value = it }, {}, {}, { "next" })
            }
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h900dp-420dpi")
    fun narrowCalendarExposesSelectionAndDayTargets() {
        showBlock(MemoBlock("calendar", BlockType.CALENDAR, selectedDate = "2027-01-01"))
        composeRule.onNodeWithContentDescription("2027年1月1日金曜日", substring = true).assertIsSelected()
        composeRule.onNodeWithContentDescription("2027年1月2日土曜日", substring = true)
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick().assertIsSelected()
    }

    @Test
    fun starsExposeCurrentRatingAndClear() {
        showBlock(MemoBlock("rating", BlockType.RATING))
        val star = composeRule.onNodeWithContentDescription("星4に設定")
        star.performClick().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "現在の評価は5段階中4"))
        composeRule.onNodeWithText("クリア").performClick()
        star.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "未評価"))
    }

    @Test
    fun tableAnnouncesCellCoordinates() {
        showBlock(MemoBlock("cells", BlockType.CELLS, cells = listOf(listOf("A", "B"), listOf("C", "D"))))
        composeRule.onNodeWithContentDescription("2行2列").assertHeightIsAtLeast(48.dp).performTextInput("E")
    }

    @Test
    fun writeClearsBodyButKeepsItsAttachment() {
        val store = openNewMemo()
        composeRule.onNode(hasSetTextAction()).performTextInput("消す本文")
        val id = store.data.value.memos.single().id
        composeRule.runOnIdle {
            checkNotNull(store.importAttachment(id, byteArrayOf(1, 2).inputStream(), "添付.pdf", "application/pdf"))
        }
        composeRule.onNodeWithText("添付.pdf").assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).performTextClearance()
        composeRule.onNodeWithContentDescription("前の画面に戻る").performClick()

        val stored = MemoStore(composeRule.activity).data.value.memos.single()
        assertEquals("", stored.body)
        assertEquals("添付.pdf", stored.attachments.single().fileName)
    }

    @Test
    fun choosingBlockTypeCreatesDraftOnlyAfterSelection() {
        val store = openNewMemo()
        // v0.16.0：追加ボタンはアイコンのみ（読み上げ名で操作する）
        composeRule.onNodeWithContentDescription("部品を追加").performClick()
        composeRule.onNodeWithText("チェックボックス").assertIsDisplayed()
        assertTrue(store.data.value.memos.isEmpty())

        composeRule.onNodeWithText("チェックボックス").performClick()
        composeRule.onNodeWithContentDescription("部品を追加").assertIsDisplayed()
        assertEquals(BlockType.CHECK, store.data.value.memos.single().blocks.single().type)
    }

    @Test
    fun removingBlockRequiresConfirmation() {
        val memo = TestFixtures.dueMemo().copy(blocks = listOf(MemoBlock("counter", BlockType.COUNTER)))
        var blocks = memo.blocks
        composeRule.setContent {
            UroboeTheme {
                BlocksSection(
                    memo = memo,
                    fileFor = { null },
                    onBlocksChange = { blocks = it },
                    onPickPlayerMedia = {},
                    onOpenAttachment = {},
                    onNewBlockId = { "new" },
                )
            }
        }
        composeRule.onNodeWithText("削除").performClick()
        composeRule.onNodeWithText("「カウンター」を削除しますか？").assertIsDisplayed()
        assertEquals(1, blocks.size)
        composeRule.onNodeWithText("やめる").performClick()
        assertEquals(1, blocks.size)
        composeRule.onNodeWithText("削除").performClick()
        composeRule.onNodeWithText("削除する").performClick()
        assertTrue(blocks.isEmpty())
    }

    /**
     * v0.6.0 の回帰防止：画面振り分け（AnimatedContent）にホームの受け皿が無く、
     * 起動しても何も表示されない不具合があった。個別画面ではなくアプリ本体
     * （UroboeApp）を組み立てて、ホームに実際に内容が出ることを確認する。
     */
    @Test
    fun app_home_rendersContent() {
        val context = composeRule.activity
        context.getSharedPreferences("uroboe_prefs", Context.MODE_PRIVATE)
            .edit().putBoolean("onboarded", true).apply()
        val store = MemoStore(context)
        composeRule.setContent {
            UroboeTheme {
                UroboeApp(store)
            }
        }
        composeRule.onNodeWithText("うろぼえ").assertIsDisplayed()
        composeRule.onNodeWithText("まだメモがありません").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("メニュー").assertIsDisplayed()
        composeRule.onAllNodesWithText("その他").assertCountEquals(0)
    }

    @Test
    fun home_tapCard_opensDetail() {
        var openedId: Long? = null
        composeRule.setContent {
            UroboeTheme {
                SingleScreen(
                    data = StoreData(TestFixtures.sampleMemos()),
                    now = TestFixtures.NOW,
                    saveFailed = false,
                    onOpenDetail = { openedId = it }, onDefer = {}, onMoveToNormal = {},
                    onMoveToSomedayBox = {}, onRequestDelete = {},
                    onWillDo = {}, onComplete = {},
                )
            }
        }
        composeRule.onNodeWithText("Devinの契約をどうするか決める").performClick()
        assertEquals(TestFixtures.willDoMemo().id, openedId)
    }

    @Test
    fun home_reunionCard_willDoAndDismissCallbacks() {
        var chosenId: Long? = null
        var dismissedId: Long? = null
        val reunionMemo = TestFixtures.reunionMemo()
        composeRule.setContent {
            UroboeTheme {
                SingleScreen(
                    data = StoreData(TestFixtures.sampleMemos() + reunionMemo),
                    now = TestFixtures.NOW,
                    saveFailed = false,
                    reunion = MemoLogic.Reunion(reunionMemo, MemoLogic.ReunionKind.DAYS_100),
                    onReunionWillDo = { chosenId = it.id },
                    onReunionDismiss = { dismissedId = it.id },
                    onOpenDetail = {}, onDefer = {}, onMoveToNormal = {},
                    onMoveToSomedayBox = {}, onRequestDelete = {},
                    onWillDo = {}, onComplete = {},
                )
            }
        }
        composeRule.onAllNodesWithText("そろそろやる").onFirst().performClick()
        assertEquals(reunionMemo.id, chosenId)
        composeRule.onNodeWithText("とじる").performClick()
        assertEquals(reunionMemo.id, dismissedId)
    }

    @Test
    fun home_menu_exportIsReachable() {
        var exported = false
        composeRule.setContent {
            UroboeTheme {
                HomeMenuButton(
                    coverEnabled = true,
                    reminderEnabled = false,
                    onToggleCover = {},
                    onToggleReminder = {},
                    onAbout = {},
                    onExport = { exported = true },
                    onRestore = {},
                    onWipe = {},
                )
            }
        }
        composeRule.onNodeWithContentDescription("メニュー").performClick()
        composeRule.onNodeWithText("データを書き出す").assertIsDisplayed().performClick()
        assertTrue(exported)
    }

    @Test
    fun home_menu_coverToggleIsReachable() {
        var toggled = false
        composeRule.setContent {
            UroboeTheme {
                HomeMenuButton(
                    coverEnabled = true,
                    reminderEnabled = false,
                    onToggleCover = { toggled = true },
                    onToggleReminder = {},
                    onAbout = {},
                    onExport = {},
                    onRestore = {},
                    onWipe = {},
                )
            }
        }
        composeRule.onNodeWithContentDescription("メニュー").performClick()
        composeRule.onNodeWithText("表紙：オン（タップでオフ）").assertIsDisplayed().performClick()
        assertTrue(toggled)
    }

    @Test
    fun write_autoSave_createUpdateDiscard() {
        val created = mutableListOf<String>()
        val updated = mutableListOf<Pair<Long, String>>()
        val discarded = mutableListOf<Long>()
        composeRule.setContent {
            UroboeTheme {
                val createdIdState = androidx.compose.runtime.remember {
                    androidx.compose.runtime.mutableStateOf<Long?>(null)
                }
                WriteScreen(
                    createdId = createdIdState.value,
                    onCreatedIdChange = { createdIdState.value = it },
                    createdMemo = null,
                    onDismiss = {},
                    onCreate = { body -> created.add(body); 42L },
                    onUpdate = { id, body -> updated.add(id to body) },
                    onDiscardNew = { id -> discarded.add(id) },
                    onCreateWithBlock = { 42L },
                )
            }
        }
        // 編集可能ノードを直接掴む（ヒント文字で探すと再構成でノードが入れ替わり入力に失敗する）
        composeRule.onNode(hasSetTextAction()).performTextInput("買い物")
        assertEquals(listOf("買い物"), created)
        composeRule.onNode(hasSetTextAction()).performTextInput("リスト")
        assertTrue(updated.isNotEmpty())
        assertEquals(42L to "買い物リスト", updated.last())
        // 全部消すと作りかけは破棄される
        composeRule.onNode(hasSetTextAction()).performTextClearance()
        assertEquals(listOf(42L), discarded)
    }

    @Test
    fun home_longPressCard_opensMenuAndMovesToNormal() {
        var normalId: Long? = null
        composeRule.setContent {
            UroboeTheme {
                SingleScreen(
                    data = StoreData(TestFixtures.sampleMemos()),
                    now = TestFixtures.NOW,
                    saveFailed = false,
                    onOpenDetail = {}, onDefer = {},
                    onMoveToNormal = { normalId = it.id },
                    onMoveToSomedayBox = {}, onRequestDelete = {},
                    onWillDo = {}, onComplete = {},
                )
            }
        }
        // v0.20.0：浮かんでいる「いつかやる」は、長押しメニューの「普通のメモへ」で忘却曲線から外せる
        composeRule.onNodeWithText("確定申告の領収書をまとめる")
            .performSemanticsAction(SemanticsActions.OnLongClick)
        composeRule.onNodeWithText("普通のメモへ").performClick()
        assertEquals(TestFixtures.dueMemo().id, normalId)
    }

    @Test
    fun home_longPressNormalMemo_movesToSomedayBox() {
        var boxId: Long? = null
        composeRule.setContent {
            UroboeTheme {
                SingleScreen(
                    data = StoreData(TestFixtures.sampleMemos()),
                    now = TestFixtures.NOW,
                    saveFailed = false,
                    onOpenDetail = {}, onDefer = {},
                    onMoveToNormal = {},
                    onMoveToSomedayBox = { boxId = it.id }, onRequestDelete = {},
                    onWillDo = {}, onComplete = {},
                )
            }
        }
        // v0.20.0：普通のメモは長押しメニューの「いつかやるへ」で忘却曲線に乗せる
        composeRule.onNodeWithText("いつか行きたい温泉リストを作る")
            .performSemanticsAction(SemanticsActions.OnLongClick)
        composeRule.onNodeWithText("いつかやるへ").performClick()
        assertEquals(TestFixtures.somedayMemo().id, boxId)
    }

    @Test
    fun home_somedayPrompt_answersWithAcceptOrKeep() {
        val answers = mutableListOf<Pair<Long, Boolean>>()
        val prompt = TestFixtures.somedayMemo()
        composeRule.setContent {
            UroboeTheme {
                SingleScreen(
                    data = StoreData(TestFixtures.sampleMemos()),
                    now = TestFixtures.NOW,
                    saveFailed = false,
                    somedayPrompt = prompt,
                    onSomedayPromptAnswer = { memo, accept -> answers += memo.id to accept },
                    onOpenDetail = {}, onDefer = {},
                    onMoveToNormal = {}, onMoveToSomedayBox = {}, onRequestDelete = {},
                    onWillDo = {}, onComplete = {},
                )
            }
        }
        composeRule.onNodeWithText("いつかやる？").assertExists()
        // 提案中のメモは、普通のメモの一覧に二重表示しない
        composeRule.onAllNodesWithText("いつか行きたい温泉リストを作る").assertCountEquals(1)
        composeRule.onNodeWithText("このまま").performClick()
        composeRule.onNodeWithText("いつかやるへ").performClick()
        assertEquals(listOf(prompt.id to false, prompt.id to true), answers)
    }

    @Test
    fun onboarding_startWriting_andReplayJustCloses() {
        var wrote = false
        var dismissed = false
        composeRule.setContent {
            UroboeTheme {
                OnboardingScreen(
                    mode = OnboardingMode.FirstLaunch,
                    onWrite = { wrote = true },
                    onDismiss = { dismissed = true },
                )
            }
        }
        composeRule.onNodeWithText("忘れても、だいじょうぶ").assertIsDisplayed()
        composeRule.onAllNodesWithText("どのタイプに近い？").assertCountEquals(0)
        composeRule.onNodeWithText("書いてみる").performClick()
        assertTrue(wrote)
        assertTrue(!dismissed)
    }

    @Test
    fun firstLaunch_writesAMemoAndReturnsHome() {
        val context = composeRule.activity
        context.getSharedPreferences("uroboe_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val dir = java.io.File(context.cacheDir, "first-launch-${System.nanoTime()}").apply { mkdirs() }
        val store = MemoStore(dir, context.applicationContext)
        composeRule.setContent { UroboeTheme { UroboeApp(store) } }
        composeRule.onNodeWithText("書いてみる").performClick()
        composeRule.onNodeWithText("思いついたことを、ここに").assertIsDisplayed()
        composeRule.onNodeWithText("戻ると、保存されます。").assertIsDisplayed()
        composeRule.onNodeWithText("写真", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).performTextInput("牛乳を買う")
        composeRule.onNodeWithContentDescription("前の画面に戻る").performClick()
        composeRule.onNodeWithText("牛乳を買う").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("メニュー").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("新しいメモを書く").assertIsDisplayed()
    }

    @Test
    fun edit_undoRestoresOriginalWithoutLooping() {
        var currentMemo = TestFixtures.dueMemo().copy(body = "元の本文")
        composeRule.setContent {
            UroboeTheme {
                val memoState = androidx.compose.runtime.remember {
                    androidx.compose.runtime.mutableStateOf(currentMemo)
                }
                EditScreen(
                    memo = memoState.value,
                    now = TestFixtures.NOW,
                    onBack = {},
                    onEdit = { body, q, a ->
                        val updated = memoState.value.copy(body = body, question = q, answer = a)
                        memoState.value = updated
                        currentMemo = updated
                    },
                    onWillDo = {},
                    onDefer = {},
                    onComplete = {},
                    onToggleLowPriority = {},
                    onRequestDelete = {},
                )
            }
        }
        // 1秒以内の連続入力でも履歴が逆転・ループせず、1回の戻すで元の本文に戻る
        composeRule.onNode(hasSetTextAction()).performTextInput("1")
        composeRule.onNode(hasSetTextAction()).performTextInput("2")
        composeRule.onNode(hasSetTextAction()).performTextInput("3")
        composeRule.onNodeWithContentDescription("編集を1つ元に戻す").performClick()
        assertEquals("元の本文", currentMemo.body)
        composeRule.onNodeWithContentDescription("編集を1つ元に戻す").assertIsNotEnabled()
    }

    // v0.18.0：開いたメモのヘッダーにメニューがあり、各種操作に配線されている
    @Test
    fun edit_menuButtonOpensSheetAndRunsActions() {
        var deleteRequested = 0
        var rerolled = 0
        composeRule.setContent {
            UroboeTheme {
                EditScreen(
                    memo = TestFixtures.dueMemo(),
                    now = TestFixtures.NOW,
                    onBack = {},
                    onEdit = { _, _, _ -> },
                    onWillDo = {},
                    onDefer = {},
                    onComplete = {},
                    onToggleLowPriority = {},
                    onRequestDelete = { deleteRequested++ },
                    onRerollCover = { rerolled++ },
                )
            }
        }
        composeRule.onNodeWithContentDescription("前の画面に戻る").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("メニューを開く").performClick()
        composeRule.onNodeWithText("別のデザインにする").performClick()
        assertEquals(1, rerolled)
        composeRule.onNodeWithContentDescription("メニューを開く").performClick()
        composeRule.onNodeWithText("削除する").performClick()
        assertEquals(1, deleteRequested)
    }

    @Test
    fun coverDetailSurvivesCancelledBackAndReopens() {
        val store = openNewMemo()
        composeRule.onNode(hasSetTextAction()).performTextInput("表紙の往復")
        composeRule.onNodeWithContentDescription("前の画面に戻る").performClick()
        composeRule.onNodeWithText("表紙の往復").performClick()
        composeRule.onNodeWithContentDescription("メニューを開く").assertIsDisplayed()
        val dispatcher = composeRule.activity.onBackPressedDispatcher
        composeRule.runOnIdle {
            dispatcher.dispatchOnBackStarted(androidx.activity.BackEventCompat(0f, 0f, 0f, 0))
        }
        composeRule.runOnIdle {
            dispatcher.dispatchOnBackProgressed(androidx.activity.BackEventCompat(60f, 0f, 0.7f, 0))
        }
        composeRule.runOnIdle { dispatcher.dispatchOnBackCancelled() }
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
        val memo = store.data.value.memos.single()
        repeat(3) { composeRule.runOnIdle { store.rerollCover(memo.id) } }
        composeRule.onNodeWithContentDescription("前の画面に戻る").performClick()
        composeRule.onNodeWithText("表紙の往復").performClick()
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
        assertEquals(memo.coverSeed + 3, store.data.value.memos.single().coverSeed)
    }

    @Test
    fun fiftyMemosKeepCreationReachableAfterScrolling() {
        val context = composeRule.activity
        context.getSharedPreferences("uroboe_prefs", Context.MODE_PRIVATE)
            .edit().putBoolean("onboarded", true).commit()
        val store = MemoStore(context)
        repeat(50) { store.addMemo("一覧テスト $it") }
        composeRule.setContent { UroboeTheme { UroboeApp(store) } }
        val fab = composeRule.onNodeWithContentDescription("新しいメモを書く")
        val expanded = fab.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.width
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(45)
        val collapsed = fab.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.width
        assertTrue("expanded=$expanded collapsed=$collapsed", collapsed < expanded)
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        assertEquals(expanded, fab.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.width, 1f)
    }

    @Test
    @Config(qualifiers = "w320dp-h680dp-320dpi")
    fun darkEditorReachesEveryBlock() {
        val memo = TestFixtures.freshMemo().copy(blocks = BlockType.entries.map {
            MemoLogic.newBlock(it, it.name)
        })
        composeRule.setContent {
            UroboeTheme(darkTheme = true, dynamicColor = false) {
                EditScreen(
                    memo = memo, now = TestFixtures.NOW,
                    onBack = {}, onEdit = { _, _, _ -> }, onWillDo = {}, onDefer = {},
                    onComplete = {}, onToggleLowPriority = {}, onRequestDelete = {},
                )
            }
        }
        BlockType.entries.forEach {
            composeRule.onNodeWithText(MemoLogic.blockTypeLabel(it)).performScrollTo().assertIsDisplayed()
        }
    }
}
