package com.rendyhd.vicu.widget

import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.LocalContext
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.itemsIndexed
import androidx.glance.appwidget.provideContent
import androidx.glance.ColorFilter
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.background
import androidx.glance.color.ColorProvider
import com.rendyhd.vicu.R
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.rendyhd.vicu.MainActivity
import com.rendyhd.vicu.putViewTarget
import com.rendyhd.vicu.ui.navigation.ViewTarget
import com.rendyhd.vicu.voice.VoiceAddActivity
import com.rendyhd.vicu.ui.theme.VicuDarkColorScheme
import com.rendyhd.vicu.ui.theme.VicuDarkColors
import com.rendyhd.vicu.ui.theme.VicuLightColorScheme
import com.rendyhd.vicu.ui.theme.VicuLightColors
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.util.DateUtils
import com.rendyhd.vicu.util.DueDates
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

class TaskListWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT = DpSize(120.dp, 48.dp)
        private val MEDIUM = DpSize(200.dp, 100.dp)
        private val LARGE = DpSize(250.dp, 200.dp)
    }

    override val stateDefinition = TaskWidgetStateDefinition

    override val sizeMode = SizeMode.Responsive(setOf(COMPACT, MEDIUM, LARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val colors = loadWidgetColors(context)
        provideContent {
            val prefs = currentState<androidx.datastore.preferences.core.Preferences>()
            val state = TaskWidgetStateDefinition.parseState(prefs)

            GlanceTheme(colors = colors) {
                val size = androidx.glance.LocalSize.current
                when {
                    size.width < 200.dp || size.height < 100.dp -> CompactWidget(state)
                    else -> ScrollableWidget(state)
                }
            }
        }
    }
}

// Status and priority colours come from the Vicu roles (not the Material You theming of the widget).
private val overdueColor = ColorProvider(
    day = VicuLightColorScheme.error,
    night = VicuDarkColorScheme.error,
)

/** The vector drawable of a priority mark (docs/design-system-v1.md), or null when none is shown. */
internal fun priorityMarkDrawable(priority: Int): Int? = when (priority) {
    1 -> R.drawable.ic_priority_bars_1
    2 -> R.drawable.ic_priority_bars_2
    3 -> R.drawable.ic_priority_bars_3
    4, 5 -> R.drawable.ic_priority_urgent
    else -> null
}

private fun priorityMarkDescription(priority: Int): String? = when (priority) {
    1 -> "Low priority"
    2 -> "Medium priority"
    3 -> "High priority"
    4 -> "Urgent priority"
    5 -> "Do now priority"
    else -> null
}

private fun priorityColor(priority: Int) = ColorProvider(
    day = VicuLightColors.priority(priority) ?: VicuLightColors.priorityLow,
    night = VicuDarkColors.priority(priority) ?: VicuDarkColors.priorityLow,
)

@Composable
private fun GlanceModifier.widgetBackground(state: TaskWidgetState): GlanceModifier =
    if (state.transparentBackground) background(Color.Transparent)
    else background(GlanceTheme.colors.widgetBackground)

/** The widget title's weight, as Glance spells it. */
private fun glanceWeight(weight: WidgetTitleWeight) = when (weight) {
    WidgetTitleWeight.REGULAR -> FontWeight.Normal
    WidgetTitleWeight.MEDIUM -> FontWeight.Medium
    WidgetTitleWeight.BOLD -> FontWeight.Bold
}

/** A project's colour from how Vikunja stores it (`#rrggbb` or `#aarrggbb`); null when it has none. */
internal fun parseProjectColor(hex: String): Color? {
    val body = hex.trim().removePrefix("#")
    val full = when (body.length) {
        6 -> "ff$body"
        8 -> body
        else -> return null
    }
    return full.toLongOrNull(16)?.let { Color(it) }
}

// Action callbacks for deep linking
class OpenTaskEntryAction : ActionCallback {
    companion object {
        val DefaultProjectIdKey = ActionParameters.Key<Long>("default_project_id")
    }
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_SHOW_TASK_ENTRY, true)
            val projectId = parameters[DefaultProjectIdKey] ?: 0L
            if (projectId != 0L) {
                putExtra(MainActivity.EXTRA_DEFAULT_PROJECT_ID, projectId)
            }
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        context.startActivity(intent)
    }
}

