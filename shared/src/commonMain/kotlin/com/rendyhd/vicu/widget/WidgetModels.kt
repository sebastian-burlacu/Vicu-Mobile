package com.rendyhd.vicu.widget

import com.rendyhd.vicu.ui.navigation.ViewTarget
import kotlinx.serialization.Serializable

@Serializable
enum class WidgetViewType {
    TODAY, INBOX, UPCOMING, ANYTIME, PROJECT, CUSTOM_LIST
}

/**
 * The screen a tap on the widget title opens. Null when the widget names a project that has no
 * usable id; the title then just opens the app.
 */
fun WidgetViewType.toViewTarget(viewId: String): ViewTarget? = when (this) {
    WidgetViewType.TODAY -> ViewTarget.Today
    WidgetViewType.INBOX -> ViewTarget.Inbox
    WidgetViewType.UPCOMING -> ViewTarget.Upcoming
    WidgetViewType.ANYTIME -> ViewTarget.Anytime
    WidgetViewType.PROJECT -> viewId.toLongOrNull()?.let { ViewTarget.Project(it) }
    WidgetViewType.CUSTOM_LIST -> viewId.takeIf { it.isNotBlank() }?.let { ViewTarget.CustomList(it) }
}

@Serializable
data class WidgetTaskItem(
    val id: Long,
    val title: String,
    val projectName: String = "",
    /** The project's colour as Vikunja stores it (`#rrggbb`), empty when it has none. */
    val projectColor: String = "",
    val dueDate: String = "",
    val priority: Int = 0,
    val done: Boolean = false,
)

/** The weight of the widget's title. */
@Serializable
enum class WidgetTitleWeight { REGULAR, MEDIUM, BOLD }

/** How a row is ticked off: the round mark the app uses, or a box, which reads denser. */
@Serializable
enum class WidgetTickShape { CIRCLE, CHECKBOX }

/**
 * How a widget draws, per instance. Text sizes are point sizes, set per line, the way a document
 * editor does it, and the tick and header buttons are sized from them rather than fixed.
 */
@Serializable
data class WidgetLook(
    val titlePoints: Int = 17,
    val taskPoints: Int = 13,
    val detailsPoints: Int = 11,
    val titleWeight: WidgetTitleWeight = WidgetTitleWeight.MEDIUM,
    /** Empty space above and below each task row, in dp; 0 puts the rows flush. */
    val rowPaddingDp: Int = 2,
    val tickShape: WidgetTickShape = WidgetTickShape.CIRCLE,
    val dividers: Boolean = false,
    val projectColors: Boolean = false,
    val projectNames: Boolean = false,
    val showCount: Boolean = false,
) {
    companion object {
        val DEFAULT = WidgetLook()

        const val MIN_POINTS = 8
        const val MAX_POINTS = 32
        const val MIN_ROW_PADDING = 0
        const val MAX_ROW_PADDING = 12

        fun points(value: Int) = value.coerceIn(MIN_POINTS, MAX_POINTS)

        fun rowPadding(value: Int) = value.coerceIn(MIN_ROW_PADDING, MAX_ROW_PADDING)
    }
}

/**
 * The sizes a look draws at. Everything scales from the point sizes so the rows stay as tight as the
 * text: a fixed tick beside small text costs a line of tasks. Shared by the Android widget and the
 * Configure screen's preview so what you set is what you see.
 */

/** The tick mark itself, never wider than the task text beside it, never smaller than a visible ring. */
fun tickImageDp(look: WidgetLook): Int = look.taskPoints.coerceIn(12, 24)

/** The clickable square around the tick; it never shrinks below something a thumb finds. */
fun tickTouchDp(look: WidgetLook): Int = (tickImageDp(look) + 6).coerceIn(24, 34)

/** The gap between the tick and the text. */
fun tickGapDp(look: WidgetLook): Int = if (look.taskPoints >= 14) 8 else 6

/** The + and microphone buttons follow the title, so a small title does not crowd the rows. */
fun buttonHeightDp(look: WidgetLook): Int = (look.titlePoints + 6).coerceIn(26, 36)

fun buttonWidthDp(look: WidgetLook): Int = buttonHeightDp(look) + 8

fun buttonIconDp(look: WidgetLook): Int = buttonHeightDp(look) - 8

/** The room inside the widget's rounded background; flush rows pack this too. */
fun outerPaddingDp(look: WidgetLook): Int = if (look.rowPaddingDp == 0) 10 else 14

/** The gap under the header row. */
fun headerGapDp(look: WidgetLook): Int = if (look.rowPaddingDp == 0) 2 else 6

/** Whether a divider goes under the [index]th of [count] rows: never under the last one. */
fun showDivider(index: Int, count: Int): Boolean = index < count - 1

@Serializable
data class TaskWidgetState(
    val viewType: WidgetViewType = WidgetViewType.TODAY,
    val viewId: String = "",
    val viewName: String = "Today",
    val tasks: List<WidgetTaskItem> = emptyList(),
    val totalCount: Int = 0,
    val lastUpdated: String = "",
    val error: String? = null,
    val smartAdd: Boolean = true,
    val contextNav: Boolean = true,
    val voiceButton: Boolean = true,
    /** Smart dictation can run, so the header offers the brain dump sparkle (Android widget). */
    val brainDumpButton: Boolean = false,
    val addToProjectId: Long = 0L, // for custom lists: which project the + button targets
    val transparentBackground: Boolean = false,
    /** The instance's appearance, read from its config on every draw. */
    val look: WidgetLook = WidgetLook.DEFAULT,
)

@Serializable
data class WidgetConfig(
    val viewType: WidgetViewType = WidgetViewType.TODAY,
    val viewId: String = "",
    val viewName: String = "Today",
    val transparentBackground: Boolean = false,
    val look: WidgetLook = WidgetLook.DEFAULT,
)

/** The instance's own look, whichever state the widget is in (logged out, loading, or full). */
fun TaskWidgetState.withLook(config: WidgetConfig): TaskWidgetState =
    copy(transparentBackground = config.transparentBackground, look = config.look)

/** Keep cached rows for appearance edits; a different view starts in the loading state. */
fun TaskWidgetState.withConfig(config: WidgetConfig): TaskWidgetState {
    val viewChanged = viewType != config.viewType || viewId != config.viewId
    return copy(
        viewType = config.viewType,
        viewId = config.viewId,
        viewName = config.viewName,
        transparentBackground = config.transparentBackground,
        // An appearance change redraws the rows that are already cached; only a new view clears them.
        look = config.look,
        tasks = if (viewChanged) emptyList() else tasks,
        totalCount = if (viewChanged) 0 else totalCount,
        lastUpdated = if (viewChanged) "" else lastUpdated,
        error = if (viewChanged) null else error,
        addToProjectId = if (viewChanged) 0L else addToProjectId,
    )
}
