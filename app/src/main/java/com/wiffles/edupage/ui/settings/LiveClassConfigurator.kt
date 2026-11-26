package com.wiffles.edupage.ui.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.wiffles.edupage.R
import com.wiffles.edupage.data.AppPreferences
import com.wiffles.edupage.data.LiveClassField
import com.wiffles.edupage.notification.ClassLiveController
import com.wiffles.edupage.ui.core.cards.IconToggleItem
import com.wiffles.edupage.ui.core.containers.RoundedCardContainer
import com.wiffles.edupage.ui.core.containers.SectionLabel
import com.wiffles.edupage.ui.core.sheets.AppBottomSheet
import com.wiffles.edupage.ui.util.rememberAppHaptics
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.sign

@HiltViewModel
class LiveClassConfigViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appPreferences: AppPreferences,
) : ViewModel() {

    private val _fields = MutableStateFlow(appPreferences.liveClassFieldOrder)
    val fields: StateFlow<List<LiveClassField>> = _fields.asStateFlow()

    private val _visibility = MutableStateFlow(visibility())
    val visibility: StateFlow<Map<LiveClassField, Boolean>> = _visibility.asStateFlow()

    private val _shortSubject = MutableStateFlow(appPreferences.liveClassShortSubject)
    val shortSubject: StateFlow<Boolean> = _shortSubject.asStateFlow()

    fun move(fromIndex: Int, toIndex: Int) {
        val current = _fields.value
        if (fromIndex !in current.indices ||
            toIndex !in current.indices ||
            fromIndex == toIndex
        ) {
            return
        }
        val updated = current.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
        appPreferences.liveClassFieldOrder = updated
        _fields.value = updated
    }

    fun setVisible(field: LiveClassField, visible: Boolean) {
        when (field) {
            LiveClassField.SUBJECT -> appPreferences.liveClassShowSubject = visible
            LiveClassField.ROOM -> appPreferences.liveClassShowRoom = visible
            LiveClassField.TEACHER -> appPreferences.liveClassShowTeacher = visible
            LiveClassField.PROGRESS -> appPreferences.liveClassShowProgress = visible
            LiveClassField.NEXT -> appPreferences.liveClassShowNext = visible
        }
        _visibility.value = _visibility.value + (field to visible)
    }

    fun setShortSubject(value: Boolean) {
        appPreferences.liveClassShortSubject = value
        _shortSubject.value = value
    }

    /** Posts a sample card with the current configuration. Returns false if blocked. */
    fun sendTestNotification(): Boolean = ClassLiveController.showTest(context)

    private fun visibility(): Map<LiveClassField, Boolean> = mapOf(
        LiveClassField.SUBJECT to appPreferences.liveClassShowSubject,
        LiveClassField.ROOM to appPreferences.liveClassShowRoom,
        LiveClassField.TEACHER to appPreferences.liveClassShowTeacher,
        LiveClassField.PROGRESS to appPreferences.liveClassShowProgress,
        LiveClassField.NEXT to appPreferences.liveClassShowNext,
    )
}

private val ConfigRowHeight = 64.dp
private val ConfigRowSpacing = 4.dp

/**
 * Reorderable, segmented editor for the live-class notification. Every row is a field that
 * can be dragged by long-pressing it or switched off to hide it from the notification.
 */
@Composable
fun LiveClassConfigurator(
    viewModel: LiveClassConfigViewModel = hiltViewModel(),
    showSectionLabel: Boolean = true,
) {
    val fields by viewModel.fields.collectAsState()
    val visibility by viewModel.visibility.collectAsState()
    val shortSubject by viewModel.shortSubject.collectAsState()

    Column(modifier = Modifier.fillMaxWidth()) {
        if (showSectionLabel) {
            SectionLabel(text = stringResource(R.string.settings_live_class_configurator_title))
        }

        RoundedCardContainer {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_live_class_configurator_desc),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 6.dp),
                )
                DraggableFieldList(
                    fields = fields,
                    visibility = visibility,
                    onMove = viewModel::move,
                    onToggle = viewModel::setVisible,
                )
            }
            IconToggleItem(
                icon = Icons.Rounded.Grade,
                title = stringResource(R.string.settings_live_class_short_subject),
                description = stringResource(R.string.settings_live_class_short_subject_desc),
                checked = shortSubject,
                onCheckedChange = viewModel::setShortSubject,
            )
        }
    }
}

