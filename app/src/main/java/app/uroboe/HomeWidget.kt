package app.uroboe

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews

/**
 * ホーム画面に、いま上にあるメモの題名だけを置く。
 * 件数や「遅れ」は出さない。通信もしない。タップするとアプリが開く。
 */
class HomeWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = remoteViews(context)
        ids.forEach { id -> manager.updateAppWidget(id, views) }
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = android.content.ComponentName(context, HomeWidget::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            val views = remoteViews(context)
            manager.updateAppWidget(ids, views)
        }

        internal fun remoteViews(context: Context): RemoteViews {
            val title = runCatching { headline(context) }.getOrDefault("うろぼえ")
            val views = RemoteViews(context.packageName, R.layout.widget_home)
            // 最小の高さでもメモの題名を優先する。
            val largeText = context.resources.configuration.fontScale >= LARGE_FONT_SCALE
            views.setViewVisibility(R.id.widget_label, if (largeText) View.GONE else View.VISIBLE)
            views.setTextViewText(R.id.widget_title, title)
            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, open)
            return views
        }

        internal fun headlineFor(memos: List<Memo>, now: Long): String {
            // v0.20.0：ホームの上と同じ順（浮かんでいる「いつかやる」→ 新しい普通のメモ → 箱の先頭）
            val sorted = MemoLogic.sortActiveByForgettingCurve(memos, now)
            val top = MemoLogic.surfacedSomeday(sorted, now).firstOrNull()
                ?: MemoLogic.sortNormal(memos).firstOrNull()
                ?: sorted.firstOrNull()
            val text = top?.title.orEmpty()
            return text.ifBlank { if (top == null) "メモは、ここに静かにおいておけます" else "（題名のないメモ）" }
        }

        private fun headline(context: Context): String {
            val store = MemoStoreHolder.get(context)
            return headlineFor(store.data.value.memos, store.effectiveNow())
        }
    }
}