class OpenWidgetViewAction : ActionCallback {
    companion object {
        val ViewTypeKey = ActionParameters.Key<String>("view_type")
        val ViewIdKey = ActionParameters.Key<String>("view_id")
    }
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val intent = Intent(context, MainActivity::class.java).apply {
            // The action parameters can only carry strings; the intent carries the typed target.
            ViewTarget.parse(parameters[ViewTypeKey], parameters[ViewIdKey])?.let { putViewTarget(it) }
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        context.startActivity(intent)
    }
}

class OpenTaskDetailAction : ActionCallback {
    companion object {
        val TaskIdKey = ActionParameters.Key<Long>("task_id")
    }
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val taskId = parameters[TaskIdKey] ?: return
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra("task_id", taskId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        context.startActivity(intent)
    }
}

/**
 * Opens the app straight into a brain dump (the header's sparkle): the assistant's draft sheet with
 * the microphone on and Brain dump switched on, for the widget's own list. Android's RemoteViews
 * cannot see a hold, so the sparkle is the widget's stand-in for sliding the + up.
 */
class StartBrainDumpAction : ActionCallback {
    companion object {
        val ListNameKey = ActionParameters.Key<String>("list_name")
        val ProjectIdKey = ActionParameters.Key<Long>("default_project_id")
        /** The widget shows Today: its dump's tasks land on today, as the Today screen's + does. */
        val DueTodayKey = ActionParameters.Key<Boolean>("due_today")
    }

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_START_DICTATION, true)
            putExtra(MainActivity.EXTRA_DICTATION_BRAIN_DUMP, true)
            parameters[ListNameKey]?.takeIf { it.isNotBlank() }?.let {
                putExtra(MainActivity.EXTRA_DICTATION_LIST_NAME, it)
            }
            parameters[ProjectIdKey]?.takeIf { it != 0L }?.let {
                putExtra(MainActivity.EXTRA_DICTATION_PROJECT_ID, it)
            }
            if (parameters[DueTodayKey] == true) {
                val zone = TimeZone.currentSystemDefault()
                putExtra(
                    MainActivity.EXTRA_DICTATION_DUE_DATE,
                    DueDates.today(Clock.System.todayIn(zone), zone).toString(),
                )
            }
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        context.startActivity(intent)
    }
}

/**
 * Resolves which project the + button should add tasks to, based on the widget state.
 * - PROJECT widget → that project's ID
 * - CUSTOM_LIST widget → the list's addToProjectId (0 = inbox)
 * - Everything else → 0 (inbox)
 */
private fun resolveAddProjectId(state: TaskWidgetState): Long {
    if (!state.smartAdd) return 0L
    return when (state.viewType) {
        WidgetViewType.PROJECT -> state.viewId.toLongOrNull() ?: 0L
        WidgetViewType.CUSTOM_LIST -> state.addToProjectId
        else -> 0L
    }
}

/**
 * Builds the click action for the widget title.
 * When contextNav is enabled, navigates to the matching screen.
 * Otherwise, just opens the app.
 */
@Composable
private fun titleClickAction(state: TaskWidgetState): Action {
    val target = if (state.contextNav) state.viewType.toViewTarget(state.viewId) else null
    return if (target != null) {
        actionRunCallback<OpenWidgetViewAction>(
            actionParametersOf(
                OpenWidgetViewAction.ViewTypeKey to target.typeName,
                OpenWidgetViewAction.ViewIdKey to target.idOrEmpty,
            )
        )
    } else {
        actionStartActivity<MainActivity>()
    }
}

@Composable
private fun CompactWidget(state: TaskWidgetState) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(16.dp)
            .widgetBackground(state)
            .clickable(titleClickAction(state))
            .padding(outerPaddingDp(state.look).dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = state.viewName,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontWeight = glanceWeight(state.look.titleWeight),
                    fontSize = state.look.titlePoints.sp,
                ),
                modifier = GlanceModifier.defaultWeight(),
            )
            AddButton(state)
        }
    }
}

