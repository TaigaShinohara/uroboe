package app.uroboe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * MemoStore の永続化・v0.3.x移行・prevFile復旧・破損退避・Undo保護の単体テスト。
 */
class MemoStoreTest {
    @get:Rule
    val tmpDir = TemporaryFolder()

    @Test
    fun failedAttachmentRemovalKeepsMetadataAndFile() {
        val dir = tmpDir.newFolder()
        val store = MemoStore(dir)
        val memo = store.addMemo("keep note")
        val bytes = byteArrayOf(1, 2, 3)
        val attachment = requireNotNull(store.importAttachment(memo.id, bytes.inputStream(), "file.pdf", "application/pdf"))
        assertTrue(File(dir, "memos.json.tmp").mkdir())

        store.removeAttachment(memo.id, attachment.id)

        assertTrue(store.lastSaveFailed.value)
        assertEquals(listOf(attachment), store.data.value.memos.single().attachments)
        val recovered = MemoStore(dir)
        assertEquals(listOf(attachment), recovered.data.value.memos.single().attachments)
        assertTrue(recovered.attachmentFile(attachment).readBytes().contentEquals(bytes))
    }

    @Test
    fun unreadableMetadataDoesNotTriggerAttachmentCleanup() {
        val dir = tmpDir.newFolder()
        val store = MemoStore(dir)
        val memo = store.addMemo("keep")
        val attachment = requireNotNull(store.importAttachment(memo.id, byteArrayOf(8).inputStream(), "photo.png", "image/png"))
        assertTrue(File(dir, "memos.json.prev").delete())
        File(dir, "memos.json").writeText("{}")

        MemoStore(dir)
        MemoStore(dir)

        assertTrue(store.attachmentFile(attachment).isFile)
    }

    @Test
    fun permanentDeletionInvalidatesOlderUndoAndPreviousGeneration() {
        val dir = tmpDir.newFolder()
        val store = MemoStore(dir)
        val first = store.addMemo("permanently removed")
        val keep = store.addMemo("keep")
        store.setLowPriority(first.id, true)
        store.postNotice("保留", "元に戻す", first)

        assertTrue(store.deleteNow(first.id))
        assertFalse(store.undoLatestNotice())
        assertFalse(store.restoreSnapshot(first))
        File(dir, "memos.json").writeText("invalid")
        assertEquals(listOf(keep.id), MemoStore(dir).data.value.memos.map { it.id })
    }

    @Test
    fun legacyPreviousCopyCannotReviveNotesMissingFromReadablePrimary() {
        val dir = tmpDir.newFolder()
        val old = MemoStore(dir)
        val live = old.addMemo("keep")
        val deleted = old.addMemo("already deleted")
        val primary = File(dir, "memos.json")
        val legacy = primary.readText()
        assertTrue(old.deleteNow(deleted.id))
        File(dir, "memos.json.prev").writeText(legacy)

        assertEquals(listOf(live.id), MemoStore(dir).data.value.memos.map { it.id })
        primary.writeText("invalid")
        assertEquals(listOf(live.id), MemoStore(dir).data.value.memos.map { it.id })
    }

    @Test
    fun completionRequiresExplicitUndoToRestoreMemoAndAttachment() {
        val dir = tmpDir.newFolder()
        val store = MemoStore(dir)
        val memo = store.addMemo("complete")
        val attachment = requireNotNull(store.importAttachment(memo.id, byteArrayOf(8).inputStream(), "photo.png", "image/png"))
        assertTrue(store.completeMemo(memo.id, "完了しました"))
        val notice = requireNotNull(store.notice.value)
        assertFalse(store.undoLatestNotice(notice.id + 1))
        assertTrue(store.attachmentFile(attachment).isFile)
        assertTrue(store.undoLatestNotice(notice.id))
        val reloaded = MemoStore(dir)
        assertEquals(listOf(attachment), reloaded.data.value.memos.single().attachments)

        assertTrue(reloaded.completeMemo(memo.id, "完了しました"))
        File(dir, "memos.json").writeText("invalid")
        assertTrue(MemoStore(dir).data.value.memos.isEmpty())
    }

    @Test
    fun interruptedWipeCannotRecoverOldNotesAndFinishesRemovingBackups() {
        val dir = tmpDir.newFolder()
        val store = MemoStore(dir)
        val memo = store.addMemo("wipe me")
        val attachment = requireNotNull(store.importAttachment(memo.id, byteArrayOf(8).inputStream(), "photo.png", "image/png"))
        val archived = File(dir, "memos.json.skipped-1").apply {
            writeText(File(dir, "memos.json").readText())
        }
        val blocked = File(dir, "memos.json.tmp")
        assertTrue(blocked.mkdir())

        assertTrue(store.deleteAll())
        assertTrue(store.lastSaveFailed.value)
        assertTrue(MemoStore(dir).data.value.memos.isEmpty())
        assertTrue(File(dir, "memos.json.deletion").isFile)
        assertTrue(blocked.delete())

        val reloaded = MemoStore(dir)
        assertTrue(reloaded.data.value.memos.isEmpty())
        assertFalse(reloaded.lastSaveFailed.value)
        assertFalse(archived.exists())
        assertFalse(reloaded.attachmentFile(attachment).exists())
        assertFalse(File(dir, "memos.json.prev").readText().contains("wipe me"))

        File(dir, "memos.json").writeText("invalid")
        assertTrue(MemoStore(dir).data.value.memos.isEmpty())
    }

