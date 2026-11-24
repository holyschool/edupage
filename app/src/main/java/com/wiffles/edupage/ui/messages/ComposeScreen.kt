package com.wiffles.edupage.ui.messages

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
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
import com.wiffles.edupage.ui.core.containers.RoundedCardContainer
import com.wiffles.edupage.ui.core.containers.SectionLabel
import com.wiffles.edupage.ui.core.feedback.ExpressiveLoadingIndicator
import com.wiffles.edupage.ui.util.rememberAppHaptics
import kotlinx.coroutines.launch
import java.io.File
import java.io.InputStream

/**
 * Full-screen composer for messages and polls. It replaces the old sheet-based
 * composer with a reachable bottom action bar, a clear recipient flow, an
 * expressive mode switch and a roomier editor.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    val attachments = remember { mutableStateListOf<EduCloudFile>() }
    val pollAnswers = remember { mutableStateListOf("", "") }
    var pollQuestion by remember { mutableStateOf("") }
    var pollAnonymous by remember { mutableStateOf(false) }
    var pollSingleChoice by remember { mutableStateOf(false) }

    val filteredRecipients = remember(recipientsState, searchQuery) {
        derivedStateOf {
            val all = (recipientsState as? RecipientsState.Ready)?.recipients ?: emptyList()
            if (searchQuery.isBlank()) all
            else all.filter { it.name?.contains(searchQuery, ignoreCase = true) == true }
        }
    }.value

    val attachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                scope.launch {
                    isUploading = true
                    try {
                        val file = uriToFile(context, contentResolver, uri)
                        if (file != null) {
                            attachments.add(viewModel.uploadFile(file))
                        }
                    } catch (_: Exception) {
                    } finally {
                        isUploading = false
                    }
                }
            }
        },
    )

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
            onSend(selectedRecipients.toList(), bodyText.text, isImportant, attachments)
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
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = stringResource(
                                if (isPollMode) R.string.messages_new_poll
                                else R.string.messages_new_message,
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (selectedRecipients.isEmpty()) {
                                stringResource(R.string.messages_recipient_hint)
                            } else {
                                stringResource(
                                    R.string.messages_recipients_selected,
                                    selectedRecipients.size,
                                )
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { haptics.virtualKey(); onDismiss() }) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_close),
                        )
                    }
                },
                actions = {
                    if (!isPollMode) {
                        FilledTonalIconButton(
                            onClick = { haptics.virtualKey(); isImportant = !isImportant },
                            colors = if (isImportant) {
                                androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            } else {
                                androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors()
                            },
                        ) {
                            Icon(
                                Icons.Filled.PriorityHigh,
                                contentDescription = stringResource(R.string.messages_important),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            haptics.virtualKey()
                            attachmentLauncher.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            Icons.Filled.AttachFile,
                            contentDescription = stringResource(R.string.messages_attachment_pick),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Button(
                        onClick = { haptics.click(); doSend() },
                        enabled = canSend,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        if (isSending) {
                            ExpressiveLoadingIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                indicatorSize = 22.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.messages_sending),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        } else {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.messages_send),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        },
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "mode") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val modes = listOf(
                        false to R.string.messages_compose,
                        true to R.string.messages_poll,
                    )
                    modes.forEachIndexed { index, (poll, labelRes) ->
                        SegmentedButton(
                            selected = isPollMode == poll,
                            onClick = { haptics.virtualKey(); isPollMode = poll },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = modes.size,
                            ),
                            icon = {
                                Icon(
                                    imageVector = if (poll) Icons.Filled.HowToReg else Icons.Filled.Email,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                        )
                    }
                }
            }

            item(key = "recipients") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(
                        text = stringResource(R.string.messages_recipient_hint),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        startPadding = 4.dp,
                    )
                    if (selectedRecipients.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            selectedRecipients.forEach { recipient ->
                                val name = recipient.name ?: return@forEach
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(
                                            start = 12.dp,
                                            end = 4.dp,
                                            top = 4.dp,
                                            bottom = 4.dp,
                                        ),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                        )
                                        IconButton(
                                            onClick = {
                                                haptics.virtualKey()
                                                selectedRecipients.remove(recipient)
                                            },
                                            modifier = Modifier.size(24.dp),
                                        ) {
                                            Icon(
                                                Icons.Filled.Close,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    RecipientPicker(
                        searchQuery = searchQuery,
                        onSearchChange = { searchQuery = it },
                        recipientsState = recipientsState,
                        filteredRecipients = filteredRecipients,
                        selectedRecipients = selectedRecipients,
                        onToggleRecipient = { recipient ->
                            haptics.virtualKey()
                            if (recipient in selectedRecipients) {
                                selectedRecipients.remove(recipient)
                            } else {
                                selectedRecipients.add(recipient)
                            }
                        },
                    )
                }
            }

            if (!isPollMode) {
                item(key = "body") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SectionLabel(
                                text = stringResource(R.string.messages_message_body_hint),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                startPadding = 4.dp,
                            )
                            Spacer(Modifier.weight(1f))
                            FormattingBar(value = bodyText, onValueChange = { bodyText = it })
                        }
                        OutlinedTextField(
                            value = bodyText,
                            onValueChange = { bodyText = it },
                            placeholder = { Text(stringResource(R.string.messages_message_body_hint)) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            minLines = 8,
                            maxLines = 16,
                            supportingText = {
                                Text(
                                    text = bodyText.text.length.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                        )
                    }
                }
            } else {
                item(key = "poll") {
                    PollEditor(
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
            }

            item(key = "attachments") {
                AttachmentSection(
                    attachments = attachments,
                    isUploading = isUploading,
                    onPickAttachment = {
                        haptics.virtualKey()
                        attachmentLauncher.launch(arrayOf("*/*"))
                    },
                    onRemoveAttachment = { index -> attachments.removeAt(index) },
                )
            }

            if (sendError != null) {
                item(key = "error") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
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

@Composable
private fun RecipientPicker(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    recipientsState: RecipientsState,
    filteredRecipients: List<EduAccount>,
    selectedRecipients: List<EduAccount>,
    onToggleRecipient: (EduAccount) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text(stringResource(R.string.messages_search_recipients)) },
            leadingIcon = {
                Icon(Icons.Filled.Email, contentDescription = null)
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { onSearchChange("") }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            },
        )
        Spacer(Modifier.height(8.dp))
        when (recipientsState) {
            is RecipientsState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ExpressiveLoadingIndicator(indicatorSize = 32.dp)
                }
            }
            is RecipientsState.Error -> {
                Text(
                    text = recipientsState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
            is RecipientsState.Ready, is RecipientsState.Idle -> {
                if (filteredRecipients.isEmpty()) {
                    Text(
                        text = stringResource(R.string.messages_no_results),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(items = filteredRecipients, key = { it.getId() }) { account ->
                            PersonCard(
                                account = account,
                                selected = account in selectedRecipients,
                                onToggle = { onToggleRecipient(account) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonCard(
    account: EduAccount,
    selected: Boolean,
    onToggle: () -> Unit,
) {
    val name = account.name
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(24.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = Modifier.width(88.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Surface(
                    shape = CircleShape,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
                if (selected) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(18.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PollEditor(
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
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionLabel(
            text = stringResource(R.string.messages_poll),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            startPadding = 4.dp,
        )
        OutlinedTextField(
            value = question,
            onValueChange = onQuestionChange,
            placeholder = { Text(stringResource(R.string.messages_poll_question)) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            singleLine = true,
        )
        answers.forEachIndexed { index, answer ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(30.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                OutlinedTextField(
                    value = answer,
                    onValueChange = { onAnswerChange(index, it) },
                    placeholder = { Text(stringResource(R.string.messages_poll_option_hint)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                )
                if (answers.size > 2) {
                    IconButton(
                        onClick = { onRemoveAnswer(index) },
                        modifier = Modifier.size(32.dp),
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
        TextButton(onClick = onAddAnswer) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.messages_poll_add_answer))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = anonymous,
                onClick = onAnonymousChange,
                label = { Text(stringResource(R.string.messages_poll_anonymous)) },
                leadingIcon = if (anonymous) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else {
                    null
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            )
            FilterChip(
                selected = singleChoice,
                onClick = onSingleChoiceChange,
                label = { Text(stringResource(R.string.messages_poll_single_choice)) },
                leadingIcon = if (singleChoice) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else {
                    null
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            )
        }
    }
}

@Composable
private fun AttachmentSection(
    attachments: MutableList<EduCloudFile>,
    isUploading: Boolean,
    onPickAttachment: () -> Unit,
    onRemoveAttachment: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionLabel(
                text = stringResource(R.string.messages_attachment_count, attachments.size),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                startPadding = 4.dp,
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onPickAttachment) {
                Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.messages_attachment_pick))
            }
        }

        if (isUploading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 4.dp),
            ) {
                ExpressiveLoadingIndicator(indicatorSize = 20.dp)
                Text(
                    text = stringResource(R.string.messages_uploading),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (attachments.isNotEmpty()) {
            RoundedCardContainer(modifier = Modifier.fillMaxWidth()) {
                attachments.forEachIndexed { index, file ->
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Filled.AttachFile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = file.fileName,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onRemoveAttachment(index) },
                                modifier = Modifier.size(32.dp),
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
