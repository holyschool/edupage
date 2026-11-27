package com.wiffles.edupage.ui.messages

import android.content.ContentResolver
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import com.edupage.api.model.EduCloudFile
import com.edupage.api.model.people.EduAccount
import com.edupage.api.model.people.EduStudent
import com.wiffles.edupage.R
import com.wiffles.edupage.ui.core.buttons.ExpressiveToggleButtonGroup
import com.wiffles.edupage.ui.core.buttons.ExpressiveToggleOption
import com.wiffles.edupage.ui.core.buttons.buttonGroupShape
import com.wiffles.edupage.ui.core.cards.PastelIcon
import com.wiffles.edupage.ui.core.feedback.ExpressiveLoadingIndicator
import com.wiffles.edupage.ui.theme.PillShape
import com.wiffles.edupage.ui.theme.expressiveShapeFor
import com.wiffles.edupage.ui.util.rememberAppHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.text.Normalizer

/**
 * Full-screen composer for messages and polls, rebuilt around the Essentials' expressive
 * language: a tonal floating header, 28dp grouped cards, an icon+label mode switch and a
 * floating toolbar action bar instead of a full-width slab.
 */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun ComposeScreen(
    recipientsState: RecipientsState,
    batchGroupsState: BatchGroupsState,
    isSending: Boolean,
    sendError: String?,
    onDismiss: () -> Unit,
    onSend: (List<EduAccount>, String, Boolean, List<EduCloudFile>, Boolean) -> Unit,
    onPollSend: (List<EduAccount>, String, List<String>, Boolean, Boolean, Boolean) -> Unit,
    onBatchSend: (List<String>, String, Boolean, List<EduCloudFile>) -> Unit,
    viewModel: MessagesViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val contentResolver = context.contentResolver
    val haptics = rememberAppHaptics()
    val scope = rememberCoroutineScope()
    val draftStore = remember(context) { MessageDraftStore(context) }
    // Signature is configured in Settings and injected into the body the way a mail client does.
    val signature = viewModel.messageSignature.trim()

    var mode by remember { mutableStateOf(ComposeMode.MESSAGE) }
    val isPollMode = mode == ComposeMode.POLL
    val isBatchMode = mode == ComposeMode.BATCH
    var isImportant by remember { mutableStateOf(draftStore.isImportant) }
    // Opt-in: EduPage's `Student` recipient includes the student's parents; the default is
    // student-only. Reset per message so parents are never included by accident.
    var includeParents by remember { mutableStateOf(false) }
    var bodyText by remember {
        mutableStateOf(TextFieldValue(appendSignature(draftStore.body, signature)))
    }
    var searchQuery by remember { mutableStateOf("") }
    var isUploading by remember { mutableStateOf(false) }
    val selectedRecipients = remember { mutableStateListOf<EduAccount>() }
    val selectedBatches = remember { mutableStateListOf<BatchGroup>() }
    var showBatchPicker by remember { mutableStateOf(false) }
    var showBatchConfirm by remember { mutableStateOf(false) }
    val attachments = remember { mutableStateListOf<PendingAttachment>() }
    val pollAnswers = remember { mutableStateListOf("", "") }
    var pollQuestion by remember { mutableStateOf("") }
    var pollAnonymous by remember { mutableStateOf(false) }
    var pollSingleChoice by remember { mutableStateOf(false) }

    // Persist the draft while typing. The composer is a dialog backed by remember state, so
    // closing it used to lose everything; a short debounce keeps disk writes off every keystroke.
    LaunchedEffect(bodyText.text, isImportant, isPollMode) {
        if (isPollMode) return@LaunchedEffect
        delay(500)
        draftStore.body = bodyText.text
        draftStore.isImportant = isImportant
    }

    // Group lists are only fetched when the batch composer is actually opened.
    LaunchedEffect(mode) {
        if (mode == ComposeMode.BATCH) viewModel.loadBatchGroups()
    }

    val suggestions = remember(recipientsState, searchQuery) {
        derivedStateOf {
            val all = (recipientsState as? RecipientsState.Ready)?.recipients ?: emptyList()
            val query = searchQuery.trim()
            if (query.isEmpty()) {
                emptyList()
            } else {
                val selectedKeys = selectedRecipients.mapTo(mutableSetOf()) { it.getId() }
                all.asSequence()
                    .filter {
                        it.getId() !in selectedKeys &&
                            it.name?.contains(query, ignoreCase = true) == true
                    }
                    .sortedWith(
                        compareBy<EduAccount>(
                            { it.name?.startsWith(query, ignoreCase = true) != true },
                            { it.name?.lowercase() ?: "" },
                        )
                    )
                    .take(8)
                    .toList()
            }
        }
    }.value

    fun addRecipient(recipient: EduAccount) {
        haptics.virtualKey()
        if (selectedRecipients.none { it.getId() == recipient.getId() }) {
            selectedRecipients.add(recipient)
        }
        searchQuery = ""
    }

    fun removeRecipient(recipient: EduAccount) {
        haptics.virtualKey()
        selectedRecipients.removeAll { it.getId() == recipient.getId() }
    }

    val attachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                scope.launch {
                    isUploading = true
                    try {
                        val file = uriToFile(context, contentResolver, uri)
                        if (file != null) {
                            val uploaded = viewModel.uploadFile(file)
                            attachments.add(
                                PendingAttachment(cloudFile = uploaded, localFile = file),
                            )
                        }
                    } catch (_: Exception) {
                    } finally {
                        isUploading = false
                    }
                }
            }
        },
    )

    fun pickAttachment() {
        haptics.virtualKey()
        attachmentLauncher.launch(arrayOf("*/*"))
    }

    val hasRecipients = if (isBatchMode) selectedBatches.isNotEmpty() else selectedRecipients.isNotEmpty()
    val canSend = hasRecipients && !isSending && if (isPollMode) {
        pollQuestion.isNotBlank() && pollAnswers.any { it.isNotBlank() }
    } else {
        bodyText.text.isNotBlank()
    }

    /** Clear everything that must not survive a successful send. */
    fun resetAfterSend() {
        // A draft that actually left the device should not come back the next time.
        draftStore.clear()
        bodyText = TextFieldValue("")
        isImportant = false
        includeParents = false
        selectedBatches.clear()
    }

    fun doSend() {
        if (!canSend) return
        // Batch sends always pass through the recipient confirmation sheet first.
        if (isBatchMode) {
            showBatchConfirm = true
            return
        }
        if (isPollMode) {
            onPollSend(
                selectedRecipients.toList(),
                pollQuestion,
                pollAnswers.filter { it.isNotBlank() },
                pollAnonymous,
                pollSingleChoice,
                includeParents,
            )
        } else {
            onSend(
                selectedRecipients.toList(),
                bodyText.text,
                isImportant,
                attachments.map { it.cloudFile },
                includeParents,
            )
        }
        resetAfterSend()
        onDismiss()
    }

    /** Write the draft immediately; the 500 ms debounce may not have fired before a quick close. */
    fun saveDraftNow() {
        if (isPollMode) return
        draftStore.body = bodyText.text
        draftStore.isImportant = isImportant
    }

    Dialog(
        onDismissRequest = { saveDraftNow(); onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.surface,
                topBar = {
                    ComposeTopBar(
                        title = stringResource(
                            when (mode) {
                                ComposeMode.POLL -> R.string.messages_new_poll
                                ComposeMode.BATCH -> R.string.messages_new_batch
                                ComposeMode.MESSAGE -> R.string.messages_new_message
                            },
                        ),
                        subtitle = when {
                            isBatchMode -> if (selectedBatches.isEmpty()) {
                                stringResource(R.string.messages_recipient_hint)
                            } else {
                                stringResource(R.string.batch_selected_count, selectedBatches.size)
                            }
                            selectedRecipients.isEmpty() -> {
                                stringResource(R.string.messages_recipient_hint)
                            }
                            else -> stringResource(
                                R.string.messages_recipients_selected,
                                selectedRecipients.size,
                            )
                        },
                        onDismiss = { haptics.virtualKey(); saveDraftNow(); onDismiss() },
                    )
                },
                bottomBar = {
                    ComposeActionBar(
                        canSend = canSend,
                        isSending = isSending,
                        showImportant = !isPollMode,
                        isImportant = isImportant,
                        showParentsToggle = if (isBatchMode) {
                            selectedBatches.any { it.hasParentsVariant }
                        } else {
                            selectedRecipients.any { it is EduStudent }
                        },
                        includeParents = includeParents,
                        onAttach = ::pickAttachment,
                        onToggleImportant = { haptics.virtualKey(); isImportant = !isImportant },
                        onToggleParents = { haptics.virtualKey(); includeParents = !includeParents },
                        onSend = { haptics.click(); doSend() },
                    )
                },
            ) { paddingValues ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "mode") {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(PillShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .padding(6.dp),
                            ) {
                                ExpressiveToggleButtonGroup(
                                    options = listOf(
                                        ExpressiveToggleOption(
                                            value = ComposeMode.MESSAGE,
                                            icon = Icons.Filled.Email,
                                            contentDescription = stringResource(R.string.messages_type_message),
                                            label = stringResource(R.string.messages_type_message),
                                        ),
                                        ExpressiveToggleOption(
                                            value = ComposeMode.POLL,
                                            icon = Icons.Filled.HowToReg,
                                            contentDescription = stringResource(R.string.messages_poll),
                                            label = stringResource(R.string.messages_poll),
                                        ),
                                        ExpressiveToggleOption(
                                            value = ComposeMode.BATCH,
                                            icon = Icons.Filled.Groups,
                                            contentDescription = stringResource(R.string.messages_type_batch),
                                            label = stringResource(R.string.messages_type_batch),
                                        ),
                                    ),
                                    selected = mode,
                                    onSelect = { selectedMode ->
                                        haptics.virtualKey()
                                        mode = selectedMode
                                    },
                                )
                            }
                        }
                    }

                    item(key = "compose") {
                        ComposeGroup {
                            if (isBatchMode) {
                                BatchRecipientsSegment(
                                    selected = selectedBatches,
                                    state = batchGroupsState,
                                    onOpenPicker = {
                                        haptics.virtualKey()
                                        showBatchPicker = true
                                    },
                                    onRemove = { group ->
                                        haptics.virtualKey()
                                        selectedBatches.removeAll { it.id == group.id }
                                    },
                                    onRetry = { viewModel.loadBatchGroups() },
                                )
                            } else {
                                RecipientsSegment(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    recipientsState = recipientsState,
                                    suggestions = suggestions,
                                    selectedRecipients = selectedRecipients,
                                    onAddRecipient = ::addRecipient,
                                    onRemoveRecipient = ::removeRecipient,
                                )
                            }
                            SegmentDivider()
                            if (isPollMode) {
                                PollSegment(
                                    question = pollQuestion,
                                    onQuestionChange = { pollQuestion = it },
                                    answers = pollAnswers,
                                    onAnswerChange = { index, value -> pollAnswers[index] = value },
                                    onAddAnswer = { haptics.virtualKey(); pollAnswers.add("") },
                                    onRemoveAnswer = { index -> pollAnswers.removeAt(index) },
                                    anonymous = pollAnonymous,
                                    onAnonymousChange = { haptics.virtualKey(); pollAnonymous = !pollAnonymous },
                                    singleChoice = pollSingleChoice,
                                    onSingleChoiceChange = { haptics.virtualKey(); pollSingleChoice = !pollSingleChoice },
                                )
                            } else {
                                MessageSegment(
                                    value = bodyText,
                                    onValueChange = { bodyText = it },
                                )
                            }
                            SegmentDivider()
                            AttachmentsSegment(
                                attachments = attachments,
                                isUploading = isUploading,
                                onPickAttachment = ::pickAttachment,
                                onRemoveAttachment = { index -> attachments.removeAt(index) },
                            )
                        }
                    }

                    if (sendError != null) {
                        item(key = "error") {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = sendError,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBatchPicker) {
        BatchGroupPickerSheet(
            state = batchGroupsState,
            selectedIds = selectedBatches.map { it.id }.toSet(),
            onToggle = { group ->
                haptics.virtualKey()
                if (selectedBatches.any { it.id == group.id }) {
                    selectedBatches.removeAll { it.id == group.id }
                } else {
                    selectedBatches.add(group)
                }
            },
            onClear = {
                haptics.virtualKey()
                selectedBatches.clear()
            },
            onDismiss = { showBatchPicker = false },
            onRetry = { viewModel.loadBatchGroups() },
        )
    }

    if (showBatchConfirm) {
        BatchConfirmSheet(
            groups = selectedBatches.toList(),
            includeParents = includeParents,
            isSending = isSending,
            onDismiss = { showBatchConfirm = false },
            onConfirm = {
                haptics.click()
                onBatchSend(
                    selectedBatches.map { it.tokenFor(includeParents) },
                    bodyText.text,
                    isImportant,
                    attachments.map { it.cloudFile },
                )
                showBatchConfirm = false
                resetAfterSend()
                onDismiss()
            },
        )
    }
}

