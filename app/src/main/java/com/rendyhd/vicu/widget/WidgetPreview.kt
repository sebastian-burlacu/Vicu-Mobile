package com.rendyhd.vicu.widget

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.text.format.DateFormat
import androidx.compose.ui.platform.LocalContext
import com.rendyhd.vicu.R
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.ui.theme.VicuDarkColorScheme
import com.rendyhd.vicu.ui.theme.VicuDarkColors
import com.rendyhd.vicu.ui.theme.VicuLightColorScheme
import com.rendyhd.vicu.ui.theme.VicuLightColors
import com.rendyhd.vicu.util.DateUtils
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

/**
 * The Configure screen's drawing of the widget, so the options show their effect without leaving the
 * screen to look at the home screen.
 *
 * Glance 1.1.1 has no in-app host for a widget, so this mirrors [TaskListWidget]'s list layout from
 * the same pieces it uses: the shared size functions in [WidgetModels.kt], the same vector marks, the
 * same date formatting and the same colour scheme the widget is given. It is not the widget; the row
 * metrics come from the shared functions so the two cannot drift apart.
 *
 * Rows are the widget's own cached ones when it has them, [sampleTasks] otherwise, so the preview is
 * never empty while a look is being chosen.
 */
@Composable
fun WidgetPreview(
    config: WidgetConfig,
    cached: TaskWidgetState?,
    scheme: ColorScheme,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val state = (cached ?: TaskWidgetState()).withConfig(config)
    val look = state.look
    val all = state.tasks.ifEmpty { sampleTasks() }
    val count = if (state.tasks.isEmpty()) all.size else state.totalCount
    val specs = all.map { PreviewRowSpec(it, detailsLine(it, look)) }
    val shown = specs.take(previewRowCount(specs, look, previewHeightDp))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(previewHeightDp.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (state.transparentBackground) Color.Transparent else widgetBackground(scheme)),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(outerPaddingDp(look).dp)) {
            PreviewHeader(state, count, scheme)
            Spacer(modifier = Modifier.height(headerGapDp(look).dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                shown.forEachIndexed { index, spec ->
                    PreviewRow(spec, look, scheme, dark)
                    if (look.dividers && showDivider(index, shown.size)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(scheme.outline),
                        )
                    }
                }
            }
        }
    }
}

const val previewHeightDp = 176

/** A preview row: the task and the second line it would draw, computed once for sizing and drawing. */
data class PreviewRowSpec(val task: WidgetTaskItem, val details: String)

/** How tall one preview row is, the same way the widget lays it out. */
private fun rowHeightDp(spec: PreviewRowSpec, look: WidgetLook, withDivider: Boolean): Int {
    val text = (spec.task.title.lineHeight(look.taskPoints) +
        if (spec.details.isNotEmpty()) spec.details.lineHeight(look.detailsPoints) else 0)
    return text + 2 * look.rowPaddingDp + if (withDivider) 1 else 0
}

/**
 * The line height a [points]pt line takes. Glance gives its Text no leading, so the widget draws each
 * line at the font's natural height; the preview matches it instead of inheriting a Material style.
 */
internal fun lineLeading(points: Int): Int = (points * 1.3f).roundToInt()

/** A line of [points]pt text, with the leading that adds. */
private fun String.lineHeight(points: Int): Int = lineLeading(points)

/** The second line a row draws at this look: its due date label, then its project when shown. */
@Composable
fun detailsLine(task: WidgetTaskItem, look: WidgetLook): String {
    val zone = TimeZone.currentSystemDefault()
    val dateLabel = DateDisplay.formatDue(
        DateContext.ROW,
        task.dueDate,
        Clock.System.todayIn(zone),
        zone,
        DateDisplayFormat.system(DateFormat.is24HourFormat(LocalContext.current)),
    )
    val nameLabel = if (look.projectNames) task.projectName else ""
    return listOf(dateLabel, nameLabel).filter { it.isNotEmpty() }.joinToString("  \u00b7  ")
}

/**
 * How many rows the preview can show whole: [previewHeightDp] less its padding, the header and the
 * gap under it. A row cut in half read as a broken layout.
 */
internal fun previewRowCount(specs: List<PreviewRowSpec>, look: WidgetLook, heightDp: Int): Int {
    val header = maxOf(
        "".lineHeight(look.titlePoints),
        buttonHeightDp(look),
    ) + headerGapDp(look)
    var used = heightDp - 2 * outerPaddingDp(look) - header
    var fitted = 0
    for (spec in specs) {
        val height = rowHeightDp(spec, look, look.dividers)
        if (height > used) break
        used -= height
        fitted++
    }
    return fitted
}

/**
 * The colour Glance draws the widget's background with: its `widgetBackground` is the scheme's
 * `secondaryContainer` with the tone pushed 5 (light colours) or 10 (dark ones), so the preview shows
 * the same panel the launcher will show rather than the raw container colour.
 */
private fun widgetBackground(scheme: ColorScheme): Color {
    val hct = FloatArray(3)
    androidx.core.graphics.ColorUtils.colorToM3HCT(scheme.secondaryContainer.toArgb(), hct)
    val tone = (hct[2] + if (hct[2] > 50f) 5f else -10f).coerceIn(0f, 100f)
    return Color(androidx.core.graphics.ColorUtils.M3HCTToColor(hct[0], hct[1], tone))
}