    @Test
    fun deletionThatCannotCommitKeepsOriginalMemoAndAttachment() {
        val dir = tmpDir.newFolder()
        val store = MemoStore(dir)
        val memo = store.addMemo("keep when journal fails")
        val attachment = requireNotNull(store.importAttachment(memo.id, byteArrayOf(8).inputStream(), "photo.png", "image/png"))
        assertTrue(File(dir, "memos.json.deleting").mkdir())

        assertFalse(store.deleteNow(memo.id))
        assertFalse(store.deleteAll())
        assertTrue(store.lastSaveFailed.value)
        assertEquals(memo.id, MemoStore(dir).data.value.memos.single().id)
        assertTrue(store.attachmentFile(attachment).isFile)
    }

    @Test
    fun statusUndoPreservesCoverChangedAfterTheOriginalAction() {
        val store = MemoStore(tmpDir.newFolder())
        val memo = store.addMemo("cover")
        store.setLowPriority(memo.id, false) // v0.20.0：書いたメモは普通のメモなので、先に「いつかやる」へ
        val boxed = store.data.value.memos.single()
        store.setLowPriority(memo.id, true)
        store.postNotice("保留", "元に戻す", boxed)
        store.rerollCover(memo.id)
        assertTrue(store.undoLatestNotice())
        assertEquals(1, store.data.value.memos.single().coverSeed)
        assertFalse(store.data.value.memos.single().lowPriority)
    }

    @Test
    fun clearingOldQuizQuestionDoesNotHideItsAnswerAfterReload() {
        val dir = tmpDir.newFolder()
        val store = MemoStore(dir)
        val quiz = store.addMemo("", "question", "answer")
        store.editBody(quiz.id, "", "", "answer")
        store.flushPendingSave()

        val reloaded = MemoStore(dir).data.value.memos.single()
        assertTrue(reloaded.isQuiz)
        assertEquals("クイズメモ", reloaded.title)
        assertEquals("answer", reloaded.displayBody)
    }

    @Test
    fun archiveRoundTripRestoresAttachmentAndBlockWithoutDuplicatingExistingNotes() {
        val source = MemoStore(tmpDir.newFolder())
        val memo = source.addMemo("backup with media", blocks = listOf(MemoBlock("player", BlockType.PLAYER)))
        val bytes = byteArrayOf(3, 1, 4, 1)
        val attachment = requireNotNull(source.importAttachment(
            memo.id, bytes.inputStream(), "demo.mp3", "audio/mpeg", playerBlockId = "player",
        ))
        val targetDir = tmpDir.newFolder()
        val target = MemoStore(targetDir)
        target.addMemo("an existing note")
        val zip = java.io.ByteArrayOutputStream().use {
            source.writeBackup(it)
            it.toByteArray()
        }

        assertEquals(1, target.restoreBackup(zip.inputStream()))
        assertEquals(0, target.restoreBackup(zip.inputStream()))
        val reopened = MemoStore(targetDir)
        assertEquals(2, reopened.data.value.memos.size)
        val restored = reopened.data.value.memos.single { it.id == memo.id }
        val media = restored.attachments.single()
        assertTrue(reopened.attachmentFile(media).readBytes().contentEquals(bytes))
        assertEquals(attachment.id, media.id)
        assertEquals(attachment.id, restored.blocks.single().attachmentId)
    }