/** Composer modes: a plain message, a poll, or a message aimed at whole EduPage groups. */
private enum class ComposeMode { MESSAGE, POLL, BATCH }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComposeTopBar(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
) {
    TopAppBar(
        modifier = Modifier.padding(horizontal = 8.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        navigationIcon = {
            IconButton(
                onClick = onDismiss,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.action_close),
                )
            }
        },
        actions = {},
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ComposeActionBar(
    canSend: Boolean,
    isSending: Boolean,
    showImportant: Boolean,
    isImportant: Boolean,
    showParentsToggle: Boolean,
    includeParents: Boolean,
    onAttach: () -> Unit,
    onToggleImportant: () -> Unit,
    onToggleParents: () -> Unit,
    onSend: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        // A plain Surface pill instead of FloatingToolbar: the M3 toolbar with a FAB measures
        // its content intrinsically and crashes when the parent hands it a fixed width.
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shadowElevation = 3.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onAttach,
                    modifier = Modifier.size(48.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Icon(
                        Icons.Filled.AttachFile,
                        contentDescription = stringResource(R.string.messages_attachment_pick),
                    )
                }
                if (showImportant) {
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = onToggleImportant,
                        modifier = Modifier.size(48.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (isImportant) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            contentColor = if (isImportant) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                        ),
                    ) {
                        Icon(
                            Icons.Filled.PriorityHigh,
                            contentDescription = stringResource(R.string.messages_important),
                        )
                    }
                }
                if (showParentsToggle) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        onClick = onToggleParents,
                        shape = RoundedCornerShape(50),
                        color = if (includeParents) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        contentColor = if (includeParents) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Filled.Person,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.messages_send_to_parents),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                FilledTonalIconButton(
                    onClick = { if (canSend && !isSending) onSend() },
                    modifier = Modifier.size(48.dp),
                    enabled = !isSending,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (canSend) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        contentColor = if (canSend) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    ),
                ) {
                    if (isSending) {
                        ExpressiveLoadingIndicator(
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            indicatorSize = 20.dp,
                        )
                    } else {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.messages_send),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposeGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(content = content)
    }
}