@Composable
private fun PreviewHeader(state: TaskWidgetState, count: Int, scheme: ColorScheme) {
    val look = state.look
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (look.showCount && count > 0) "${state.viewName} · $count" else state.viewName,
            color = scheme.onSurface,
            fontSize = look.titlePoints.sp,
            fontWeight = composeWeight(look.titleWeight),
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        // The microphone follows the app's own widget setting, not the per-widget look.
        if (state.voiceButton) {
            PreviewPill(
                icon = R.drawable.ic_widget_mic,
                background = scheme.secondaryContainer,
                tint = scheme.onSecondaryContainer,
                look = look,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        if (state.brainDumpButton) {
            PreviewPill(
                icon = R.drawable.ic_widget_brain_dump,
                background = scheme.tertiaryContainer,
                tint = scheme.onTertiaryContainer,
                look = look,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        PreviewPill(
            icon = R.drawable.ic_widget_add,
            background = scheme.primary,
            tint = scheme.onPrimary,
            look = look,
        )
    }
}

@Composable
private fun PreviewPill(icon: Int, background: Color, tint: Color, look: WidgetLook) {
    val height = buttonHeightDp(look)
    Box(
        modifier = Modifier
            .size(height.dp, buttonWidthDp(look).dp)
            .clip(RoundedCornerShape((height / 2).dp))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint),
            modifier = Modifier.size(buttonIconDp(look).dp),
        )
    }
}

@Composable
private fun PreviewRow(spec: PreviewRowSpec, look: WidgetLook, scheme: ColorScheme, dark: Boolean) {
    val task = spec.task
    val tick = tickTouchDp(look)
    val circle = look.tickShape == WidgetTickShape.CIRCLE
    val projectColor = if (look.projectColors) parseProjectColor(task.projectColor) else null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = look.rowPaddingDp.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (projectColor != null) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(tick.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(projectColor),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Box(
            modifier = Modifier
                .size(tick.dp)
                .clip(if (circle) CircleShape else RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(
                    when {
                        task.done && circle -> R.drawable.ic_widget_circle_checked
                        task.done -> R.drawable.ic_widget_box_checked
                        circle -> R.drawable.ic_widget_circle_unchecked
                        else -> R.drawable.ic_widget_box_unchecked
                    }
                ),
                contentDescription = null,
                colorFilter = if (task.done) null else androidx.compose.ui.graphics.ColorFilter.tint(scheme.outline),
                modifier = Modifier.size(tickImageDp(look).dp),
            )
        }
        Spacer(modifier = Modifier.width(tickGapDp(look).dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.title,
                color = scheme.onSurface,
                fontSize = look.taskPoints.sp,
                // Without this the preview inherits Material's 24sp body line height and its rows come
                // out far taller than the widget's, so the panel fits two rows where the widget fits four.
                lineHeight = lineLeading(look.taskPoints).sp,
                maxLines = 1,
            )
            if (spec.details.isNotEmpty()) {
                Text(
                    text = spec.details,
                    // The widget takes status and priority colours from the Vicu roles, not the
                    // (possibly dynamic) widget theme; the preview does the same.
                    color = if (DateUtils.isOverdue(task.dueDate))
                        (if (dark) VicuDarkColorScheme else VicuLightColorScheme).error
                    else scheme.onSurfaceVariant,
                    fontSize = look.detailsPoints.sp,
                    lineHeight = lineLeading(look.detailsPoints).sp,
                    maxLines = 1,
                )
            }
        }
        priorityMarkDrawable(task.priority)?.let { drawable ->
            val roles = if (dark) VicuDarkColors else VicuLightColors
            Image(
                painter = painterResource(drawable),
                contentDescription = null,
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                    roles.priority(task.priority) ?: roles.priorityLow,
                ),
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

private fun composeWeight(weight: WidgetTitleWeight): FontWeight = when (weight) {
    WidgetTitleWeight.REGULAR -> FontWeight.Normal
    WidgetTitleWeight.MEDIUM -> FontWeight.Medium
    WidgetTitleWeight.BOLD -> FontWeight.Bold
}

/**
 * The rows a fresh preview shows: enough to judge spacing, the count, the second line and every
 * option that only appears with the right kind of row (overdue, no date, a done task, a project
 * colour). Dated around today, so the labels read as the real ones would.
 */
fun sampleTasks(
    today: LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault()),
    zone: TimeZone = TimeZone.currentSystemDefault(),
): List<WidgetTaskItem> {
    fun stamp(dayOffset: Int, hour: Int): String =
        (today.plus(dayOffset, DateTimeUnit.DAY).atStartOfDayIn(zone) + hour.hours).toString()

    return listOf(
        WidgetTaskItem(1, "Fix Lee's chair", "Home", "#3f51b5", stamp(0, 17), 0, false),
        WidgetTaskItem(2, "Call Home Depot for water filter", "Home", "#3f51b5", stamp(1, 9), 3, false),
        WidgetTaskItem(3, "Replace garage opener light", "Home", "#3f51b5", stamp(-1, 18), 0, false),
        WidgetTaskItem(4, "Call pest control", "Inbox", "", "", 0, false),
        WidgetTaskItem(5, "Finish reading Talkability", "Reading", "#009688", stamp(6, 20), 1, true),
        WidgetTaskItem(6, "Look into Glowing Growth", "Ideas", "#ff9800", stamp(3, 12), 4, false),
        WidgetTaskItem(7, "Clean up paint spill in basement", "Home", "#3f51b5", stamp(0, 8), 0, false),
        WidgetTaskItem(8, "Renew the library card", "Errands", "#e91e63", stamp(9, 10), 0, false),
    )
}