@Composable
private fun ScrollableWidget(state: TaskWidgetState) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(16.dp)
            .widgetBackground(state)
            .padding(outerPaddingDp(state.look).dp),
    ) {
        WidgetHeader(state)
        Spacer(modifier = GlanceModifier.height(headerGapDp(state.look).dp))
        val error = state.error
        if (error != null) {
            Box(
                modifier = GlanceModifier.fillMaxSize()
                    .clickable(actionStartActivity<MainActivity>()),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = error,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = state.look.taskPoints.sp,
                    ),
                )
            }
        } else if (state.tasks.isEmpty()) {
            Box(
                modifier = GlanceModifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (state.lastUpdated.isEmpty()) "Loading..." else "No tasks",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = state.look.taskPoints.sp,
                    ),
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                itemsIndexed(state.tasks, itemId = { _, task -> task.id }) { index, task ->
                    // Row plus its divider as one item: emitted as separate items the line landed on
                    // top of the text, and the last row grew a line with nothing under it.
                    Column(modifier = GlanceModifier.fillMaxWidth()) {
                        WidgetTaskRow(task, state.look)
                        if (state.look.dividers && showDivider(index, state.tasks.size)) {
                            Box(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(GlanceTheme.colors.outline),
                            ) {}
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetHeader(state: TaskWidgetState) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            // The total is the view's own count, not the rows that fit: "Today · 12".
            text = if (state.look.showCount && state.totalCount > 0) {
                "${state.viewName} · ${state.totalCount}"
            } else {
                state.viewName
            },
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontWeight = glanceWeight(state.look.titleWeight),
                fontSize = state.look.titlePoints.sp,
            ),
            modifier = GlanceModifier
                .defaultWeight()
                .clickable(titleClickAction(state)),
        )
        if (state.voiceButton) {
            VoiceButton(state.look)
            Spacer(GlanceModifier.width(8.dp))
        }
        if (state.brainDumpButton) {
            BrainDumpButton(state)
            Spacer(GlanceModifier.width(8.dp))
        }
        AddButton(state)
    }
}

/** Adds a task by voice without opening the app ([VoiceAddActivity]). */
@Composable
private fun VoiceButton(look: WidgetLook) {
    Box(
        modifier = GlanceModifier
            .height(buttonHeightDp(look).dp)
            .width(buttonWidthDp(look).dp)
            .cornerRadius((buttonHeightDp(look) / 2).dp)
            .background(GlanceTheme.colors.secondaryContainer)
            .clickable(actionStartActivity<VoiceAddActivity>()),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_mic),
            contentDescription = "Add a task by voice",
            modifier = GlanceModifier.size(buttonIconDp(look).dp),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onSecondaryContainer),
        )
    }
}

/** Opens the app straight into a brain dump for this widget's list; the stand-in for sliding the + up. */
@Composable
private fun BrainDumpButton(state: TaskWidgetState) {
    val action = actionRunCallback<StartBrainDumpAction>(
        actionParametersOf(
            StartBrainDumpAction.ListNameKey to state.viewName,
            StartBrainDumpAction.ProjectIdKey to resolveAddProjectId(state),
            StartBrainDumpAction.DueTodayKey to (state.viewType == WidgetViewType.TODAY),
        )
    )
    Box(
        modifier = GlanceModifier
            .height(buttonHeightDp(state.look).dp)
            .width(buttonWidthDp(state.look).dp)
            .cornerRadius((buttonHeightDp(state.look) / 2).dp)
            .background(GlanceTheme.colors.tertiaryContainer)
            .clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_brain_dump),
            contentDescription = "Brain dump",
            modifier = GlanceModifier.size(buttonIconDp(state.look).dp),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onTertiaryContainer),
        )
    }
}

