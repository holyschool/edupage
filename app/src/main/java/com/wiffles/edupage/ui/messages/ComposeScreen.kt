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
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.PriorityHigh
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.wiffles.edupage.R
import com.wiffles.edupage.ui.core.buttons.ExpressiveToggleButtonGroup
import com.wiffles.edupage.ui.core.buttons.ExpressiveToggleOption
import com.wiffles.edupage.ui.core.feedback.ExpressiveLoadingIndicator
import com.wiffles.edupage.ui.theme.PillShape
import com.wiffles.edupage.ui.util.rememberAppHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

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
    isSending: Boolean,
    sendError: String?,
    onDismiss: () -> Unit,
    onSend: (List<EduAccount>, String, Boolean, List<EduCloudFile>) -> Unit,
    onPollSend: (List<EduAccount>, String, List<String>, Boolean, Boolean) -> Unit,
    viewModel: MessagesViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val contentResolver = context.contentResolver
    val haptics = rememberAppHaptics()
    val scope = rememberCoroutineScope()

    var isPollMode by remember { mutableStateOf(false) }
    var isImportant by remember { mutableStateOf(false) }
    var bodyText by remember { mutableStateOf(TextFieldValue("")) }
    var searchQuery by remember { mutableStateOf("") }
    var isUploading by remember { mutableStateOf(false) }
    val selectedRecipients = remember { mutableStateListOf<EduAccount>() }
    val attachments = remember { mutableStateListOf<PendingAttachment>() }
    val pollAnswers = remember { mutableStateListOf("", "") }
    var pollQuestion by remember { mutableStateOf("") }
    var pollAnonymous by remember { mutableStateOf(false) }
    var pollSingleChoice by remember { mutableStateOf(false) }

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

    val canSend = selectedRecipients.isNotEmpty() && !isSending && if (isPollMode) {
        pollQuestion.isNotBlank() && pollAnswers.any { it.isNotBlank() }
    } else {
        bodyText.text.isNotBlank()
    }

    fun doSend() {
        if (!canSend) return
        if (isPollMode) {
            onPollSend(
                selectedRecipients.toList(),
                pollQuestion,
                pollAnswers.filter { it.isNotBlank() },
                pollAnonymous,
                pollSingleChoice,
            )
        } else {
            onSend(selectedRecipients.toList(), bodyText.text, isImportant, attachments.map { it.cloudFile })
        }
        onDismiss()
    }

    Dialog(
        onDismissRequest = onDismiss,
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
                            if (isPollMode) R.string.messages_new_poll
                            else R.string.messages_new_message,
                        ),
                        subtitle = if (selectedRecipients.isEmpty()) {
                            stringResource(R.string.messages_recipient_hint)
                        } else {
                            stringResource(
                                R.string.messages_recipients_selected,
                                selectedRecipients.size,
                            )
                        },
                        onDismiss = { haptics.virtualKey(); onDismiss() },
                    )
                },
                bottomBar = {
                    ComposeActionBar(
                        canSend = canSend,
                        isSending = isSending,
                        isPollMode = isPollMode,
                        isImportant = isImportant,
                        onAttach = ::pickAttachment,
                        onToggleImportant = { haptics.virtualKey(); isImportant = !isImportant },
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
                                            value = false,
                                            icon = Icons.Filled.Email,
                                            contentDescription = stringResource(R.string.messages_type_message),
                                            label = stringResource(R.string.messages_type_message),
                                        ),
                                        ExpressiveToggleOption(
                                            value = true,
                                            icon = Icons.Filled.HowToReg,
                                            contentDescription = stringResource(R.string.messages_poll),
                                            label = stringResource(R.string.messages_poll),
                                        ),
                                    ),
                                    selected = isPollMode,
                                    onSelect = { poll ->
                                        haptics.virtualKey()
                                        isPollMode = poll
                                    },
                                )
                            }
                        }
                    }

                    item(key = "compose") {
                        ComposeGroup {
                            RecipientsSegment(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                recipientsState = recipientsState,
                                suggestions = suggestions,
                                selectedRecipients = selectedRecipients,
                                onAddRecipient = ::addRecipient,
                                onRemoveRecipient = ::removeRecipient,
                            )
                            SegmentDivider()
                            if (!isPollMode) {
                                MessageSegment(
                                    value = bodyText,
                                    onValueChange = { bodyText = it },
                                )
                            } else {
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
}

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
    isPollMode: Boolean,
    isImportant: Boolean,
    onAttach: () -> Unit,
    onToggleImportant: () -> Unit,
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
                if (!isPollMode) {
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
    ComposeSegment(
        title = stringResource(R.string.messages_type_message),
        trailing = { FormattingBar(value = value, onValueChange = onValueChange) },
    ) {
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

@Composable
private fun FormattingBar(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
) {
    val start = value.selection.start
    val end = value.selection.end

    fun wrap(marker: String) {
        if (start == end) {
            val newText = value.text.substring(0, start) + marker + value.text.substring(start)
            val newCursor = start + marker.length
            onValueChange(value.copy(text = newText, selection = TextRange(newCursor, newCursor)))
        } else {
            val selected = value.text.substring(start, end)
            val newText = value.text.substring(0, start) + marker + selected + marker + value.text.substring(end)
            val newCursor = end + marker.length * 2
            onValueChange(value.copy(text = newText, selection = TextRange(newCursor, newCursor)))
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FormatChip(label = "I", onClick = { wrap("*") })
        FormatChip(label = "U", onClick = { wrap("<u>") })
    }
}

@Composable
private fun FormatChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.size(36.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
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