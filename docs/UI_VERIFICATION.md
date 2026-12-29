# UI検証（実機なし検証の標準・2026-11-23 導入）

JVM 上で主要画面の表示と操作を検証する。Android のファイル選択、実キーボード、読み上げなどは端末またはエミュレーターで別に確認する。

## 構成

- **ScreenshotTest**（`app/src/test/java/app/uroboe/ScreenshotTest.kt`）
  Robolectric + Roborazzi で主要画面を描画し、ゴールデン画像を記録／照合する。
  あわせてセマンティクス構造チェック（主要ノードが表示され、幅・高さが 0 でないこと）で
  レイアウト崩壊（Migakeru 型の真っ白）を捕まえる。
  カバー画面：ホーム（メモあり／初回／空）、検索と保存失敗、書く画面、詳細画面（節目到達メモ）。
  初回の文字2倍は既存ファイル名の onboarding_first.png で照合する。比較条件と手動での再確認は [体験レビュー](UX_REVIEW_2026-12-29.md) を参照。
  **拡大フォントテスト**（`editScreen_largeFont_longCaption`、v0.7.1で追加。UX審査 U-5 対応）：
  360dp＋フォントスケール1.3倍で詳細画面を描画し、2列の各ラベルが1行で省略されずに読めることを確認する。
  画像比較は標準の固定配色、端末配色の適用は MaterialThemeTest で確認する。

- **UiInteractionTest** では初回の作成、編集、検索中の最後のメモの完了と取り消し、横画面のシート末尾、カレンダー・評価・表のアクセシビリティ情報、予測型戻るの中断を確認する。
- **WidgetLayoutTest** ではホームウィジェットの最小サイズで、標準・1.5倍・2倍の文字で題名1行分の高さを確認する。
- **ValueJourneyTest** では、書く→預ける→戻ってくる→まだやらない→やる→手放す→元に戻す、を実際のアプリ画面で日数を進めながら通す。基準は [VALUE_SCORE.md](VALUE_SCORE.md)。
- **MotionTest** では動作途中の反転、アニメーション無効時と設定変更時の表示を確認する。
- **MemoStoreTest** では3,000字、全11種の部品、4形式の添付を含むZIPの復元も確認する。添付データは保存検証用のバイト列で、再生可否は端末で確認する。
- **ReminderDeliveryTest** では通知が無効な間の抑止と再許可後の当日1回の通知を確認する。
- 画像比較には横画面のダーク表示（文字2倍）とタブレット（1.5倍）を含む。GitHub Actions では画像比較を除くため、ローカルで照合する。

## 実行

```bash
./verify-ui.sh          # 照合（交付前チェックはこれ）
./verify-ui.sh record   # ゴールデン再記録（画面を意図して変えた時だけ）
```

- ローカルで Gradle Wrapper を使う場合は `UROBOE_GRADLE=./gradlew` を設定する。
- ゴールデンは `app/src/test/screenshots/` に置き、コードと同じコミットに入れる。
- 再記録したら PNG を必ず目視確認する（崩壊した画面を正解として記録しないため）。

## 導入時の記録（2026-11-23）と落とし穴

- 結果：全23件合格（単体9+5、画面5、操作4）。ゴールデン5枚を目視確認済み。
  照合ラン（verifyRoborazziDebug・全件）でも一致を確認。
- Roborazzi 1.79 の注意点（実測）：
  - 素の `testDebugUnitTest` では capture は記録も照合もされない（無言で素通り）。
    必ずプラグインの `recordRoborazziDebug` / `verifyRoborazziDebug` タスクで実行する。
  - `captureRoboImage` は View の拡張関数 `view.captureRoboImage(file = ...)` が正しい形。
  - Compose 拡張（onRoot().captureRoboImage）はこの環境ではファイルを書かなかった。
- Robolectric + Compose の注意点（実測）：
  - `createAndroidComposeRule<ComponentActivity>()` は、デバッグ用マニフェスト
    （`app/src/debug/AndroidManifest.xml`）に ComponentActivity の宣言がないと
    "Unable to resolve activity" で全件失敗する。ui-test-manifest 依存だけでは単体テスト側に効かない。
  - `captureToImage()` は一時停止ルーパーの再描画待ちでタイムアウトする。使わない。
  - 画素レベルの真っ白チェックは描画経路差で空振りが続いたため、bounds による構造チェックに切り替えた。
  - ネイティブライブラリの展開先は `java.io.tmpdir` をプロジェクト内（`.local/tmp`）に寄せた
    （VM の /tmp は 512MB tmpfs で、他プロジェクトの展開残りで埋まると展開に失敗する）。
    設定は `app/build.gradle.kts` の testOptions に集約。
  - テストデータは `TestFixtures` で時刻固定（実行日に依存しない）。
- 導入当日は全プロジェクト同時ビルドで OOM・ランタイム再起動が多発した。
  ビルド直列化ルール導入後はロック経由で安定した。
