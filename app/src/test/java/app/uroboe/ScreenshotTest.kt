package app.uroboe

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 実機なし検証の標準（2026-11-23）：主要画面を JVM 上で描画し、
 * スクリーンショット（Roborazzi のゴールデン記録／照合）と
 * セマンティクス構造チェック（主要ノードが表示され、高さ 0 に潰れていないこと）で
 * レイアウト崩壊・見切れを交付前に捕まえる。
 *
 * 撮影は Roborazzi core の View.captureRoboImage(file) を直接使う
 * （RoborazziRule／Compose 拡張経由はこの環境では動かなかったため）。
 * 画素レベルの真っ白チェックは Robolectric の描画経路差で空振りが続いたため、
 * レイアウト結果（bounds）で判定する方式に切り替えた。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-420dpi")
class ScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    /** 実アプリ（MainActivity）と同じテーマと紙背景を再現する（v0.6.0：UroboeTheme が正本） */
    @Composable
    private fun AppShell(content: @Composable () -> Unit) {
        UroboeTheme(dynamicColor = false) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) { content() }
        }
    }

    private fun capture(name: String) {
        composeRule.waitForIdle()
        composeRule.activity.window.decorView.captureRoboImage(
            file = File("src/test/screenshots/$name.png")
        )
    }

    /** 指定テキストのノードが表示され、高さ 0 に潰れていないことを確認する */
    private fun assertNodeHealthy(text: String, substring: Boolean = false) {
        val node = composeRule.onNodeWithText(text, substring = substring)
            .assertIsDisplayed()
            .fetchSemanticsNode()
        assertTrue("ノードの高さが0です（レイアウト崩壊の疑い）: $text", node.boundsInRoot.height > 0f)
        assertTrue("ノードの幅が0です（レイアウト崩壊の疑い）: $text", node.boundsInRoot.width > 0f)
    }

    /** v0.16.0：アイコンのみのボタンは読み上げ名（contentDescription）で確かめる。 */
    private fun assertDescHealthy(desc: String) {
        val node = composeRule.onNodeWithContentDescription(desc)
            .assertIsDisplayed()
            .fetchSemanticsNode()
        assertTrue("ノードの高さが0です（レイアウト崩壊の疑い）: $desc", node.boundsInRoot.height > 0f)
        assertTrue("ノードの幅が0です（レイアウト崩壊の疑い）: $desc", node.boundsInRoot.width > 0f)
    }

    @Test
    fun home_withMemos() {
        composeRule.setContent {
            AppShell {
                SingleScreen(
                    data = StoreData(TestFixtures.sampleMemos()),
                    now = TestFixtures.NOW,
                    saveFailed = false,
                    onOpenDetail = {}, onDefer = {}, onMoveToNormal = {},
                    onMoveToSomedayBox = {}, onRequestDelete = {},
                    onWillDo = {}, onComplete = {},
                )
            }
        }
        capture("home_with_memos")
        assertNodeHealthy("そろそろやろう")
        assertNodeHealthy("Devinの契約をどうするか決める")
        assertNodeHealthy("いつか行きたい温泉リストを作る")
        // v0.20.0：普通のメモ（新しい順）と、いつかやるの箱
        assertNodeHealthy("メモ")
        assertNodeHealthy("いつかやる")
    }

    @Test
    fun home_withReunion() {
        val reunionMemo = TestFixtures.reunionMemo()
        composeRule.setContent {
            AppShell {
                SingleScreen(
                    data = StoreData(TestFixtures.sampleMemos() + reunionMemo),
                    now = TestFixtures.NOW,
                    saveFailed = false,
                    reunion = MemoLogic.Reunion(reunionMemo, MemoLogic.ReunionKind.DAYS_100),
                    onReunionWillDo = {}, onReunionDismiss = {},
                    onOpenDetail = {}, onDefer = {}, onMoveToNormal = {},
                    onMoveToSomedayBox = {}, onRequestDelete = {},
                    onWillDo = {}, onComplete = {},
                )
            }
        }
        capture("home_with_reunion")
        assertNodeHealthy("きょうの再会")
        assertNodeHealthy("確定申告の控えを机の引き出しにしまう")
        assertNodeHealthy("100日前のきみが書いたメモだよ。おかえり。")
        composeRule.onAllNodesWithText("そろそろやる").onFirst().assertIsDisplayed()
        assertNodeHealthy("とじる")
    }

    @Test
    fun home_withSomedayPrompt() {
        // v0.20.0：普通のメモが1週間そのままなら「いつかやる？」と1件だけ聞く
        val prompt = TestFixtures.somedayMemo()
        composeRule.setContent {
            AppShell {
                SingleScreen(
                    data = StoreData(TestFixtures.sampleMemos()),
                    now = TestFixtures.NOW,
                    saveFailed = false,
                    somedayPrompt = prompt,
                    onOpenDetail = {}, onDefer = {}, onMoveToNormal = {},
                    onMoveToSomedayBox = {}, onRequestDelete = {},
                    onWillDo = {}, onComplete = {},
                )
            }
        }
        capture("home_with_someday_prompt")
        assertNodeHealthy("いつかやる？")
        assertNodeHealthy("いつかやるへ")
        assertNodeHealthy("このまま")
    }

    @Test
    fun home_empty() {
        composeRule.setContent {
            AppShell {
                SingleScreen(
                    data = StoreData(emptyList()),
                    now = TestFixtures.NOW,
                    saveFailed = false,
                    onOpenDetail = {}, onDefer = {}, onMoveToNormal = {},
                    onMoveToSomedayBox = {}, onRequestDelete = {},
                    onWillDo = {}, onComplete = {},
                )
            }
        }
        capture("home_empty")
        assertNodeHealthy("忘れても、だいじょうぶ")
    }

    @Test
    fun expressive_loadingIndicator() {
        composeRule.setContent {
            AppShell {
                Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                    LoadingIndicator()
                }
            }
        }
        capture("expressive_loading")
        val node = composeRule.onNodeWithContentDescription("読み込み中")
            .assertIsDisplayed()
            .fetchSemanticsNode()
        assertTrue("ローディング指標の高さが0です", node.boundsInRoot.height > 0f)
        assertTrue("ローディング指標の幅が0です", node.boundsInRoot.width > 0f)
    }

    @Test
    fun firstLaunchLargeText() {
        composeRule.setContent {
            AppShell {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                    val dir = File(composeRule.activity.cacheDir, "first-large").apply { mkdirs() }
                    UroboeApp(remember { MemoStore(dir) })
                }
            }
        }
        capture("onboarding_first")
        assertNodeHealthy("忘れても、\nだいじょうぶ")
        assertDescHealthy("新しいメモを書く")
        assertNodeHealthy("この端末に残ります", substring = true)
    }

    @Test
    fun writeScreen() {
        composeRule.setContent {
            AppShell {
                WriteScreen(
                    createdId = null,
                    onCreatedIdChange = {},
                    createdMemo = null,
                    onDismiss = {},
                    onCreate = { 1L },
                    onUpdate = { _, _ -> },
                    onDiscardNew = { true },
                    onCreateWithBlock = { 42L },
                )
            }
        }
        capture("write")
        val field = composeRule.onNode(hasSetTextAction()).assertIsDisplayed().fetchSemanticsNode()
        assertTrue("入力欄の高さが0です（レイアウト崩壊の疑い）", field.boundsInRoot.height > 0f)
    }

    @Test
    fun editScreen_dueMemo() {
        composeRule.setContent {
            AppShell {
                EditScreen(
                    memo = TestFixtures.dueMemo(),
                    now = TestFixtures.NOW,
                    onBack = {}, onEdit = { _, _, _ -> }, onWillDo = {},
                    onDefer = {}, onComplete = {}, onToggleLowPriority = {},
                    onRequestDelete = {},
                )
            }
        }
        capture("edit_due")
        assertNodeHealthy("忘れかけています", substring = true)
        assertNodeHealthy("そろそろやる")
        assertNodeHealthy("まだやらない")
        composeRule.onNodeWithText("やった").assertDoesNotExist()
        assertDescHealthy("メニューを開く")
    }

    /**
     * v0.8.1：キーボード表示中（forceActionsHidden）は操作ボタンが消え、
     * 本文だけが残ることを確かめる（本人の指摘「編集時にボタンがじゃま」への対応）。
     */
    @Test
    fun menu_rows() {
        // v0.8.2：長押しメニューの各行に専用アイコンを表示する（本人の希望）。
        // 実シートは別ウィンドウ描画で撮影できないため、行そのもの（実物の MenuActionRow）を並べて撮る。
        // シートが開いて操作できること自体は UiInteractionTest が担保する。
        composeRule.setContent {
            UroboeTheme(dynamicColor = false) {
                androidx.compose.material3.Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.surface,
                ) {
                    androidx.compose.foundation.layout.Column(
                        Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        MenuActionRow("そろそろやる", "いちばん上に置く", ActionIconKind.ToTop, primary = true) {}
                        MenuActionRow("まだやらない", "忘れかけた頃に、また浮かぶ", ActionIconKind.Clock) {}
                        MenuActionRow("普通のメモへ", "もう浮かばない", ActionIconKind.Undo) {}
                        MenuActionRow("やった", "一覧から消える", ActionIconKind.CheckCircle) {}
                        MenuActionRow("いつかやるへ", "忘れかけた頃に浮かぶ", ActionIconKind.Bookmark, primary = true) {}
                        MenuActionRow("削除する", "もう要らないとき。元には戻せません", ActionIconKind.Trash, danger = true) {}
                    }
                }
            }
        }
        capture("menu_rows")
        assertNodeHealthy("いちばん上に置く")
        assertNodeHealthy("忘れかけた頃に、また浮かぶ")
        assertNodeHealthy("もう浮かばない")
        assertNodeHealthy("忘れかけた頃に浮かぶ")
        assertNodeHealthy("一覧から消える")
    }

    @Test
    fun editScreen_keyboardOpen_actionsHidden() {
        composeRule.setContent {
            AppShell {
                EditScreen(
                    memo = TestFixtures.dueMemo(),
                    now = TestFixtures.NOW,
                    onBack = {}, onEdit = { _, _, _ -> }, onWillDo = {},
                    onDefer = {}, onComplete = {}, onToggleLowPriority = {},
                    onRequestDelete = {},
                    forceActionsHidden = true,
                )
            }
        }
        capture("edit_keyboard")
        composeRule.onNodeWithText("そろそろやる").assertDoesNotExist()
        composeRule.onNodeWithText("まだやらない").assertDoesNotExist()
        composeRule.onNodeWithText("やった").assertDoesNotExist()
        assertNodeHealthy("忘れかけています", substring = true)
    }

    /**
     * v0.9.0：ホームのカードに添付（写真サムネイル／ファイルチップ）と
     * ブロック要約チップが出ることを確かめる。
     */
    @Test
    fun home_withAttachmentsAndBlocks() {
        // 実物の画像ファイルを用意し、解決関数で渡す（サムネイルのデコード経路も通す）
        val pngFile = File.createTempFile("uroboe-test-thumb", ".jpg")
        val bmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.rgb(106, 63, 160))
        java.io.FileOutputStream(pngFile).use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
        composeRule.setContent {
            AppShell {
                SingleScreen(
                    data = StoreData(listOf(TestFixtures.attachmentMemo(), TestFixtures.fileOnlyMemo())),
                    now = TestFixtures.NOW,
                    saveFailed = false,
                    attachmentFile = { att -> if (att.isImage) pngFile else null },
                    onOpenDetail = {}, onDefer = {}, onMoveToNormal = {},
                    onMoveToSomedayBox = {}, onRequestDelete = {},
                    onWillDo = {}, onComplete = {},
                )
            }
        }
        // 非同期デコード前の代替表紙を比較対象にしない。
        composeRule.waitUntil(10000) {
            composeRule.onAllNodesWithContentDescription("パスポート.jpg", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        capture("home_attachments")
        assertNodeHealthy("旅行の持ち物を確認する")
        assertNodeHealthy("☑ 1/2", substring = true)
        assertNodeHealthy("カウンター 3", substring = true)
        assertNodeHealthy("契約書.pdf", substring = true)
    }

    /**
     * v0.10.0：自動カバーのバラエティ。題名の違うメモ6件分のカバーを並べ、
     * 色・模様・頭文字がバラける見た目をゴールデンで固定する。
     */
    @Test
    fun covers_variety() {
        val titles = listOf(
            "旅行の持ち物を確認する", "パスポートの更新", "ギターの練習",
            "買い物リスト", "読みたい本メモ", "病院の予約をする",
        )
        composeRule.setContent {
            AppShell {
                androidx.compose.foundation.layout.Column(
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                    modifier = androidx.compose.ui.Modifier.padding(12.dp),
                ) {
                    titles.forEachIndexed { i, t ->
                        CoverArt(
                            Memo(
                                id = (i + 1).toLong(),
                                body = t,
                                createdAt = TestFixtures.NOW,
                                lastReviewedAt = TestFixtures.NOW,
                            ),
                            modifier = Modifier.testTag("cover-$i"),
                        )
                    }
                }
            }
        }
        capture("covers_variety")
        // 表紙の描画は画像照合と6枚分の表示領域で確認し、装飾文字は読み上げに混ぜない。
        titles.indices.forEach { i ->
            composeRule.onNodeWithTag("cover-$i").assertIsDisplayed()
            composeRule.onNodeWithText(titles[i].take(1)).assertDoesNotExist()
        }
    }

    /**
     * v0.9.0：編集画面に添付ボタンとブロック（チェック／カウンター）が
     * 並び、潰れていないことを確かめる。
     */
    @Test
    fun editScreen_withBlocks() {
        // v0.15.0：新ブロック3種も同じ画面で描画できること（画面下の方に並ぶ）
        val base = TestFixtures.attachmentMemo()
        val withNewBlocks = base.copy(
            blocks = base.blocks + listOf(
                MemoBlock("nb1", BlockType.PROGRESS, title = "本の読み進み", progress = 65),
                MemoBlock("nb2", BlockType.RATING, title = "読んだ本", rating = 4),
                MemoBlock("nb3", BlockType.MEASURE, title = "体重", unit = "kg", measureValues = listOf(69.3, 68.5)),
            ),
        )
        composeRule.setContent {
            AppShell {
                EditScreen(
                    memo = withNewBlocks,
                    now = TestFixtures.NOW,
                    onBack = {}, onEdit = { _, _, _ -> }, onWillDo = {},
                    onDefer = {}, onComplete = {}, onToggleLowPriority = {},
                    onRequestDelete = {},
                )
            }
        }
        capture("edit_blocks")
        assertDescHealthy("写真を追加")
        assertDescHealthy("ファイルを追加")
        assertNodeHealthy("チェックボックス")
        // カウンター block はスクロール領域の下の方にあり、この画面高では写らない
        // （ホームの要約チップ「カウンター 3」とストアの永続化テストで担保する）
        assertNodeHealthy("項目を追加", substring = true)
    }

    /**
     * v0.7.1（U-5）：狭幅（360dp）＋フォント拡大（1.3倍）でも、詳細画面の
     * 主ラベルが欠けずに読めることを確かめる。
     */
    @Test
    @Config(qualifiers = "w360dp-h914dp-420dpi")
    fun editScreen_largeFont_longCaption() {
        val dayMs = 24L * 3_600_000L
        val memo = TestFixtures.dueMemo().copy(
            reviewStage = 5,
            createdAt = TestFixtures.NOW - 40 * dayMs,
            lastReviewedAt = TestFixtures.NOW - 40 * dayMs,
            enteredActiveAt = TestFixtures.NOW - 40 * dayMs,
        )
        composeRule.setContent {
            AppShell {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f),
                ) {
                    EditScreen(
                        memo = memo,
                        now = TestFixtures.NOW,
                        onBack = {}, onEdit = { _, _, _ -> }, onWillDo = {},
                        onDefer = {}, onComplete = {}, onToggleLowPriority = {},
                        onRequestDelete = {},
                    )
                }
            }
        }
        capture("edit_largefont")
        // 常設の二択は省略せず一行で表示する。
        for (label in listOf("そろそろやる", "まだやらない")) {
            assertNodeHealthy(label)
            val layouts = mutableListOf<TextLayoutResult>()
            composeRule.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            assertTrue(
                "$label は1行で読めること（${layout.lineCount}行）",
                layout.lineCount == 1 && !layout.isLineEllipsized(0),
            )
        }
    }

    @Test
    fun home_empty_chrome() {
        val context = composeRule.activity
        context.getSharedPreferences("uroboe_prefs", android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("onboarded", true).commit()
        val dir = java.io.File(context.cacheDir, "empty-chrome-${System.nanoTime()}").apply { mkdirs() }
        val store = MemoStore(dir, context.applicationContext)
        composeRule.setContent { UroboeTheme(dynamicColor = false) { UroboeApp(store) } }
        capture("home_empty_chrome")
        assertNodeHealthy("忘れても、だいじょうぶ")
        assertDescHealthy("メニュー")
        assertDescHealthy("新しいメモを書く")
    }

    @Test
    fun home_dark_somedayPrompt() {
        val prompt = TestFixtures.somedayMemo()
        composeRule.setContent {
            UroboeTheme(darkTheme = true, dynamicColor = false) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                    SingleScreen(
                        data = StoreData(TestFixtures.sampleMemos()),
                        now = TestFixtures.NOW,
                        saveFailed = false,
                        somedayPrompt = prompt,
                        onOpenDetail = {}, onDefer = {}, onMoveToNormal = {},
                        onMoveToSomedayBox = {}, onRequestDelete = {},
                        onWillDo = {}, onComplete = {},
                    )
                }
            }
        }
        capture("home_dark_prompt")
        assertNodeHealthy("いつかやる？")
        assertNodeHealthy("このまま")
    }

    @Test
    @Config(qualifiers = "w360dp-h914dp-420dpi")
    fun home_largeFont_isOneColumn() {
        composeRule.setContent {
            AppShell {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f),
                ) {
                    SingleScreen(
                        data = StoreData(TestFixtures.sampleMemos()),
                        now = TestFixtures.NOW,
                        saveFailed = false,
                        onOpenDetail = {}, onDefer = {}, onMoveToNormal = {},
                        onMoveToSomedayBox = {}, onRequestDelete = {},
                        onWillDo = {}, onComplete = {},
                    )
                }
            }
        }
        capture("home_large_font")
        val upper = composeRule.onNodeWithText("Devinの契約をどうするか決める").fetchSemanticsNode().boundsInRoot
        val lower = composeRule.onNodeWithText("確定申告の領収書をまとめる").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "文字1.3倍ではカードが横に並ばない",
            upper.bottom <= lower.top + 1f || lower.bottom <= upper.top + 1f,
        )
    }

    @Test
    @Config(qualifiers = "w720dp-h360dp-land-320dpi")
    fun compactDarkDetailAtDoubleFont() {
        composeRule.setContent {
            UroboeTheme(darkTheme = true, dynamicColor = false) {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                    EditScreen(
                        memo = TestFixtures.dueMemo(), now = TestFixtures.NOW,
                        onBack = {}, onEdit = { _, _, _ -> }, onWillDo = {}, onDefer = {},
                        onComplete = {}, onToggleLowPriority = {}, onRequestDelete = {},
                    )
                }
            }
        }
        capture("edit_compact_dark_200")
        assertDescHealthy("前の画面に戻る")
        assertDescHealthy("メニューを開く")
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1024dp-h720dp-land-240dpi")
    fun tabletLargeFont() {
        composeRule.setContent {
            AppShell {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.5f)) {
                    SingleScreen(
                        data = StoreData(List(12) { TestFixtures.freshMemo().copy(
                            id = it.toLong() + 1, body = "メモ ${it + 1}", lowPriority = true,
                        ) }),
                        now = TestFixtures.NOW, saveFailed = false,
                        onOpenDetail = {}, onDefer = {}, onMoveToNormal = {}, onMoveToSomedayBox = {},
                        onRequestDelete = {}, onWillDo = {}, onComplete = {},
                    )
                }
            }
        }
        capture("tablet_large_font")
        assertNodeHealthy("メモ 1")
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-320dpi")
    fun searchWithFailureKeepsRecoveryAboveResults() {
        composeRule.setContent {
            UroboeTheme(dynamicColor = false, darkTheme = true) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                    SingleScreen(
                        data = StoreData(TestFixtures.sampleMemos() + TestFixtures.attachmentMemo()),
                        now = TestFixtures.NOW,
                        saveFailed = true,
                        searchQuery = "旅程",
                        onOpenDetail = {}, onDefer = {}, onMoveToNormal = {}, onMoveToSomedayBox = {},
                        onRequestDelete = {}, onWillDo = {}, onComplete = {},
                    )
                }
            }
        }
        composeRule.waitUntil(10000) {
            composeRule.onAllNodesWithText("旅程.pdf").fetchSemanticsNodes().isNotEmpty()
        }
        capture("search_failure")
        assertNodeHealthy("再保存")
        assertNodeHealthy("旅程.pdf")
        composeRule.onNodeWithText("そろそろやる").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-320dpi")
    fun writingCompactZoom() {
        composeRule.setContent {
            AppShell {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                    WriteScreen(
                        createdId = 1L, createdMemo = TestFixtures.dueMemo().copy(id = 1L, body = "牛乳を買う"),
                        onCreatedIdChange = {}, onDismiss = {}, onCreate = { 1L }, onUpdate = { _, _ -> },
                        onDiscardNew = { true }, onCreateWithBlock = { 1L },
                    )
                }
            }
        }
        capture("write_compact")
        assertDescHealthy("ファイルを追加")
        assertDescHealthy("完了、一覧に戻る")
    }
}