@Composable
private fun AddButton(state: TaskWidgetState) {
    val projectId = resolveAddProjectId(state)
    val action = if (projectId != 0L) {
        actionRunCallback<OpenTaskEntryAction>(
            actionParametersOf(OpenTaskEntryAction.DefaultProjectIdKey to projectId)
        )
    } else {
        actionRunCallback<OpenTaskEntryAction>()
    }
    Box(
        modifier = GlanceModifier
            .height(buttonHeightDp(state.look).dp)
            .width(buttonWidthDp(state.look).dp)
            .cornerRadius((buttonHeightDp(state.look) / 2).dp)
            .background(GlanceTheme.colors.primary)
            .clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_add),
            contentDescription = "Add task",
            modifier = GlanceModifier.size(buttonIconDp(state.look).dp),
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary),
        )
    }
}

@Composable
private fun WidgetTaskRow(task: WidgetTaskItem, look: WidgetLook) {
    val projectColor = if (look.projectColors) parseProjectColor(task.projectColor) else null
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .padding(vertical = look.rowPaddingDp.dp)
            .clickable(
                actionRunCallback<OpenTaskDetailAction>(
                    actionParametersOf(OpenTaskDetailAction.TaskIdKey to task.id)
                )
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The project's own colour, a bar beside the tick; the same colour the app shows it with.
        if (projectColor != null) {
            Box(
                modifier = GlanceModifier
                    .width(4.dp)
                    .height(tickTouchDp(look).dp)
                    .cornerRadius(2.dp)
                    .background(projectColor),
            ) {}
            Spacer(modifier = GlanceModifier.width(6.dp))
        }
        val tick = tickTouchDp(look)
        val circle = look.tickShape == WidgetTickShape.CIRCLE
        Box(
            modifier = GlanceModifier
                .size(tick.dp)
                .cornerRadius(if (circle) (tick / 2).dp else 6.dp)
                .clickable(
                    actionRunCallback<ToggleTaskCallback>(
                        actionParametersOf(ToggleTaskCallback.TaskIdKey to task.id)
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(
                    when {
                        task.done && circle -> R.drawable.ic_widget_circle_checked
                        task.done -> R.drawable.ic_widget_box_checked
                        circle -> R.drawable.ic_widget_circle_unchecked
                        else -> R.drawable.ic_widget_box_unchecked
                    }
                ),
                contentDescription = if (task.done) "Completed" else "Mark complete",
                modifier = GlanceModifier.size(tickImageDp(look).dp),
                colorFilter = if (task.done) null else ColorFilter.tint(GlanceTheme.colors.outline),
            )
        }
        Spacer(modifier = GlanceModifier.width(tickGapDp(look).dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = task.title,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = look.taskPoints.sp,
                ),
                maxLines = 1,
            )
            // The time shows only when the due date has an explicit one, in the device's 12/24 hour style.
            val zone = TimeZone.currentSystemDefault()
            val dateLabel = DateDisplay.formatDue(
                DateContext.ROW,
                task.dueDate,
                Clock.System.todayIn(zone),
                zone,
                DateDisplayFormat.system(DateFormat.is24HourFormat(LocalContext.current)),
            )
            val nameLabel = if (look.projectNames) task.projectName else ""
            if (dateLabel.isNotEmpty() || nameLabel.isNotEmpty()) {
                Text(
                    text = listOf(dateLabel, nameLabel).filter { it.isNotEmpty() }.joinToString("  ·  "),
                    style = TextStyle(
                        color = if (DateUtils.isOverdue(task.dueDate)) overdueColor else GlanceTheme.colors.onSurfaceVariant,
                        fontSize = look.detailsPoints.sp,
                    ),
                    maxLines = 1,
                )
            }
        }
        // Priority mark: the same shapes as the app (bars for low to high, a square for urgent), tinted by the priority role.
        priorityMarkDrawable(task.priority)?.let { drawable ->
            Image(
                provider = ImageProvider(drawable),
                contentDescription = priorityMarkDescription(task.priority),
                modifier = GlanceModifier.size(14.dp),
                colorFilter = ColorFilter.tint(priorityColor(task.priority)),
            )
        }
    }
}