    @Test
    fun incompleteLegacyBackupDoesNotAddBrokenAttachmentReferences() {
        val source = MemoStore(tmpDir.newFolder())
        val memo = source.addMemo("old export")
        assertNotNull(source.importAttachment(memo.id, byteArrayOf(8).inputStream(), "photo.png", "image/png"))
        val target = MemoStore(tmpDir.newFolder())

        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            target.restoreBackup(source.exportJson().byteInputStream())
        }
        assertTrue(target.data.value.memos.isEmpty())
    }

    @Test
    fun reunionDismissPersistsAcrossReload() {
        val dir = tmpDir.newFolder("reunion_dismiss")
        val store = MemoStore(dir)
        store.dismissReunion("7@2027-01-15")
        assertEquals("7@2027-01-15", store.reunionDismissed.value)

        // 再起動（新しい Store）でも「今日だけ閉じた」記録が残る
        val reloaded = MemoStore(dir)
        assertEquals("7@2027-01-15", reloaded.reunionDismissed.value)
    }

    @Test
    fun reenteringSomedayReturnsMemoToFirstStageFresh() {
        val dir = tmpDir.newFolder("reunion_restart")
        val store = MemoStore(dir)
        val t0 = 1_700_000_000_000L
        val memo = store.addMemo("再会したメモ", now = t0)
        store.setLowPriority(memo.id, false, now = t0) // v0.20.0：再会は「いつかやる」のメモが対象
        store.deferToNextStage(memo.id, now = t0 + 2 * 3_600_000L)
        assertEquals(MemoLogic.FIRST_SOMEDAY_STAGE, store.data.value.memos.first().reviewStage)

        store.setLowPriority(memo.id, false, now = t0 + 3 * 3_600_000L)
        val restarted = store.data.value.memos.first()
        assertEquals(MemoLogic.FIRST_SOMEDAY_STAGE, restarted.reviewStage)
        assertEquals(t0 + 3 * 3_600_000L, restarted.lastReviewedAt)
        assertEquals(t0 + 3 * 3_600_000L, restarted.enteredActiveAt)
        assertTrue(MemoLogic.isFresh(restarted, t0 + 3 * 3_600_000L))
    }

    @Test
    fun recoversFromPrevFileWhenPrimaryFileIsMissing() {
        val dir = tmpDir.newFolder("missing_primary")
        val prev = File(dir, "memos.json.prev")
        prev.writeText(
            """
            {
              "schemaVersion": 2,
              "maxSeen": 1700000000000,
              "memos": [
                {
                  "id": 42,
                  "body": "消えてはいけないメモ",
                  "question": null,
                  "answer": null,
                  "createdAt": 1700000000000,
                  "updatedAt": 1700000000000,
                  "lowPriority": false,
                  "lowPriorityAt": null,
                  "reviewStage": 2,
                  "lastReviewedAt": 1700000000000,
                  "enteredActiveAt": 0,
                  "reunions": 2
                }
              ]
            }
            """.trimIndent()
        )

        val store = MemoStore(dir)
        assertEquals(1, store.data.value.memos.size)
        assertEquals("消えてはいけないメモ", store.data.value.memos.first().body)
        assertTrue(File(dir, "memos.json").exists())
    }

    @Test
    fun recoversFromPrevFileAndArchivesCorruptPrimary() {
        val dir = tmpDir.newFolder("corrupt_primary")
        File(dir, "memos.json").writeText("{broken json")
        File(dir, "memos.json.prev").writeText(
            """
            {
              "schemaVersion": 2,
              "maxSeen": 1700000000000,
              "memos": [
                {
                  "id": 7,
                  "body": "バックアップから復旧",
                  "createdAt": 1700000000000,
                  "updatedAt": 1700000000000,
                  "lowPriority": false,
                  "reviewStage": 0,
                  "lastReviewedAt": 1700000000000,
                  "enteredActiveAt": 1700000000000,
                  "reunions": 0
                }
              ]
            }
            """.trimIndent()
        )

        val store = MemoStore(dir)
        assertEquals(1, store.data.value.memos.size)
        assertEquals("バックアップから復旧", store.data.value.memos.first().body)
        assertTrue(dir.listFiles()?.any { it.name.startsWith("memos.json.corrupt-") } == true)
    }

    @Test
    fun saveMaintainsPrimaryAndPreviousBackupFiles() {
        val dir = tmpDir.newFolder("save_backup")
        val store = MemoStore(dir)
        store.addMemo("1件目", now = 1_700_000_000_000L)
        assertTrue(File(dir, "memos.json").exists())

        store.addMemo("2件目", now = 1_700_000_001_000L)
        assertTrue(File(dir, "memos.json").exists())
        assertTrue(File(dir, "memos.json.prev").exists())
        assertFalse(store.lastSaveFailed.value)
    }

    @Test
    fun migratesAllV03StatesWithoutLoss() {
        val dir = tmpDir.newFolder("legacy_v03")
        File(dir, "memos.json").writeText(
            """
            {
              "maxSeen": 1700000000000,
              "memos": [
                {"id": 1, "body": "流れるメモ", "question": "null", "answer": "null", "state": "FLOWING", "createdAt": 1000, "updatedAt": 1500, "checkpointsDone": 2},
                {"id": 2, "body": "定着中メモ", "state": "LEARNING", "createdAt": 2000, "updatedAt": 2500, "stage": 3},
                {"id": 3, "body": "余韻メモ", "state": "AFTERGLOW", "createdAt": 3000, "updatedAt": 3500, "afterglowAt": 3600},
                {"id": 4, "body": "卒業メモ", "state": "MASTERED", "createdAt": 4000, "updatedAt": 4500}
              ]
            }
            """.trimIndent()
        )

        val store = MemoStore(dir)
        val byId = store.data.value.memos.associateBy { it.id }
        assertEquals(4, byId.size)

        val flowing = byId.getValue(1L)
        assertFalse(flowing.lowPriority)
        assertNull(flowing.question)
        assertNull(flowing.answer)
        assertEquals(2, flowing.reviewStage)

        val learning = byId.getValue(2L)
        assertFalse(learning.lowPriority)
        assertEquals(4, learning.reviewStage) // old stage 3 + 1

        val afterglow = byId.getValue(3L)
        assertTrue(afterglow.lowPriority)
        assertEquals(3600L, afterglow.lowPriorityAt)

        val mastered = byId.getValue(4L)
        assertTrue(mastered.lowPriority)
    }

    @Test
    fun clockRebaseAfterForwardJumpRestoresRealTime() {
        // S-1：時計を大きく未来へ進めて戻すと、ガード値が実時刻へ引き戻され曲線が止まらない
        val dir = tmpDir.newFolder("clock_rebase")
        val store = MemoStore(dir)
        val t0 = 1_900_000_000_000L
        val day = 24L * 60 * 60 * 1000
        val m = store.addMemo("時刻テスト", now = t0)

        // 時計を1年先へ進めて開く（ガード値が未来へ進む）
        assertEquals(t0 + 365 * day, store.effectiveNow(t0 + 365 * day))
        // その間に作られたメモ
        val futureMemo = store.addMemo("未来で作られたメモ", now = t0 + 365 * day)

        // 時計を正しい時刻へ戻す → リベースされる
        val back = t0 + 2 * 60 * 60 * 1000L
        assertEquals(back, store.effectiveNow(back))

        val byId = store.data.value.memos.associateBy { it.id }
        // 通常のメモの経過（createdAt）はそのまま保たれる
        assertEquals(t0, byId.getValue(m.id).createdAt)
        // 未来側にあった時刻は実時刻へ丸められ、永遠に Fresh にはならない
        assertEquals(back, byId.getValue(futureMemo.id).createdAt)
    }

    @Test
    fun smallBackwardJumpKeepsMonotonicNow() {
        // S-1：小さな逆行（30分）ではリベースせず、単調増加を維持する
        val dir = tmpDir.newFolder("clock_small_back")
        val store = MemoStore(dir)
        val t0 = 1_900_000_000_000L
        assertEquals(t0, store.effectiveNow(t0))
        assertEquals(t0, store.effectiveNow(t0 - 30 * 60 * 1000L))
    }

    @Test
    fun restoreSnapshotKeepsEditedBody() {
        // S-2：操作後に本文を編集しても、「元に戻す」で戻るのは状態だけ（本文は守られる）
        val dir = tmpDir.newFolder("restore_merge")
        val store = MemoStore(dir)
        val t0 = 1_900_000_000_000L
        val m = store.addMemo("元の本文", now = t0)
        store.setLowPriority(m.id, false, now = t0)
        val snapshot = store.data.value.memos.first()

        store.setLowPriority(m.id, true, now = t0 + 1000)
        assertTrue(store.data.value.memos.first().lowPriority)
        store.editBody(m.id, "編集後の本文", null, null, now = t0 + 2000)

        store.restoreSnapshot(snapshot)
        val restored = store.data.value.memos.first()
        assertFalse(restored.lowPriority)
        assertEquals("編集後の本文", restored.body)
    }

    @Test
    fun noticeStackKeepsEarlierUndo() {
        // S-3：続けて操作しても、前の操作の「元に戻す」機会が残る
        val dir = tmpDir.newFolder("notice_stack")
        val store = MemoStore(dir)
        val t0 = 1_900_000_000_000L
        val a = store.addMemo("メモA", now = t0)
        val b = store.addMemo("メモB", now = t0 + 1)

        assertTrue(store.completeMemo(a.id, "「やった」で片づけました"))
        assertTrue(store.completeMemo(b.id, "「やった」で片づけました"))
        assertEquals(0, store.data.value.memos.size)

        assertTrue(store.undoLatestNotice())
        assertEquals(listOf("メモB"), store.data.value.memos.map { it.body })

        assertTrue(store.undoLatestNotice())
        assertEquals(2, store.data.value.memos.size)
        assertNull(store.notice.value)
    }

    @Test
    fun noticeForSameMemoKeepsOnlyLatestUndo() {
        // R2-1：同じメモへの新しい操作が出たら古い通知は破棄され、
        // 「元に戻す」が新しい方の状態変更まで巻き戻すことはない
        val dir = tmpDir.newFolder("notice_same_memo")
        val store = MemoStore(dir)
        val t0 = 1_900_000_000_000L
        val m = store.addMemo("同じメモ", now = t0)
        store.setLowPriority(m.id, false, now = t0)

        val snap1 = store.data.value.memos.first()
        store.setWillDo(m.id, now = t0 + 1000)
        store.postNotice("「そろそろやる」に決めました", "元に戻す", snap1)

        val snap2 = store.data.value.memos.first()
        store.setLowPriority(m.id, true, now = t0 + 2000)
        store.postNotice("普通のメモに戻しました", "元に戻す", snap2)

        assertTrue(store.undoLatestNotice())
        val restored = store.data.value.memos.first()
        assertFalse(restored.lowPriority)
        assertNotNull(restored.willDoAt)
        assertNull(store.notice.value)
        assertFalse(store.undoLatestNotice())
    }

    @Test
    fun quarantinedMemoSurvivesSaveAndNotifies() {
        // S-10：parse できないメモは黙って消えず、原文が保存し直されても残り、起動時に知らされる
        val dir = tmpDir.newFolder("quarantine")
        File(dir, "memos.json").writeText(
            """
            {
              "schemaVersion": 2,
              "maxSeen": 1700000000000,
              "memos": [
                {"id": 1, "body": "読めるメモ", "createdAt": 1700000000000, "updatedAt": 1700000000000, "lowPriority": false, "reviewStage": 0, "lastReviewedAt": 1700000000000, "enteredActiveAt": 1700000000000, "reunions": 0},
                {"id": 2, "body": "壊れたメモUNIQUE"}
              ]
            }
            """.trimIndent()
        )

        val store = MemoStore(dir)
        assertEquals(1, store.data.value.memos.size)
        assertTrue(store.notice.value?.text?.contains("読み込めませんでした") == true)

        store.addMemo("新しいメモ", now = 1_900_000_000_000L)
        assertTrue(File(dir, "memos.json").readText().contains("壊れたメモUNIQUE"))
    }

    @Test
    fun editBodySaveIsDeferredUntilFlush() {
        // S-4：本文編集の保存は間引かれ、flush で確定する
        val dir = tmpDir.newFolder("deferred_save")
        val store = MemoStore(dir)
        val t0 = 1_900_000_000_000L
        val m = store.addMemo("保存テスト", now = t0)

        store.editBody(m.id, "編集した本文", null, null, now = t0 + 1000)
        assertFalse(File(dir, "memos.json").readText().contains("編集した本文"))

        store.flushPendingSave()
        assertTrue(File(dir, "memos.json").readText().contains("編集した本文"))
    }

    @Test
    fun undoLatestNoticeRestoresDeletedSnapshot() {
        val dir = tmpDir.newFolder("undo_test")
        val store = MemoStore(dir)
        val m = store.addMemo("復元したいメモ", now = 1_700_000_000_000L)
        assertTrue(store.completeMemo(m.id, "完了しました"))
        assertEquals(0, store.data.value.memos.size)

        assertTrue(store.undoLatestNotice())
        assertEquals(1, store.data.value.memos.size)
        assertEquals("復元したいメモ", store.data.value.memos.first().body)
        assertNull(store.notice.value)
    }

    // ---- v0.9.0：添付とブロック ----

    @Test
    fun attachmentImportPersistsAndFileExists() {
        val dir = tmpDir.newFolder("attach_persist")
        val store = MemoStore(dir)
        val t0 = 1_700_000_000_000L
        val memo = store.addMemo("写真つきメモ", now = t0)
        val bytes = byteArrayOf(1, 2, 3, 4, 5)
        val att = store.importAttachment(memo.id, bytes.inputStream(), "写真.jpg", "image/jpeg", now = t0)
        assertNotNull(att)
        assertEquals(5L, att!!.sizeBytes)
        assertTrue(store.attachmentFile(att).exists())
        assertEquals(bytes.toList(), store.attachmentFile(att).readBytes().toList())

        // 再読み込みでも添付のメタ情報が残る
        val reloaded = MemoStore(dir)
        val loaded = reloaded.data.value.memos.first().attachments
        assertEquals(1, loaded.size)
        assertEquals("写真.jpg", loaded.first().fileName)
        assertEquals("image/jpeg", loaded.first().mimeType)
        assertTrue(loaded.first().isImage)
    }

    @Test
    fun attachmentRemoveKeepsRecoveryFileAndClearsPlayerReference() {
        val dir = tmpDir.newFolder("attach_remove")
        val store = MemoStore(dir)
        val t0 = 1_700_000_000_000L
        val memo = store.addMemo("音声メモ", now = t0)
        val att = store.importAttachment(memo.id, byteArrayOf(9, 9).inputStream(), "声.mp3", "audio/mpeg", now = t0)!!
        store.updateBlocks(memo.id, listOf(MemoBlock("bp1", BlockType.PLAYER, attachmentId = att.id)), now = t0)
        store.flushPendingSave()
        assertTrue(store.attachmentFile(att).exists())

        store.removeAttachment(memo.id, att.id)
        val after = store.data.value.memos.first()
        assertTrue(after.attachments.isEmpty())
        assertNull(after.blocks.first().attachmentId)
        assertTrue(store.attachmentFile(att).exists())
        assertTrue(MemoStore(dir).data.value.memos.single().attachments.isEmpty())
        assertTrue(store.attachmentFile(att).exists())

        File(dir, "memos.json").writeText("invalid")
        val recovered = MemoStore(dir)
        assertEquals(att, recovered.data.value.memos.single().attachments.single())
        assertTrue(recovered.attachmentFile(att).isFile)
    }

    @Test
    fun orphanAttachmentIsSweptOnNextLoadButUndoKeepsFileDuringSession() {
        val dir = tmpDir.newFolder("attach_orphan")
        val store = MemoStore(dir)
        val t0 = 1_700_000_000_000L
        val memo = store.addMemo("消すメモ", now = t0)
        val att = store.importAttachment(memo.id, byteArrayOf(7).inputStream(), "a.bin", "application/octet-stream", now = t0)!!
        val file = store.attachmentFile(att)
        assertTrue(file.exists())

        // 削除直後は「元に戻す」に備えてファイルは残る
        assertTrue(store.completeMemo(memo.id, "完了しました"))
        assertTrue(file.exists())

        // 次回起動（新しい Store）の掃除で消える
        MemoStore(dir)
        assertFalse(file.exists())
    }

    @Test
    fun blocksPersistAcrossReload() {
        val dir = tmpDir.newFolder("blocks_persist")
        val store = MemoStore(dir)
        val t0 = 1_700_000_000_000L
        val memo = store.addMemo("ブロックメモ", now = t0)
        val blocks = listOf(
            MemoBlock("b1", BlockType.CHECK, items = listOf(CheckItem("牛乳", true), CheckItem("卵", false))),
            MemoBlock("b2", BlockType.COUNTER, title = "スクワット", count = 12),
            MemoBlock("b3", BlockType.CALENDAR, selectedDate = "2027-01-20"),
            MemoBlock("b4", BlockType.CELLS, cells = listOf(listOf("a", "b"), listOf("c", "d"))),
            MemoBlock("b5", BlockType.TOGGLE, title = "買った？", switchOn = true),
            MemoBlock("b6", BlockType.TABS, tabs = listOf(TabItem("朝", "あさ"), TabItem("夜", "よる")), selectedTab = 1),
            MemoBlock("b7", BlockType.PROGRESS, title = "本の読み進み", progress = 65),
            MemoBlock("b8", BlockType.RATING, title = "読んだ本", rating = 4),
            MemoBlock("b9", BlockType.MEASURE, title = "体重", unit = "kg", measureValues = listOf(69.3, 68.5)),
        )
        store.updateBlocks(memo.id, blocks, now = t0)
        store.flushPendingSave()

        val reloaded = MemoStore(dir)
        val loaded = reloaded.data.value.memos.first().blocks
        assertEquals(9, loaded.size)
        assertEquals(1, loaded[0].items.count { it.checked })
        assertEquals(12, loaded[1].count)
        assertEquals("2027-01-20", loaded[2].selectedDate)
        assertEquals("d", loaded[3].cells[1][1])
        assertTrue(loaded[4].switchOn)
        assertEquals(1, loaded[5].selectedTab)
        assertEquals("☑ 1/2", loaded[0].summary)
        assertEquals("カウンター 12", loaded[1].summary)
        // v0.15.0：新ブロック3種の永続化と要約
        assertEquals(65, loaded[6].progress)
        assertEquals("進捗 65%", loaded[6].summary)
        assertEquals(4, loaded[7].rating)
        assertEquals("★ 4", loaded[7].summary)
        assertEquals("kg", loaded[8].unit)
        assertEquals(listOf(69.3, 68.5), loaded[8].measureValues)
        assertEquals("68.5 kg", loaded[8].summary)
    }

    @Test
    fun coverSettingsPersistAcrossReload() {
        // v0.10.1：カバーのデザインずらしと全体オン/オフが再読み込みでも残ること
        val dir = tmpDir.newFolder("cover_settings")
        val store = MemoStore(dir)
        val memo = store.addMemo("洗濯機の掃除")
        store.rerollCover(memo.id)
        store.rerollCover(memo.id)
        store.setCoverEnabled(false)
        assertEquals(false, store.coverEnabled.value)

        val reloaded = MemoStore(dir)
        assertEquals(2, reloaded.data.value.memos.first { it.id == memo.id }.coverSeed)
        assertEquals(false, reloaded.coverEnabled.value)
    }

    @Test
    fun reenteringSomedayClearsWillDo() {
        val store = MemoStore(tmpDir.newFolder("restart_pin"))
        val t0 = 1_700_000_000_000L
        val memo = store.addMemo("固定した再会", now = t0)
        store.setWillDo(memo.id, now = t0 + 1_000L)
        store.setLowPriority(memo.id, false, now = t0 + 3 * 3_600_000L)
        val restarted = store.data.value.memos.single()
        assertNull(restarted.willDoAt)
        assertEquals(MemoLogic.FIRST_SOMEDAY_STAGE, restarted.reviewStage)
        assertTrue(MemoLogic.isFresh(restarted, t0 + 3 * 3_600_000L))
    }

    @Test
    fun somedayOfferStepsAsideForAnyOtherNotice() {
        val store = MemoStore(tmpDir.newFolder("someday_offer"))
        val memo = store.addMemo("書いたばかり")
        store.postSomedayOffer(memo.id)
        assertEquals(memo.id, store.notice.value?.somedayOfferId)
        store.postNotice("別の通知")
        store.dismissNotice()
        assertNull(store.notice.value)

        store.postSomedayOffer(memo.id)
        assertTrue(store.deleteNow(memo.id))
        assertNull(store.notice.value)
        store.postSomedayOffer(memo.id)
        assertNull(store.notice.value)
    }

    @Test
    fun removingAttachmentCanBeUndoneWithoutLosingTheFile() {
        val dir = tmpDir.newFolder("attach_undo")
        val store = MemoStore(dir)
        val memo = store.addMemo("写真")
        val att = requireNotNull(store.importAttachment(memo.id, byteArrayOf(4, 5).inputStream(), "写真.jpg", "image/jpeg"))
        store.updateBlocks(memo.id, listOf(MemoBlock("player", BlockType.PLAYER, attachmentId = att.id)))
        store.flushPendingSave()
        assertTrue(store.removeAttachment(memo.id, att.id))
        assertTrue(store.data.value.memos.single().attachments.isEmpty())
        assertTrue(store.attachmentFile(att).isFile)
        assertTrue(store.undoLatestNotice())
        val restored = store.data.value.memos.single()
        assertEquals(att.id, restored.attachments.single().id)
        assertEquals(att.id, restored.blocks.single().attachmentId)
        assertTrue(MemoStore(dir).attachmentFile(restored.attachments.single()).isFile)
    }

    @Test
    fun replacingPlayerMediaDoesNotKeepThePreviousFileInTheNote() {
        val store = MemoStore(tmpDir.newFolder("player_replace"))
        val memo = store.addMemo("再生", blocks = listOf(MemoBlock("player", BlockType.PLAYER)))
        val first = requireNotNull(store.importAttachment(
            memo.id, byteArrayOf(1).inputStream(), "one.mp3", "audio/mpeg", playerBlockId = "player",
        ))
        val second = requireNotNull(store.importAttachment(
            memo.id, byteArrayOf(2).inputStream(), "two.mp3", "audio/mpeg", playerBlockId = "player",
        ))
        val updated = store.data.value.memos.single()
        assertEquals(listOf(second.id), updated.attachments.map { it.id })
        assertEquals(second.id, updated.blocks.single().attachmentId)
        assertTrue(store.attachmentFile(first).isFile)
        assertTrue(store.attachmentFile(second).readBytes().contentEquals(byteArrayOf(2)))
    }

    @Test
    fun previousBackupFailureDoesNotReportSuccessOrReplacePrimary() {
        val dir = tmpDir.newFolder("prev_fail")
        val store = MemoStore(dir)
        store.addMemo("first")
        assertTrue(File(dir, "memos.json.prev").mkdir())
        store.addMemo("second")
        assertTrue(store.lastSaveFailed.value)
        assertEquals(listOf("first"), MemoStore(dir).data.value.memos.map { it.body })
    }

    @Test
    fun duplicateIdsAreKeptInTheFileInsteadOfBeingDropped() {
        val dir = tmpDir.newFolder("dup_id")
        val raw = """
            {"schemaVersion":2,"maxSeen":10,"memos":[
              {"id":7,"body":"残す","createdAt":10,"updatedAt":10,"lowPriority":false},
              {"id":7,"body":"重複して残す","createdAt":11,"updatedAt":11,"lowPriority":false}
            ]}
        """.trimIndent()
        File(dir, "memos.json").writeText(raw)
        val store = MemoStore(dir)
        assertEquals("残す", store.data.value.memos.single().body)
        assertTrue(store.notice.value?.text?.contains("1件") == true)
        store.setCoverEnabled(store.coverEnabled.value)
        val text = File(dir, "memos.json").readText()
        assertTrue(text.contains("重複して残す"))
        assertEquals("残す", MemoStore(dir).data.value.memos.single().body)
    }

    @Test
    fun restoringABackupClampsTimestampsThatAreHoursInTheFuture() {
        val sourceDir = tmpDir.newFolder("future_src")
        val source = MemoStore(sourceDir)
        val future = System.currentTimeMillis() + 5 * 3_600_000L
        source.addMemo("未来のメモ", now = future)
        val zip = java.io.ByteArrayOutputStream().use {
            source.writeBackup(it)
            it.toByteArray()
        }
        val target = MemoStore(tmpDir.newFolder("future_dst"))
        assertEquals(1, target.restoreBackup(zip.inputStream()))
        val restored = target.data.value.memos.single()
        val now = target.effectiveNow()
        assertTrue(restored.createdAt <= now)
        assertTrue(restored.lastReviewedAt <= now)
        assertTrue(MemoLogic.forgettingRatio(restored, now) < 1.0)
    }

    @Test
    fun completingMoreNotesThanTheUndoCapTellsYouTheOldestIsGone() {
        val store = MemoStore(tmpDir.newFolder("undo_cap"))
        val ids = (1..11).map { store.addMemo("memo$it").id }
        ids.forEach { id ->
            assertTrue(store.completeMemo(id, "「やった」で片づけました"))
        }
        assertTrue(store.notice.value?.text?.contains("もう戻せません") == true)
        repeat(9) { assertTrue(store.undoLatestNotice()) }
        assertTrue(store.undoLatestNotice())
        val bodies = store.data.value.memos.map { it.body }.toSet()
        assertFalse(bodies.contains("memo1"))
        assertTrue(bodies.contains("memo2"))
        assertTrue(bodies.contains("memo11"))
    }

    @Test
    fun newMemosRememberTheCalendarDateTheyWereWritten() {
        val dir = tmpDir.newFolder("local_date")
        val store = MemoStore(dir)
        val memo = store.addMemo("日付")
        val today = java.time.Instant.ofEpochMilli(memo.createdAt)
            .atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
        assertEquals(today, memo.createdLocalDate)
        assertEquals(today, MemoStore(dir).data.value.memos.single().createdLocalDate)
    }

    @Test
    fun attachmentOnlyMemoTitleFallsBackToFileName() {
        val memo = Memo(
            id = 1L, body = "", createdAt = 1L,
            attachments = listOf(
                Attachment("a1", "領収書.pdf", "application/pdf", 100L, 1L, "a1.pdf")
            ),
        )
        assertEquals("領収書.pdf", memo.title)
    }

    // ---- v0.20.0 ----

    @Test
    fun newMemoStartsAsNormalMemoNewestFirst() {
        val store = MemoStore(tmpDir.newFolder("normal_first"))
        val first = store.addMemo("1件目", now = 1_700_000_000_000L)
        val second = store.addMemo("2件目", now = 1_700_000_060_000L)
        val memos = store.data.value.memos
        assertTrue(memos.all { it.lowPriority })
        assertEquals(listOf(second.id, first.id), MemoLogic.sortNormal(memos).map { it.id })
        assertTrue(MemoLogic.sortActiveByForgettingCurve(memos, 1_700_000_120_000L).isEmpty())
    }

    @Test
    fun answeringSomedayPromptPersistsAndLimitsToOncePerDay() {
        val dir = tmpDir.newFolder("someday_prompt")
        val store = MemoStore(dir)
        val t0 = 1_700_000_000_000L
        val day = MemoLogic.DAY_MS
        val a = store.addMemo("A", now = t0)
        store.addMemo("B", now = t0 + 1000)

        store.answerSomedayPrompt(a.id, accept = true, now = t0 + 8 * day)
        store.flushPendingSave()

        val reloaded = MemoStore(dir)
        val memoA = reloaded.data.value.memos.first { it.id == a.id }
        assertTrue(memoA.isSomeday)
        assertTrue(memoA.somedayPromptDone)
        val today = java.time.Instant.ofEpochMilli(t0 + 8 * day)
            .atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
        assertEquals(today, reloaded.somedayPromptDay.value)
    }

    // ---- v0.20.1 ----

    @Test
    fun newMemoStoresTitleIndependentCoverKey() {
        val dir = tmpDir.newFolder("cover_key_new")
        val memo = MemoStore(dir).addMemo("歯")

        assertEquals(0, MemoStore(dir).data.value.memos.first { it.id == memo.id }.coverKey)
    }

    @Test
    fun memoWithoutCoverKeyKeepsItsLookAfterTitleEdit() {
        val dir = tmpDir.newFolder("cover_key_legacy")
        File(dir, "memos.json").writeText(
            """{"schemaVersion":2,"memos":[{"id":1,"body":"洗濯機の掃除","createdAt":1700000000000,"lowPriority":true}]}""",
        )
        val store = MemoStore(dir)
        val key = "洗濯機の掃除".hashCode()
        assertEquals(key, store.data.value.memos.single().coverKey)

        store.editBody(1L, "洗濯槽の掃除", null, null)
        store.flushPendingSave()

        assertEquals(key, MemoStore(dir).data.value.memos.single().coverKey)
    }

    @Test
    fun fullLengthMemoWithAllBlocksAndFourAttachmentTypesSurvivesArchive() {
        val source = MemoStore(tmpDir.newFolder())
        val body = "あ".repeat(MAX_BODY_CHARS)
        val blocks = BlockType.entries.map { MemoLogic.newBlock(it, it.name) }
        val memo = source.addMemo(body, blocks = blocks)
        val files = mapOf("a.jpg" to "image/jpeg", "b.mp3" to "audio/mpeg",
            "c.mp4" to "video/mp4", "d.pdf" to "application/pdf")
        files.forEach { (name, mime) ->
            requireNotNull(source.importAttachment(memo.id, name.byteInputStream(), name, mime,
                playerBlockId = if (name == "b.mp3") BlockType.PLAYER.name else null))
        }
        val zip = java.io.ByteArrayOutputStream().also { source.writeBackup(it) }
        val dir = tmpDir.newFolder()
        assertEquals(1, MemoStore(dir).restoreBackup(zip.toByteArray().inputStream()))
        val reopened = MemoStore(dir)
        val restored = reopened.data.value.memos.single()
        assertEquals(body, restored.body)
        assertEquals(BlockType.entries, restored.blocks.map { it.type })
        assertEquals(files.keys, restored.attachments.map { reopened.attachmentFile(it).readText() }.toSet())
        assertTrue(restored.attachments.any { it.id == restored.blocks.single { b -> b.type == BlockType.PLAYER }.attachmentId })
    }

    @Test
    fun failedFirstSaveCanRetryWithoutEditingOrOffering() {
        val dir = tmpDir.newFolder("first_retry")
        val store = MemoStore(dir)
        val obstacle = File(dir, "memos.json.tmp")
        assertTrue(obstacle.mkdir())
        val memo = store.addMemo("再試行")
        assertTrue(store.lastSaveFailed.value)
        store.postSomedayOffer(memo.id)
        assertNull(store.notice.value)
        assertFalse(store.retrySave())
        assertTrue(obstacle.delete())
        assertTrue(store.retrySave())
        assertFalse(store.lastSaveFailed.value)
        assertEquals("再試行", MemoStore(dir).data.value.memos.single().body)
    }

    @Test
    fun removingOnlyAttachmentThenLeavingDraftStillAllowsUndo() {
        val dir = tmpDir.newFolder("empty_attachment")
        val store = MemoStore(dir)
        val (id, att) = requireNotNull(store.importIntoDraft("", byteArrayOf(3).inputStream(), "a.pdf", "application/pdf"))
        assertTrue(store.removeAttachment(id, att.id))
        assertTrue(store.discardEmptyDraft(id))
        assertTrue(store.data.value.memos.isEmpty())
        store.postSomedayOffer(store.addMemo("別件").id)
        assertTrue(store.notice.value!!.restoresAttachments)
        assertTrue(store.undoLatestNotice())
        val restored = MemoStore(dir).data.value.memos.single { it.id == id }
        assertEquals(att.id, restored.attachments.single().id)
    }

    @Test
    fun cancellingMidCopyLeavesNeitherAnEmptyMemoNorAStagedFile() {
        val dir = tmpDir.newFolder("interrupt")
        val store = MemoStore(dir)
        val bytes = ByteArray(192 * 1024)
        var checks = 0
        assertNull(store.importIntoDraft("", bytes.inputStream(), "a.mp4", "video/mp4") { ++checks > 1 })
        assertTrue(store.data.value.memos.isEmpty())
        assertTrue(dir.listFiles().orEmpty().none { it.extension == "part" })
        val id = requireNotNull(store.importIntoDraft("", bytes.inputStream(), "a.mp4", "video/mp4")).first
        checks = 0
        assertNull(store.importAttachment(id, bytes.inputStream(), "b.mp4", "video/mp4") { ++checks > 1 })
        assertEquals(1, store.data.value.memos.single().attachments.size)
        val out = java.io.ByteArrayOutputStream()
        checks = 0
        val error = runCatching { store.writeBackup(out) { ++checks > 3 } }.exceptionOrNull()
        assertTrue(error is java.util.concurrent.CancellationException)
        val archive = java.io.ByteArrayOutputStream().also { store.writeBackup(it) }
        val targetDir = tmpDir.newFolder("cancelled_restore")
        val target = MemoStore(targetDir)
        checks = 0
        val restore = runCatching { target.restoreBackup(archive.toByteArray().inputStream()) { ++checks > 4 } }
        assertTrue(restore.exceptionOrNull() is java.util.concurrent.CancellationException)
        assertTrue(target.data.value.memos.isEmpty())
        assertTrue(targetDir.listFiles().orEmpty().none { it.name.startsWith("uroboe-restore-") })
        assertEquals(1, target.restoreBackup(archive.toByteArray().inputStream()))
    }

    @Test
    fun unreadableStoreIsNotMistakenForTheFirstLaunch() {
        val dir = tmpDir.newFolder("load_warning")
        File(dir, "memos.json").writeText("broken")
        val store = MemoStore(dir)
        assertTrue(store.notice.value?.text?.contains("バックアップ") == true)
        assertTrue(dir.listFiles().orEmpty().any { it.name.startsWith("memos.json.corrupt-") })
    }

    @Test
    fun failedChangeRetainsUndoWithoutReportingSuccess() {
        val dir = tmpDir.newFolder("notice_save")
        val store = MemoStore(dir)
        val memo = store.addMemo("旅行")
        val obstacle = File(dir, "memos.json.tmp")
        assertTrue(obstacle.mkdir())
        store.setLowPriority(memo.id, false)
        store.postNotice(MemoLogic.somedayResultLabel, "元に戻す", memo)
        val notice = requireNotNull(store.notice.value)
        assertEquals("この変更は未保存です", notice.text)
        assertTrue(obstacle.delete())
        assertTrue(store.retrySave())
        assertEquals(MemoLogic.somedayResultLabel, store.notice.value?.text)
        assertTrue(store.undoLatestNotice(notice.id))
        assertTrue(MemoStore(dir).data.value.memos.single().lowPriority)
    }

    @Test
    fun attachmentUndoNeverBringsBackReplacedPlayerMedia() {
        val store = MemoStore(tmpDir.newFolder())
        val memo = store.addMemo("曲", blocks = listOf(MemoBlock("player", BlockType.PLAYER)))
        fun attach(name: String, block: String? = null) = requireNotNull(store.importAttachment(
            memo.id, byteArrayOf(1).inputStream(), name, "audio/mp4", playerBlockId = block,
        ))
        attach("old", "player")
        val removed = attach("removed")
        assertTrue(store.removeAttachment(memo.id, removed.id))
        val new = attach("new", "player")
        assertTrue(store.undoLatestNotice())
        val current = store.data.value.memos.single()
        assertEquals(listOf(new.id, removed.id), current.attachments.map { it.id })
        assertEquals(new.id, current.blocks.single().attachmentId)
    }
}
