package com.rendyhd.vicu.ui

import com.rendyhd.vicu.domain.model.SharedContent
import com.rendyhd.vicu.ui.navigation.AppLink
import com.rendyhd.vicu.ui.navigation.ViewTarget
import com.rendyhd.vicu.voice.TaskDefaults
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Dictation asked for from outside the UI: [brainDump] forces the sheet open as a brain dump (the
 * Android widget's sparkle), [defaults] names the list the words go to (Inbox for the launcher
 * shortcut, the widget's own view for the sparkle).
 */
data class DictationRequest(
    val brainDump: Boolean = false,
    val defaults: TaskDefaults = TaskDefaults(listName = "Inbox"),
)

/**
 * What the platform asks the UI to show: a task, a view, the task entry sheet, dictation or shared content.
 * [VicuApp] reads these and clears each one when it has acted on it. On Android the activity holds
 * its own copies; iOS keeps one of these for the whole process, so a notification or a link that
 * arrives before the UI exists is still shown.
 */
class AppInputs {
    val initialTaskId = MutableStateFlow<Long?>(null)
    val showTaskEntry = MutableStateFlow(false)
    val showTaskEntryProjectId = MutableStateFlow<Long?>(null)
    val navigateToView = MutableStateFlow<ViewTarget?>(null)
    val sharedContent = MutableStateFlow<SharedContent?>(null)
    /** Dictation asked for from outside the UI, with its context; null when nothing waits. */
    val dictationRequest = MutableStateFlow<DictationRequest?>(null)

    fun open(link: AppLink) {
        when (link) {
            is AppLink.OpenTask -> initialTaskId.value = link.taskId
            is AppLink.OpenView -> navigateToView.value = link.target
            is AppLink.AddTask -> {
                showTaskEntryProjectId.value = link.projectId
                showTaskEntry.value = true
            }
            AppLink.Dictate -> dictationRequest.value = DictationRequest()
        }
    }

    fun share(content: SharedContent) {
        sharedContent.value = content
    }
}