/**
 * Bottom sheet that hosts the live-class configurator and a button posting a sample card with
 * the current settings, so the user can preview the notification without waiting for a lesson.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveClassConfiguratorSheet(
    onDismiss: () -> Unit,
    viewModel: LiveClassConfigViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            if (!viewModel.sendTestNotification()) showBlockedToast(context)
        } else {
            showBlockedToast(context)
        }
    }

    fun sendTest() {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (!viewModel.sendTestNotification()) {
            showBlockedToast(context)
        }
    }

    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.settings_live_class_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.settings_live_class_sheet_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LiveClassConfigurator(viewModel = viewModel, showSectionLabel = false)
            FilledTonalButton(
                onClick = { sendTest() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Icon(Icons.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.settings_live_class_test))
            }
        }
    }
}

private fun showBlockedToast(context: Context) {
    Toast.makeText(context, R.string.settings_live_class_test_blocked, Toast.LENGTH_LONG).show()
}

@Composable
private fun DraggableFieldList(
    fields: List<LiveClassField>,
    visibility: Map<LiveClassField, Boolean>,
    onMove: (Int, Int) -> Unit,
    onToggle: (LiveClassField, Boolean) -> Unit,
) {
    val haptics = rememberAppHaptics()
    var workingFields by remember { mutableStateOf(fields) }
    LaunchedEffect(fields) { workingFields = fields }
    val stepPx = with(LocalDensity.current) { (ConfigRowHeight + ConfigRowSpacing).toPx() }
    var draggingField by remember { mutableStateOf<LiveClassField?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    Column(verticalArrangement = Arrangement.spacedBy(ConfigRowSpacing)) {
        workingFields.forEach { field ->
            val visible = visibility[field] ?: true
            val dragging = draggingField == field
            val label = stringResource(field.labelRes())
            val reorderLabel = stringResource(R.string.settings_live_class_field_reorder, label)

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (dragging) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ConfigRowHeight)
                    .zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (dragging) dragOffset else 0f
                        val scale = if (dragging) 1.03f else 1f
                        scaleX = scale
                        scaleY = scale
                        shadowElevation = if (dragging) 12.dp.toPx() else 0f
                    }
                    .pointerInput(field) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                haptics.virtualKey()
                                draggingField = field
                                dragOffset = 0f
                            },
                            onDrag = { change, delta ->
                                change.consume()
                                val ordered = workingFields
                                val index = ordered.indexOf(field)
                                if (index >= 0) {
                                    dragOffset += delta.y
                                    val steps = (dragOffset / stepPx).toInt()
                                    if (steps != 0) {
                                        val target = (index + steps)
                                            .coerceIn(0, ordered.lastIndex)
                                        if (target != index) {
                                            workingFields = ordered.toMutableList().apply {
                                                add(target, removeAt(index))
                                            }
                                            onMove(index, target)
                                            dragOffset -= (target - index) * stepPx
                                        } else {
                                            dragOffset = steps.sign * stepPx
                                        }
                                    }
                                }
                            },
                            onDragEnd = {
                                draggingField = null
                                dragOffset = 0f
                            },
                            onDragCancel = {
                                draggingField = null
                                dragOffset = 0f
                            },
                        )
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = reorderLabel,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    Icon(
                        imageVector = field.icon(),
                        contentDescription = null,
                        tint = if (visible) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (visible) FontWeight.Medium else FontWeight.Normal,
                            color = if (visible) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!visible) {
                            Text(
                                text = stringResource(R.string.settings_live_class_field_hidden),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = visible,
                        onCheckedChange = { onToggle(field, it) },
                    )
                }
            }
        }
    }
}

private fun LiveClassField.labelRes(): Int = when (this) {
    LiveClassField.SUBJECT -> R.string.settings_live_class_field_subject
    LiveClassField.ROOM -> R.string.settings_live_class_field_room
    LiveClassField.TEACHER -> R.string.settings_live_class_field_teacher
    LiveClassField.PROGRESS -> R.string.settings_live_class_field_progress
    LiveClassField.NEXT -> R.string.settings_live_class_field_next
}

private fun LiveClassField.icon(): androidx.compose.ui.graphics.vector.ImageVector = when (this) {
    LiveClassField.SUBJECT -> Icons.Rounded.Grade
    LiveClassField.ROOM -> Icons.Rounded.Home
    LiveClassField.TEACHER -> Icons.Rounded.Person
    LiveClassField.PROGRESS -> Icons.Filled.Timer
    LiveClassField.NEXT -> Icons.AutoMirrored.Rounded.ArrowForward
}