/** One aligned section inside a [ComposeGroup], separated by [SegmentDivider]. */
@Composable
private fun ComposeSegment(
    title: String? = null,
    trailing: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (title != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                trailing()
            }
        }
        content()
    }
}

@Composable
private fun SegmentDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BatchRecipientsSegment(
    selected: List<BatchGroup>,
    state: BatchGroupsState,
    onOpenPicker: () -> Unit,
    onRemove: (BatchGroup) -> Unit,
    onRetry: () -> Unit,
) {
    ComposeSegment {
        if (selected.isEmpty()) {
            Text(
                text = stringResource(R.string.batch_no_groups_selected),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                selected.forEach { group ->
                    InputChip(
                        selected = true,
                        onClick = { onRemove(group) },
                        label = {
                            Text(
                                text = group.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        avatar = {
                            Icon(
                                Icons.Filled.Groups,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        trailingIcon = {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.action_close),
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FilledTonalButton(onClick = onOpenPicker, shape = PillShape) {
                Icon(
                    Icons.Filled.Groups,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.batch_pick_groups))
            }
            when (state) {
                BatchGroupsState.Loading -> ExpressiveLoadingIndicator(indicatorSize = 18.dp)
                is BatchGroupsState.Error -> Text(
                    text = state.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                else -> Unit
            }
        }
        if (state is BatchGroupsState.Error) {
            TextButton(onClick = onRetry, shape = PillShape) {
                Text(stringResource(R.string.batch_retry))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BatchGroupPickerSheet(
    state: BatchGroupsState,
    selectedIds: Set<String>,
    onToggle: (BatchGroup) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                PastelIcon(
                    icon = Icons.Filled.Groups,
                    key = "batch-picker",
                    containerSize = 48.dp,
                    iconSize = 24.dp,
                    shape = expressiveShapeFor(2),
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.batch_groups_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.batch_groups_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                placeholder = { Text(stringResource(R.string.batch_search_hint)) },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.action_close),
                            )
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceBright,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceBright,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                ),
            )

            Spacer(Modifier.height(10.dp))

            when (state) {
                BatchGroupsState.Idle, BatchGroupsState.Loading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveLoadingIndicator(indicatorSize = 24.dp)
                }

                is BatchGroupsState.Error -> Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = onRetry, shape = PillShape) {
                        Text(stringResource(R.string.batch_retry))
                    }
                }

                is BatchGroupsState.Ready -> {
                    val visible = state.groups.filter { group ->
                        query.isBlank() ||
                            group.title.contains(query, ignoreCase = true) ||
                            group.memberNames.any { it.contains(query, ignoreCase = true) }
                    }
                    if (state.groups.isEmpty()) {
                        PickerMessage(stringResource(R.string.batch_no_groups_available))
                    } else if (visible.isEmpty()) {
                        PickerMessage(stringResource(R.string.batch_search_empty))
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 440.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            BatchCategory.entries.forEach { category ->
                                val inCategory = visible.filter { it.category == category }
                                if (inCategory.isNotEmpty()) {
                                    item(key = "header_${category.name}") {
                                        BatchCategoryHeader(
                                            category = category,
                                            count = inCategory.size,
                                            modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                                        )
                                    }
                                    inCategory.forEachIndexed { index, group ->
                                        item(key = group.id) {
                                            BatchGroupRow(
                                                group = group,
                                                selected = group.id in selectedIds,
                                                index = index,
                                                count = inCategory.size,
                                                onToggle = { onToggle(group) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.batch_selected_count, selectedIds.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (selectedIds.isNotEmpty()) {
                    TextButton(onClick = onClear, shape = PillShape) {
                        Text(stringResource(R.string.batch_clear_selection))
                    }
                }
                Button(onClick = onDismiss, shape = PillShape) {
                    Text(stringResource(R.string.batch_done))
                }
            }
        }
    }
}

@Composable
private fun PickerMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 140.dp)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun BatchCategoryHeader(
    category: BatchCategory,
    count: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = when (category) {
                BatchCategory.SCHOOL -> Icons.Filled.School
                BatchCategory.GRADE -> Icons.Filled.Layers
                BatchCategory.CLASS -> Icons.Filled.Groups
            },
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(
                when (category) {
                    BatchCategory.SCHOOL -> R.string.batch_section_school
                    BatchCategory.GRADE -> R.string.batch_section_grades
                    BatchCategory.CLASS -> R.string.batch_section_classes
                },
            ),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BatchGroupRow(
    group: BatchGroup,
    selected: Boolean,
    index: Int,
    count: Int,
    onToggle: () -> Unit,
) {
    val shape = buttonGroupShape(
        index = index,
        count = count,
        outerRadius = 20.dp,
        innerRadius = 8.dp,
    )
    Surface(
        onClick = onToggle,
        shape = shape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceBright
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PastelIcon(
                icon = when {
                    group.id == "school_all" -> Icons.Filled.School
                    group.memberKind == BatchMemberKind.TEACHERS -> Icons.Filled.Groups
                    else -> Icons.Filled.Person
                },
                key = group.id,
                containerSize = 40.dp,
                iconSize = 20.dp,
                shape = expressiveShapeFor(index + categoryShapeOffset(group.category)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.batch_member_count, group.memberCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    if (group.id == "school_all") {
                        Icon(
                            Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else Color.Transparent,
                    )
                    .then(
                        if (selected) {
                            Modifier
                        } else {
                            Modifier.border(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                            )
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

private fun categoryShapeOffset(category: BatchCategory): Int = when (category) {
    BatchCategory.SCHOOL -> 0
    BatchCategory.GRADE -> 4
    BatchCategory.CLASS -> 8
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BatchConfirmSheet(
    groups: List<BatchGroup>,
    includeParents: Boolean,
    isSending: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val targetsEntireSchool = groups.any { it.id == "school_all" }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.batch_confirm_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.batch_confirm_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (targetsEntireSchool) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = stringResource(R.string.batch_school_warning),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.heightIn(max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                groups.forEach { group ->
                    item(key = "group_${group.id}") {
                        Column(modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)) {
                            Text(
                                text = group.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(
                                    R.string.batch_member_count,
                                    group.memberCount,
                                ) + " \u00b7 " + batchAudienceLabel(group, includeParents),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    group.memberNames.forEachIndexed { index, name ->
                        item(key = "${group.id}_$index") {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 12.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onClick = onDismiss, shape = PillShape) {
                    Text(stringResource(R.string.batch_confirm_cancel))
                }
                Button(onClick = onConfirm, enabled = !isSending, shape = PillShape) {
                    Text(stringResource(R.string.batch_confirm_send))
                }
            }
        }
    }
}

@Composable
private fun batchAudienceLabel(group: BatchGroup, includeParents: Boolean): String = when {
    group.id == "school_all" -> stringResource(R.string.batch_audience_everyone)
    group.memberKind == BatchMemberKind.TEACHERS -> stringResource(R.string.batch_audience_teachers)
    !group.hasParentsVariant -> stringResource(R.string.batch_audience_all_students)
    includeParents -> stringResource(R.string.batch_includes_parents)
    else -> stringResource(R.string.batch_students_only)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipientsSegment(
    query: String,
    onQueryChange: (String) -> Unit,
    recipientsState: RecipientsState,
    suggestions: List<EduAccount>,
    selectedRecipients: List<EduAccount>,
    onAddRecipient: (EduAccount) -> Unit,
    onRemoveRecipient: (EduAccount) -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current

    ComposeSegment {
        if (selectedRecipients.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                selectedRecipients.forEach { recipient ->
                    val name = recipient.name ?: return@forEach
                    InputChip(
                        selected = true,
                        onClick = { onRemoveRecipient(recipient) },
                        label = {
                            Text(
                                text = name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        avatar = { RecipientAvatar(name = name) },
                        trailingIcon = {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.action_close),
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.messages_to_hint),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp),
            )
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        suggestions.firstOrNull()?.let(onAddRecipient)
                        keyboard?.hide()
                    },
                ),
                decorationBox = { innerTextField ->
                    Box(modifier = Modifier.padding(vertical = 8.dp)) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.messages_search_recipients),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (recipientsState is RecipientsState.Loading) {
                ExpressiveLoadingIndicator(indicatorSize = 18.dp)
            }
        }

        when (recipientsState) {
            is RecipientsState.Error -> {
                Text(
                    text = recipientsState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            is RecipientsState.Ready -> {
                if (query.isNotBlank() && suggestions.isEmpty()) {
                    Text(
                        text = stringResource(R.string.messages_no_results),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            else -> Unit
        }

        if (suggestions.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    suggestions.forEachIndexed { index, account ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            )
                        }
                        RecipientSuggestionRow(
                            account = account,
                            onClick = { onAddRecipient(account) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecipientAvatar(name: String) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

@Composable
private fun RecipientSuggestionRow(
    account: EduAccount,
    onClick: () -> Unit,
) {
    val name = account.name ?: return
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RecipientAvatar(name = name)
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                Icons.Filled.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun MessageSegment(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
) {
    ComposeSegment(title = stringResource(R.string.messages_type_message)) {
        FormattingBar(value = value, onValueChange = onValueChange)
        TextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(stringResource(R.string.messages_message_body_hint)) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 200.dp),
            minLines = 8,
            maxLines = 16,
            shape = RoundedCornerShape(20.dp),
            colors = flatFieldColors(),
            supportingText = {
                Text(
                    text = value.text.length.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End,
                )
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun flatFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
    errorIndicatorColor = Color.Transparent,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormattingBar(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
) {
    fun applyToggle(transform: (String) -> String?) {
        val range = formattingRange(value) ?: return
        val selected = value.text.substring(range.first, range.last + 1)
        val replacement = transform(selected) ?: return
        val updated = value.text.substring(0, range.first) +
            replacement +
            value.text.substring(range.last + 1)
        // Keep the styled run selected so the user can stack bold + italic.
        val selection = TextRange(range.first, range.first + replacement.length)
        onValueChange(value.copy(text = updated, selection = selection))
    }

    fun applyLineToggle(transform: (String) -> String) {
        val range = lineRange(value) ?: return
        val selected = value.text.substring(range.first, range.last + 1)
        val replacement = transform(selected)
        val updated = value.text.substring(0, range.first) +
            replacement +
            value.text.substring(range.last + 1)
        val selection = TextRange(range.first, range.first + replacement.length)
        onValueChange(value.copy(text = updated, selection = selection))
    }

    // The selection (or the word at the cursor) decides which chips are lit.
    val target = formattingRange(value)
        ?.let { value.text.substring(it.first, it.last + 1) }
        .orEmpty()
    val boldActive = target.isNotEmpty() && isAllBold(target)
    val italicActive = target.isNotEmpty() && isAllItalic(target)
    val strikeActive = target.contains(STRIKE_MARK)
    val underlineActive = target.contains(UNDERLINE_MARK)
    val bulletActive = target.hasLinePrefix(BULLET_PREFIX)
    val quoteActive = target.hasLinePrefix(QUOTE_PREFIX)
    val numberedActive = target.lines()
        .filter { it.isNotBlank() }
        .let { lines -> lines.isNotEmpty() && lines.all { NUMBERED_LINE.matches(it.trimStart()) } }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FormatChip(
            icon = Icons.Filled.FormatBold,
            contentDescription = stringResource(R.string.messages_format_bold),
            active = boldActive,
            onClick = { applyToggle(::toggleBold) },
        )
        FormatChip(
            icon = Icons.Filled.FormatItalic,
            contentDescription = stringResource(R.string.messages_format_italic),
            active = italicActive,
            onClick = { applyToggle(::toggleItalic) },
        )
        FormatChip(
            icon = Icons.Filled.FormatStrikethrough,
            contentDescription = stringResource(R.string.messages_format_strike),
            active = strikeActive,
            onClick = { applyToggle { toggleCombining(it, STRIKE_MARK) } },
        )
        FormatChip(
            icon = Icons.Filled.FormatUnderlined,
            contentDescription = stringResource(R.string.messages_format_underline),
            active = underlineActive,
            onClick = { applyToggle { toggleCombining(it, UNDERLINE_MARK) } },
        )
        FormatChip(
            icon = Icons.Filled.FormatListBulleted,
            contentDescription = stringResource(R.string.messages_format_bullets),
            active = bulletActive,
            onClick = { applyLineToggle(::toggleBulletList) },
        )
        FormatChip(
            icon = Icons.Filled.FormatListNumbered,
            contentDescription = stringResource(R.string.messages_format_numbers),
            active = numberedActive,
            onClick = { applyLineToggle(::toggleNumberedList) },
        )
        FormatChip(
            icon = Icons.Filled.FormatQuote,
            contentDescription = stringResource(R.string.messages_format_quote),
            active = quoteActive,
            onClick = { applyLineToggle(::toggleQuote) },
        )
    }
}

@Composable
private fun FormatChip(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (active) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.size(36.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/*
 * EduPage messages are plain text, so the toolbar simulates rich text with Unicode:
 * Mathematical Sans-Serif glyphs for bold/italic and combining marks for strike/underline.
 * The text stays copy-pasteable, though some fonts may not have the mathematical glyphs.
 */

private const val STRIKE_MARK = '\u0336' // combining long stroke overlay
private const val UNDERLINE_MARK = '\u0332' // combining low line

private const val BULLET_PREFIX = "• "
private const val QUOTE_PREFIX = "▌ "
private val NUMBERED_LINE = Regex("""^\d+\.\s""")

/**
 * Links and e-mail addresses must stay plain. Styling them with Mathematical Alphanumeric glyphs
 * silently breaks EduPage's auto-linking and makes the address impossible to copy or tap, so the
 * formatter skips every match of this pattern.
 */
private val LINK_OR_EMAIL = Regex(
    """(?i)(?:https?://|www\.)\S+|[\w.+-]+@[\w-]+(?:\.[\w-]+)+""",
)

/** The whole line(s) touched by the selection, used by list and quote prefixes. */
private fun lineRange(value: TextFieldValue): IntRange? {
    val text = value.text
    if (text.isEmpty()) return null
    val start = minOf(value.selection.start, value.selection.end).coerceIn(0, text.length)
    val end = maxOf(value.selection.start, value.selection.end).coerceIn(0, text.length)
    val from = text.lastIndexOf('\n', (start - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
    val to = text.indexOf('\n', end).let { if (it < 0) text.length else it }
    if (to <= from) return null
    return from..(to - 1)
}

private fun toggleBulletList(text: String): String = toggleLinePrefix(text, BULLET_PREFIX)

private fun toggleQuote(text: String): String = toggleLinePrefix(text, QUOTE_PREFIX)

private fun toggleLinePrefix(text: String, prefix: String): String {
    val lines = text.split('\n')
    val targets = lines.indices.filter { lines[it].isNotBlank() }
    if (targets.isEmpty()) return text
    val remove = targets.all { lines[it].trimStart().startsWith(prefix) }
    return lines.mapIndexed { index, line ->
        when {
            index !in targets -> line
            remove -> line.trimStart().removePrefix(prefix)
            else -> prefix + line.trimStart()
        }
    }.joinToString("\n")
}

private fun toggleNumberedList(text: String): String {
    val lines = text.split('\n')
    val targets = lines.indices.filter { lines[it].isNotBlank() }
    if (targets.isEmpty()) return text
    val remove = targets.all { NUMBERED_LINE.containsMatchIn(lines[it].trimStart()) }
    var number = 1
    return lines.mapIndexed { index, line ->
        when {
            index !in targets -> line
            remove -> line.trimStart().replace(NUMBERED_LINE, "")
            else -> "${number++}. " + line.trimStart()
        }
    }.joinToString("\n")
}

private fun String.hasLinePrefix(prefix: String): Boolean {
    val lines = lines().filter { it.isNotBlank() }
    return lines.isNotEmpty() && lines.all { it.trimStart().startsWith(prefix) }
}

private fun appendSignature(body: String, signature: String): String {
    val trimmed = signature.trim()
    if (trimmed.isEmpty()) return body
    val base = body.trimEnd()
    return if (base.endsWith(trimmed)) body else "$base\n\n$trimmed"
}

/** The selection, or the word at the cursor when nothing is selected. */
private fun formattingRange(value: TextFieldValue): IntRange? {
    val text = value.text
    val start = minOf(value.selection.start, value.selection.end).coerceIn(0, text.length)
    val end = maxOf(value.selection.start, value.selection.end).coerceIn(0, text.length)
    if (end > start) return start..(end - 1)
    var from = start
    var to = start
    while (from > 0 && !text[from - 1].isWhitespace()) from--
    while (to < text.length && !text[to].isWhitespace()) to++
    return if (to > from) from..(to - 1) else null
}

private fun toggleBold(text: String): String =
    restyle(text, bold = !isAllBold(text), italic = isAllItalic(text))

private fun toggleItalic(text: String): String =
    restyle(text, bold = isAllBold(text), italic = !isAllItalic(text))

/** Adds or removes a combining overlay (strike or underline) from every non-space glyph. */
private fun toggleCombining(text: String, mark: Char): String? {
    val removing = text.indexOf(mark) >= 0
    val protected = protectedRanges(text)
    val out = StringBuilder(text.length + 16)
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        when {
            cp == mark.code -> Unit // drop existing overlay (removing) or duplicate (adding)
            Character.isWhitespace(cp) || protected.any { i in it } -> out.appendCodePoint(cp)
            else -> {
                out.appendCodePoint(cp)
                if (!removing && !isCombiningMark(cp)) out.append(mark)
            }
        }
        i += Character.charCount(cp)
    }
    return out.toString()
}

private fun restyle(text: String, bold: Boolean, italic: Boolean): String {
    val protected = protectedRanges(text)
    val out = StringBuilder(text.length + 8)
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        if (protected.any { i in it }) {
            out.appendCodePoint(cp)
        } else {
            // Mathematical alphanumerics have no accented variants, so decompose "á" into
            // "a" + combining acute before styling the base. Czech/Slovak text then keeps
            // both its accents and its bold weight.
            val decomposed = Normalizer.normalize(
                String(Character.toChars(cp)),
                Normalizer.Form.NFD,
            )
            var cursor = 0
            var first = true
            while (cursor < decomposed.length) {
                val part = decomposed.codePointAt(cursor)
                if (first) {
                    out.appendCodePoint(styledCodePoint(baseCodePoint(part), bold, italic))
                    first = false
                } else {
                    out.appendCodePoint(part)
                }
                cursor += Character.charCount(part)
            }
        }
        i += Character.charCount(cp)
    }
    return out.toString()
}

/** Character ranges occupied by links and e-mail addresses; formatting leaves them untouched. */
private fun protectedRanges(text: String): List<IntRange> =
    LINK_OR_EMAIL.findAll(text).map { it.range }.toList()

/** Maps a Mathematical Alphanumeric code point back to its plain ASCII base. */
private fun baseCodePoint(cp: Int): Int = when {
    // Sans-serif variants produced by the composer.
    cp in 0x1D5D4..0x1D5ED -> 'A'.code + (cp - 0x1D5D4) // sans bold A-Z
    cp in 0x1D5EE..0x1D607 -> 'a'.code + (cp - 0x1D5EE) // sans bold a-z
    cp in 0x1D7EC..0x1D7F5 -> '0'.code + (cp - 0x1D7EC) // sans bold 0-9
    cp in 0x1D608..0x1D621 -> 'A'.code + (cp - 0x1D608) // sans italic A-Z
    cp in 0x1D622..0x1D63B -> 'a'.code + (cp - 0x1D622) // sans italic a-z
    cp in 0x1D63C..0x1D655 -> 'A'.code + (cp - 0x1D63C) // sans bold italic A-Z
    cp in 0x1D656..0x1D66F -> 'a'.code + (cp - 0x1D656) // sans bold italic a-z
    // Older serif variants still normalize, so toggling them off keeps working.
    cp in 0x1D400..0x1D419 -> 'A'.code + (cp - 0x1D400) // bold A-Z
    cp in 0x1D41A..0x1D433 -> 'a'.code + (cp - 0x1D41A) // bold a-z
    cp in 0x1D7CE..0x1D7D7 -> '0'.code + (cp - 0x1D7CE) // bold 0-9
    cp in 0x1D434..0x1D44D -> 'A'.code + (cp - 0x1D434) // italic A-Z
    cp in 0x1D44E..0x1D467 -> 'a'.code + (cp - 0x1D44E) // italic a-z
    cp == 0x210E -> 'h'.code // italic small h lives outside the block
    cp in 0x1D468..0x1D481 -> 'A'.code + (cp - 0x1D468) // bold italic A-Z
    cp in 0x1D482..0x1D49B -> 'a'.code + (cp - 0x1D482) // bold italic a-z
    else -> cp
}

private fun styledCodePoint(base: Int, bold: Boolean, italic: Boolean): Int = when {
    base in 'A'.code..'Z'.code -> when {
        bold && italic -> 0x1D63C + (base - 'A'.code) // sans bold italic A-Z
        bold -> 0x1D5D4 + (base - 'A'.code) // sans bold A-Z
        italic -> 0x1D608 + (base - 'A'.code) // sans italic A-Z
        else -> base
    }
    base in 'a'.code..'z'.code -> when {
        bold && italic -> 0x1D656 + (base - 'a'.code) // sans bold italic a-z
        bold -> 0x1D5EE + (base - 'a'.code) // sans bold a-z
        italic -> 0x1D622 + (base - 'a'.code) // sans italic a-z
        else -> base
    }
    base in '0'.code..'9'.code -> if (bold) 0x1D7EC + (base - '0'.code) else base // sans bold 0-9
    else -> base
}

private fun isAllBold(text: String): Boolean = isAllStyled(text, bold = true)

private fun isAllItalic(text: String): Boolean = isAllStyled(text, bold = false)

private fun isAllStyled(text: String, bold: Boolean): Boolean {
    var seen = false
    var all = true
    var i = 0
    while (i < text.length) {
        val cp = text.codePointAt(i)
        val base = baseCodePoint(cp)
        val stylable = if (bold) {
            base in 'A'.code..'Z'.code || base in 'a'.code..'z'.code || base in '0'.code..'9'.code
        } else {
            base in 'A'.code..'Z'.code || base in 'a'.code..'z'.code
        }
        if (stylable) {
            seen = true
            val styled = if (bold) isBoldCodePoint(cp) else isItalicCodePoint(cp)
            if (!styled) all = false
        }
        i += Character.charCount(cp)
    }
    return seen && all
}

private fun isBoldCodePoint(cp: Int): Boolean =
    cp in 0x1D5D4..0x1D5ED || // sans bold A-Z
        cp in 0x1D5EE..0x1D607 || // sans bold a-z
        cp in 0x1D7EC..0x1D7F5 || // sans bold 0-9
        cp in 0x1D63C..0x1D655 || // sans bold italic A-Z
        cp in 0x1D656..0x1D66F || // sans bold italic a-z
        cp in 0x1D400..0x1D419 || // serif bold A-Z
        cp in 0x1D41A..0x1D433 || // serif bold a-z
        cp in 0x1D7CE..0x1D7D7 || // serif bold 0-9
        cp in 0x1D468..0x1D481 || // serif bold italic A-Z
        cp in 0x1D482..0x1D49B    // serif bold italic a-z

private fun isItalicCodePoint(cp: Int): Boolean =
    cp in 0x1D608..0x1D621 || // sans italic A-Z
        cp in 0x1D622..0x1D63B || // sans italic a-z
        cp in 0x1D63C..0x1D655 || // sans bold italic A-Z
        cp in 0x1D656..0x1D66F || // sans bold italic a-z
        cp in 0x1D434..0x1D44D || // serif italic A-Z
        cp in 0x1D44E..0x1D467 || // serif italic a-z
        cp == 0x210E ||
        cp in 0x1D468..0x1D481 || // serif bold italic A-Z
        cp in 0x1D482..0x1D49B    // serif bold italic a-z

private fun isCombiningMark(cp: Int): Boolean {
    val type = Character.getType(cp)
    return type == Character.NON_SPACING_MARK.toInt() ||
        type == Character.COMBINING_SPACING_MARK.toInt() ||
        type == Character.ENCLOSING_MARK.toInt()
}

@Composable
private fun PollSegment(
    question: String,
    onQuestionChange: (String) -> Unit,
    answers: MutableList<String>,
    onAnswerChange: (Int, String) -> Unit,
    onAddAnswer: () -> Unit,
    onRemoveAnswer: (Int) -> Unit,
    anonymous: Boolean,
    onAnonymousChange: () -> Unit,
    singleChoice: Boolean,
    onSingleChoiceChange: () -> Unit,
) {
    ComposeSegment(title = stringResource(R.string.messages_poll)) {
        TextField(
            value = question,
            onValueChange = onQuestionChange,
            placeholder = { Text(stringResource(R.string.messages_poll_question)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            colors = flatFieldColors(),
        )

        answers.forEachIndexed { index, answer ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                TextField(
                    value = answer,
                    onValueChange = { onAnswerChange(index, it) },
                    placeholder = { Text(stringResource(R.string.messages_poll_option_hint)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = PillShape,
                    colors = flatFieldColors(),
                )
                if (answers.size > 2) {
                    IconButton(
                        onClick = { onRemoveAnswer(index) },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.messages_poll_remove_answer),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        FilledTonalButton(onClick = onAddAnswer, shape = PillShape) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.messages_poll_add_answer))
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PollOptionChip(
                label = stringResource(R.string.messages_poll_anonymous),
                selected = anonymous,
                onClick = onAnonymousChange,
            )
            PollOptionChip(
                label = stringResource(R.string.messages_poll_single_choice),
                selected = singleChoice,
                onClick = onSingleChoiceChange,
            )
        }
    }
}

@Composable
private fun PollOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) {
            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}

@Composable
private fun AttachmentsSegment(
    attachments: List<PendingAttachment>,
    isUploading: Boolean,
    onPickAttachment: () -> Unit,
    onRemoveAttachment: (Int) -> Unit,
) {
    ComposeSegment(
        title = stringResource(R.string.messages_attachment_count, attachments.size),
        trailing = {
            FilledTonalIconButton(
                onClick = onPickAttachment,
                modifier = Modifier.size(40.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Icon(
                    Icons.Filled.AttachFile,
                    contentDescription = stringResource(R.string.messages_attachment_pick),
                    modifier = Modifier.size(20.dp),
                )
            }
        },
    ) {
        if (isUploading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ExpressiveLoadingIndicator(indicatorSize = 20.dp)
                Text(
                    text = stringResource(R.string.messages_uploading),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (attachments.isEmpty()) {
            TextButton(onClick = onPickAttachment, shape = PillShape) {
                Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.messages_attachment_pick))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                attachments.forEachIndexed { index, attachment ->
                    val file = attachment.cloudFile
                    val preview = attachment.localFile?.takeIf { file.fileName.isImageName() }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column {
                            if (preview != null) {
                                LocalImagePreview(
                                    file = preview,
                                    contentDescription = file.fileName,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 18.dp,
                                                topEnd = 18.dp,
                                            )
                                        ),
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (preview == null) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Filled.AttachFile,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                                Text(
                                    text = file.fileName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { onRemoveAttachment(index) },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.action_close),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** An uploaded cloud attachment plus the local file kept around for its image preview. */
private data class PendingAttachment(
    val cloudFile: EduCloudFile,
    val localFile: File?,
)

private val ComposerImageExtensions =
    setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif")

/** Heuristic: image attachments get a preview, everything else a plain row. */
private fun String.isImageName(): Boolean =
    substringBefore('?').substringAfterLast('.', "").lowercase() in ComposerImageExtensions

/**
 * Renders the picked local image so the sender sees exactly what is attached. Decoding happens
 * off the main thread; a failed decode falls back to the generic attachment glyph.
 */
@Composable
private fun LocalImagePreview(
    file: File,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    var bitmap by remember(file) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(file) { mutableStateOf(false) }

    LaunchedEffect(file) {
        val decoded = withContext(Dispatchers.IO) { decodeLocalThumbnail(file) }
        if (decoded != null) bitmap = decoded else failed = true
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        val current = bitmap
        when {
            current != null -> Image(
                bitmap = current,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            failed -> Icon(
                imageVector = Icons.Filled.AttachFile,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
            else -> ExpressiveLoadingIndicator(indicatorSize = 20.dp)
        }
    }
}

private fun decodeLocalThumbnail(file: File, targetPx: Int = 512): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    var bitmap: ImageBitmap? = null
    if (bounds.outWidth > 0 && bounds.outHeight > 0) {
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= targetPx) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        bitmap = BitmapFactory.decodeFile(file.absolutePath, options)?.asImageBitmap()
    }
    bitmap
}.getOrNull()

private fun uriToFile(context: Context, contentResolver: ContentResolver, uri: Uri): File? {
    return try {
        val fileName = getFileName(contentResolver, uri) ?: "attachment_${System.currentTimeMillis()}"
        val inputStream: InputStream? = contentResolver.openInputStream(uri)
        val file = File(context.cacheDir, fileName)
        inputStream?.use { input ->
            file.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        file
    } catch (_: Exception) {
        null
    }
}

private fun getFileName(contentResolver: ContentResolver, uri: Uri): String? {
    var name: String? = null
    val cursor = contentResolver.query(uri, null, null, null, null)
    cursor?.use {
        if (it.moveToFirst()) {
            val idx = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            name = it.getString(idx)
        }
    }
    return name
}