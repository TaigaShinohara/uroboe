package app.uroboe

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource

enum class ActionIconKind(@DrawableRes val drawable: Int) {
    ToTop(R.drawable.ms_vertical_align_top),
    Clock(R.drawable.ms_schedule),
    Bookmark(R.drawable.ms_bookmark),
    CheckCircle(R.drawable.ms_check_circle),
    Undo(R.drawable.ms_undo),
    Trash(R.drawable.ms_delete),
    Photo(R.drawable.ms_image),
    File(R.drawable.ms_attach_file),
    Plus(R.drawable.ms_add),
    Minus(R.drawable.ms_remove),
    Refresh(R.drawable.ms_refresh),
    BlockCheck(R.drawable.ms_check_box),
    BlockToggle(R.drawable.ms_toggle_on),
    BlockTabs(R.drawable.ms_tab),
    BlockCard(R.drawable.ms_style),
    BlockCounter(R.drawable.ms_exposure_plus_1),
    BlockCalendar(R.drawable.ms_calendar_month),
    BlockGrid(R.drawable.ms_grid_on),
    BlockPlay(R.drawable.ms_play_circle),
    BlockProgress(R.drawable.ms_trending_up),
    BlockStar(R.drawable.ms_star),
    BlockMeasure(R.drawable.ms_straighten),
}

@Composable
fun ActionIcon(kind: ActionIconKind, color: Color, modifier: Modifier = Modifier) {
    Icon(painterResource(kind.drawable), contentDescription = null, modifier = modifier, tint = color)
}
