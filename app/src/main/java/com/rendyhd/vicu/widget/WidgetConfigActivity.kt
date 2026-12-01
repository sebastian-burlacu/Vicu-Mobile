package com.rendyhd.vicu.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.lifecycleScope
import com.rendyhd.vicu.data.local.CustomListStore
import com.rendyhd.vicu.data.local.dao.ProjectDao
import com.rendyhd.vicu.data.local.entity.ProjectEntity
import com.rendyhd.vicu.domain.model.CustomList
import com.rendyhd.vicu.ui.components.shared.SmartListIdentity
import com.rendyhd.vicu.ui.theme.LocalVicuColors
import com.rendyhd.vicu.ui.theme.VicuTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class WidgetConfigActivity : ComponentActivity() {

    private val projectDao: ProjectDao by inject()
    private val customListStore: CustomListStore by inject()

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Default result is CANCELED — back out = no widget placed
        setResult(RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContent {
            VicuTheme {
                ConfigScreen(
                    appWidgetId = appWidgetId,
                    projectDao = projectDao,
                    customListStore = customListStore,
                    onSelect = { config -> saveConfigAndFinish(config) },
                )
            }
        }
    }

    private fun saveConfigAndFinish(config: WidgetConfig) {
        lifecycleScope.launch {
            WidgetConfigStore.saveConfig(this@WidgetConfigActivity, appWidgetId, config)
            val glanceId = GlanceAppWidgetManager(this@WidgetConfigActivity).getGlanceIdBy(appWidgetId)
            updateAppWidgetState(this@WidgetConfigActivity, TaskWidgetStateDefinition, glanceId) { prefs ->
                val state = TaskWidgetStateDefinition.parseState(prefs).withConfig(config)
                prefs.toMutablePreferences().apply {
                    this[TaskWidgetStateDefinition.KEY_STATE] = TaskWidgetStateDefinition.encodeState(state)
                }
            }
            TaskListWidget().update(this@WidgetConfigActivity, glanceId)
            WidgetUpdateScheduler.enqueueImmediateUpdate(this@WidgetConfigActivity, appWidgetId)
            WidgetUpdateScheduler.schedulePeriodicRefresh(this@WidgetConfigActivity)

            val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            setResult(RESULT_OK, resultValue)
            finish()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfigScreen(
    appWidgetId: Int,
    projectDao: ProjectDao,
    customListStore: CustomListStore,
    onSelect: (WidgetConfig) -> Unit,
) {
    val context = LocalContext.current
    val identity = LocalVicuColors.current.identity
    var projects by remember { mutableStateOf<List<ProjectEntity>>(emptyList()) }
    var customLists by remember { mutableStateOf<List<CustomList>>(emptyList()) }
    var selectedConfig by remember { mutableStateOf(WidgetConfig()) }
    var configLoaded by remember { mutableStateOf(false) }
    var cached by remember { mutableStateOf<TaskWidgetState?>(null) }
    var schemes by remember { mutableStateOf<WidgetSchemes?>(null) }
    val dark = isSystemInDarkTheme()

    LaunchedEffect(appWidgetId) {
        selectedConfig = WidgetConfigStore.getConfig(context, appWidgetId) ?: WidgetConfig()
        configLoaded = true
        projects = projectDao.getAllSync().filter { it.parentProjectId == 0L }
        customLists = customListStore.getAll().first()
        // The rows the widget already has, so the preview shows real tasks where they exist.
        runCatching {
            val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
            TaskWidgetStateDefinition.parseState(getAppWidgetState(context, TaskWidgetStateDefinition, glanceId))
        }.onSuccess { cached = it }
        // The colours the widget will actually be drawn with, including the device-colours setting.
        runCatching { schemes = loadWidgetSchemes(context) }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(title = { Text("Configure Widget") })
                // Pinned, so every option below shows its effect without leaving to look at the widget.
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    WidgetPreview(
                        config = selectedConfig,
                        cached = cached,
                        scheme = schemes?.let { if (dark) it.dark else it.light } ?: MaterialTheme.colorScheme,
                        dark = dark,
                    )
                }
            }
        },
        bottomBar = {
            Button(
                onClick = { onSelect(selectedConfig) },
                enabled = configLoaded,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
                Text("Save widget")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SectionLabel("Appearance")
            SwitchRow(
                label = "Transparent background",
                checked = selectedConfig.transparentBackground,
                onChange = {
                    selectedConfig = selectedConfig.copy(transparentBackground = it)
                },
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SectionLabel("Text")
            PointStepper(
                label = "Title",
                value = selectedConfig.look.titlePoints,
                onValue = {
                    selectedConfig =
                        selectedConfig.copy(look = selectedConfig.look.copy(titlePoints = WidgetLook.points(it)))
                },
            )
            PointStepper(
                label = "Task text",
                value = selectedConfig.look.taskPoints,
                onValue = {
                    selectedConfig =
                        selectedConfig.copy(look = selectedConfig.look.copy(taskPoints = WidgetLook.points(it)))
                },
            )
            PointStepper(
                label = "Date and project text",
                value = selectedConfig.look.detailsPoints,
                onValue = {
                    selectedConfig =
                        selectedConfig.copy(look = selectedConfig.look.copy(detailsPoints = WidgetLook.points(it)))
                },
            )
            ChipChoice(
                label = "Title style",
                options = listOf(
                    WidgetTitleWeight.REGULAR to "Regular",
                    WidgetTitleWeight.MEDIUM to "Medium",
                    WidgetTitleWeight.BOLD to "Bold",
                ),
                selected = selectedConfig.look.titleWeight,
                onSelect = { selectedConfig = selectedConfig.copy(look = selectedConfig.look.copy(titleWeight = it)) },
                // Each chip spells its own word at that weight, so the choice shows what it means.
                labelWeight = {
                    when (it) {
                        WidgetTitleWeight.REGULAR -> FontWeight.Normal
                        WidgetTitleWeight.MEDIUM -> FontWeight.Medium
                        WidgetTitleWeight.BOLD -> FontWeight.Bold
                    }
                },
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            SectionLabel("Rows")
            PointStepper(
                label = "Space around each task (dp)",
                value = selectedConfig.look.rowPaddingDp,
                range = WidgetLook.MIN_ROW_PADDING..WidgetLook.MAX_ROW_PADDING,
                onValue = {
                    selectedConfig = selectedConfig.copy(look = selectedConfig.look.copy(rowPaddingDp = WidgetLook.rowPadding(it)))
                },
            )
            ChipChoice(
                label = "Tick mark",
                options = listOf(
                    WidgetTickShape.CIRCLE to "Circle",
                    WidgetTickShape.CHECKBOX to "Checkbox",
                ),
                selected = selectedConfig.look.tickShape,
                onSelect = { selectedConfig = selectedConfig.copy(look = selectedConfig.look.copy(tickShape = it)) },
            )
            SwitchRow(
                label = "Line between tasks",
                checked = selectedConfig.look.dividers,
                onChange = { selectedConfig = selectedConfig.copy(look = selectedConfig.look.copy(dividers = it)) },
            )
            SwitchRow(
                label = "Project colour bar",
                checked = selectedConfig.look.projectColors,
                onChange = { selectedConfig = selectedConfig.copy(look = selectedConfig.look.copy(projectColors = it)) },
            )
            SwitchRow(
                label = "Project name",
                checked = selectedConfig.look.projectNames,
                onChange = { selectedConfig = selectedConfig.copy(look = selectedConfig.look.copy(projectNames = it)) },
            )
            SwitchRow(
                label = "Task count in the title",
                checked = selectedConfig.look.showCount,
                onChange = { selectedConfig = selectedConfig.copy(look = selectedConfig.look.copy(showCount = it)) },
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionLabel("Smart Lists")
            ConfigOption(
                icon = SmartListIdentity.TODAY.icon,
                iconTint = SmartListIdentity.TODAY.color(identity),
                label = "Today",
                selected = selectedConfig.viewType == WidgetViewType.TODAY,
                onClick = {
                    selectedConfig = selectedConfig.copy(viewType = WidgetViewType.TODAY, viewId = "", viewName = "Today")
                },
            )
            ConfigOption(
                icon = SmartListIdentity.INBOX.icon,
                iconTint = SmartListIdentity.INBOX.color(identity),
                label = "Inbox",
                selected = selectedConfig.viewType == WidgetViewType.INBOX,
                onClick = {
                    selectedConfig = selectedConfig.copy(viewType = WidgetViewType.INBOX, viewId = "", viewName = "Inbox")
                },
            )
            ConfigOption(
                icon = SmartListIdentity.UPCOMING.icon,
                iconTint = SmartListIdentity.UPCOMING.color(identity),
                label = "Upcoming",
                selected = selectedConfig.viewType == WidgetViewType.UPCOMING,
                onClick = {
                    selectedConfig = selectedConfig.copy(viewType = WidgetViewType.UPCOMING, viewId = "", viewName = "Upcoming")
                },
            )
            ConfigOption(
                icon = SmartListIdentity.ANYTIME.icon,
                iconTint = SmartListIdentity.ANYTIME.color(identity),
                label = "Anytime",
                selected = selectedConfig.viewType == WidgetViewType.ANYTIME,
                onClick = {
                    selectedConfig = selectedConfig.copy(viewType = WidgetViewType.ANYTIME, viewId = "", viewName = "Anytime")
                },
            )

            if (projects.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                SectionLabel("Projects")
                projects.forEach { project ->
                    ConfigOption(
                        icon = Icons.Outlined.Folder,
                        label = project.title,
                        selected = selectedConfig.viewType == WidgetViewType.PROJECT &&
                            selectedConfig.viewId == project.id.toString(),
                        onClick = {
                            selectedConfig = selectedConfig.copy(
                                viewType = WidgetViewType.PROJECT,
                                viewId = project.id.toString(),
                                viewName = project.title,
                            )
                        },
                    )
                }
            }

            if (customLists.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                SectionLabel("Custom Lists")
                customLists.forEach { list ->
                    ConfigOption(
                        icon = Icons.AutoMirrored.Outlined.List,
                        label = list.name,
                        selected = selectedConfig.viewType == WidgetViewType.CUSTOM_LIST &&
                            selectedConfig.viewId == list.id,
                        onClick = {
                            selectedConfig = selectedConfig.copy(
                                viewType = WidgetViewType.CUSTOM_LIST,
                                viewId = list.id,
                                viewName = list.name,
                            )
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** A name and the choices it has, each labelled with what it means. */
@Composable
private fun <T> ChipChoice(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    labelWeight: (T) -> FontWeight = { FontWeight.Normal },
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        Row(modifier = Modifier.padding(top = 4.dp)) {
            options.forEach { (value, name) ->
                FilterChip(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    label = {
                        Text(name, fontWeight = labelWeight(value), fontSize = 15.sp)
                    },
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
        }
    }
}

/**
 * A point size, set the way a document editor does it: drag it, or step it one point at a time.
 * [range] defaults to text points; the row-spacing control reuses it for dp.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PointStepper(
    label: String,
    value: Int,
    onValue: (Int) -> Unit,
    range: IntRange = WidgetLook.MIN_POINTS..WidgetLook.MAX_POINTS,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$value",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            StepperButton(symbol = "−", enabled = value > range.first) { onValue(value - 1) }
            StepperButton(symbol = "+", enabled = value < range.last) { onValue(value + 1) }
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValue(it.toInt()) },
            // The default thumb is a pill as tall as the whole row and dwarfs the label beside it.
            modifier = Modifier.height(24.dp),
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = range.last - range.first - 1,
            thumb = {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            },
        )
    }
}

/** A small square step button: no circle sticking above or below the label row. */
@Composable
private fun StepperButton(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (enabled) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ConfigOption(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        RadioButton(selected = selected, onClick = onClick)
    }
}
