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

/** A size's line: `MEDIUM` is what that line drew before these options existed. */
@Serializable
enum class WidgetLine { TITLE, TASK, DETAILS }

/** One text size, set per line in the Configure screen. */
@Serializable
enum class WidgetTextSize {
    SMALL, MEDIUM, LARGE;

    /** The points this size draws on [line]. */
    fun points(line: WidgetLine): Int = when (line) {
        WidgetLine.TITLE -> 18
        WidgetLine.TASK -> 14
        WidgetLine.DETAILS -> 11
    } + when (this) {
        SMALL -> -2
        MEDIUM -> 0
        LARGE -> 3
    }
}

/** The weight of the widget's title. */
@Serializable
enum class WidgetTitleWeight { REGULAR, MEDIUM, BOLD }

/** Space between task rows; [rowPaddingDp] is its vertical padding. */
@Serializable
enum class WidgetRowSpacing {
    ROOMY, NORMAL, TIGHT;

    val rowPaddingDp: Int get() = when (this) {
        ROOMY -> 4
        NORMAL -> 6
        TIGHT -> 2
    }
}

/** The title, line 1 (the task) and line 2 (its due date) each have their own size. */
@Serializable
data class WidgetTextSizes(
    val title: WidgetTextSize = WidgetTextSize.MEDIUM,
    val line1: WidgetTextSize = WidgetTextSize.MEDIUM,
    val line2: WidgetTextSize = WidgetTextSize.MEDIUM,
)

/** How a widget draws, per instance; [DEFAULT] is how widgets looked before these options existed. */
@Serializable
data class WidgetLook(
    val text: WidgetTextSizes = WidgetTextSizes(),
    val titleWeight: WidgetTitleWeight = WidgetTitleWeight.MEDIUM,
    val spacing: WidgetRowSpacing = WidgetRowSpacing.ROOMY,
    val dividers: Boolean = false,
    val projectColors: Boolean = false,
    val projectNames: Boolean = false,
    val showCount: Boolean = false,
) {
    companion object {
        val DEFAULT = WidgetLook()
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
