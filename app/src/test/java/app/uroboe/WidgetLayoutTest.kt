package app.uroboe

import android.content.res.Configuration
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "320dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetLayoutTest {
    @Test
    fun minimumWidgetKeepsTitleVisibleAtLargeFont() {
        val app = RuntimeEnvironment.getApplication()
        for (scale in listOf(1f, 1.5f, 2f)) {
            val context = app.createConfigurationContext(Configuration().apply { fontScale = scale })
            val views = HomeWidget.remoteViews(context).apply(context, FrameLayout(context))
            val density = context.resources.displayMetrics.density
            fun exact(dp: Int) = View.MeasureSpec.makeMeasureSpec((dp * density).toInt(), View.MeasureSpec.EXACTLY)
            views.measure(exact(180), exact(80))
            views.layout(0, 0, views.measuredWidth, views.measuredHeight)
            val title = views.findViewById<TextView>(R.id.widget_title)
            assertTrue(title.text.isNotBlank())
            assertTrue("fontScale=$scale height=${title.height} line=${title.lineHeight}", title.height >= title.lineHeight)
            assertEquals(if (scale == 1f) View.VISIBLE else View.GONE,
                views.findViewById<View>(R.id.widget_label).visibility)
        }
    }
}
