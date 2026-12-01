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
