package com.wiffles.edupage.ui.dms

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.edupage.api.model.chats.Chat
import com.edupage.api.model.chats.ChatAttachment
import com.edupage.api.model.chats.ChatMessage
import com.edupage.api.model.chats.ChatWindow
import com.wiffles.edupage.R
import com.wiffles.edupage.ui.attachments.ChatAttachmentViewerSheet
import com.wiffles.edupage.ui.attachments.isImageChatAttachment
import com.wiffles.edupage.ui.core.buttons.buttonGroupShape
import com.wiffles.edupage.ui.core.cards.PastelIcon
import com.wiffles.edupage.ui.core.cards.pastelPair
import com.wiffles.edupage.ui.core.sheets.AppBottomSheet
import com.wiffles.edupage.ui.theme.expressiveMessageShapeFor
import com.wiffles.edupage.ui.util.rememberAppHaptics
import com.wiffles.edupage.util.foldForSearch
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dmTimeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
private val dmDateFmt = DateTimeFormatter.ofPattern("EEEE d MMM", Locale.getDefault())
private val dmShortDateFmt = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

/**
 * Direct messages and group chats. The list leads with expressive avatars - initials for DMs and
 * the subject group's picture for groups - and a conversation opens into a bubble thread with a
 * rounded composer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DmsScreen(
    onBack: () -> Unit,
    viewModel: DmsViewModel = hiltViewModel(),
) {
    val listState by viewModel.listState.collectAsState()
    val thread by viewModel.threadState.collectAsState()
    val haptics = rememberAppHaptics()

    LaunchedEffect(Unit) { viewModel.onScreenVisible() }

    // The overlay stays open; system back first leaves the open conversation.
    BackHandler(enabled = thread != null) {
        haptics.virtualKey()
        viewModel.closeChat()
    }

    val inThread = thread != null
    var showNewChat by rememberSaveable { mutableStateOf(false) }
    var viewerAttachment by remember { mutableStateOf<ChatAttachment?>(null) }
    val peopleState by viewModel.peopleState.collectAsState()
    val createState by viewModel.createState.collectAsState()
    val downloading by viewModel.downloading.collectAsState()

    // Creating a conversation immediately opens it, so the sheet closes with the thread.
    LaunchedEffect(inThread) {
        if (inThread) showNewChat = false
    }
    LaunchedEffect(showNewChat) {
        if (showNewChat) viewModel.ensurePeopleLoaded()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    if (thread != null) {
                        ThreadTitle(
                            thread = thread!!,
                            ownUserId = viewModel.ownUserId,
                            viewModel = viewModel,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.dms_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            haptics.virtualKey()
                            if (inThread) viewModel.closeChat() else onBack()
                        },
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    if (!inThread) {
                        FilledTonalIconButton(
                            onClick = {
                                haptics.virtualKey()
                                showNewChat = true
                            },
                        ) {
                            Icon(
                                Icons.Rounded.PersonAdd,
                                contentDescription = stringResource(R.string.dms_new_chat),
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    FilledTonalIconButton(
                        onClick = {
                            haptics.virtualKey()
                            if (inThread) viewModel.retryThread() else viewModel.refresh()
                        },
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.overview_refresh),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        AnimatedContent(
            targetState = thread,
            contentKey = { it?.chat?.chatId },
            transitionSpec = {
                (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 10 }) togetherWith
                    (fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { -it / 10 })
            },
            label = "dmThread",
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) { current ->
            if (current == null) {
                ConversationList(
                    state = listState,
                    viewModel = viewModel,
                    onOpen = { chat ->
                        haptics.virtualKey()
                        viewModel.openChat(chat)
                    },
                    onRetry = viewModel::refresh,
                )
            } else {
                ConversationThread(
                    thread = current,
                    ownUserId = viewModel.ownUserId,
                    downloading = downloading,
                    onSend = viewModel::send,
                    onRetry = viewModel::retryThread,
                    onDownload = { attachment ->
                        if (isImageChatAttachment(attachment)) {
                            viewerAttachment = attachment
                        } else {
                            viewModel.downloadAttachment(attachment)
                        }
                    },
                    onLoadOlder = viewModel::loadOlder,
                )
            }
        }
    }

    viewerAttachment?.let { attachment ->
        ChatAttachmentViewerSheet(
            attachment = attachment,
            onDismiss = { viewerAttachment = null },
        )
    }

    if (showNewChat) {
        NewChatSheet(
            state = peopleState,
            createState = createState,
            onRetry = viewModel::retryPeople,
            onCreate = { tokens, name -> viewModel.createConversation(tokens, name) },
            onDismiss = {
                showNewChat = false
                viewModel.clearCreateError()
            },
        )
    }
}

// ---------------------------------------------------------------------------- list

@Composable
private fun ConversationList(
    state: DmListState,
    viewModel: DmsViewModel,
    onOpen: (Chat) -> Unit,
    onRetry: () -> Unit,
) {
    when (state) {
        is DmListState.Loading -> DmLoading()
        is DmListState.Error -> DmMessageState(text = state.message, onRetry = onRetry)
        is DmListState.Success -> {
            val chats = remember(state.chats) {
                state.chats.sortedWith(
                    compareByDescending<Chat> { it.lastMessageAt }.thenBy { it.name.orEmpty() },
                )
            }
            Column(Modifier.fillMaxSize()) {
                if (state.refreshing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (chats.isEmpty()) {
                    DmMessageState(
                        text = stringResource(R.string.dms_empty),
                        onRetry = onRetry,
                        icon = Icons.Rounded.Forum,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(chats, key = { it.chatId }) { chat ->
                            val index = chats.indexOf(chat)
                            ChatRow(
                                chat = chat,
                                ownUserId = viewModel.ownUserId,
                                viewModel = viewModel,
                                shape = buttonGroupShape(
                                    index = index,
                                    count = chats.size,
                                    outerRadius = 26.dp,
                                    innerRadius = 10.dp,
                                ),
                                onClick = { onOpen(chat) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatRow(
    chat: Chat,
    ownUserId: String?,
    viewModel: DmsViewModel,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
) {
    val title = conversationTitle(chat, window = null, ownUserId = ownUserId)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceBright,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ChatAvatar(
                chat = chat,
                name = title,
                size = 52.dp,
                viewModel = viewModel,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (chat.lastMessageAt != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = listTime(chat.lastMessageAt!!),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = chat.lastMessageText?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.dms_no_messages),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (chat.unreadCount > 0) {
                        Spacer(Modifier.width(8.dp))
                        UnreadBadge(chat.unreadCount)
                    }
                }
            }
        }
    }
}

@Composable
private fun UnreadBadge(count: Int) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Text(
            text = count.coerceAtMost(99).toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

// ---------------------------------------------------------------------------- thread

@Composable
private fun ThreadTitle(
    thread: DmThreadState,
    ownUserId: String?,
    viewModel: DmsViewModel,
) {
    val chat = thread.window?.chat ?: thread.chat
    val title = conversationTitle(chat, thread.window, ownUserId)
    val subtitle = if (chat.isGroup) {
        val members = thread.window?.participants?.size ?: 0
        if (members > 0) {
            stringResource(R.string.dms_members, members)
        } else {
            stringResource(R.string.dms_group)
        }
    } else {
        stringResource(R.string.dms_direct)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ChatAvatar(chat = chat, name = title, size = 36.dp, viewModel = viewModel)
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ConversationThread(
    thread: DmThreadState,
    ownUserId: String?,
    downloading: Set<String>,
    onSend: (String, List<DmAttachmentPick>) -> Unit,
    onRetry: () -> Unit,
    onDownload: (ChatAttachment) -> Unit,
    onLoadOlder: () -> Unit,
) {
    val window = thread.window
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Box(modifier = Modifier.weight(1f)) {
            when {
                thread.loading && window == null -> DmLoading()
                thread.error != null && window == null -> DmMessageState(
                    text = thread.error,
                    onRetry = onRetry,
                )
                window == null -> DmLoading()
                window.messages.isEmpty() -> DmMessageState(
                    text = stringResource(R.string.dms_no_messages),
                    onRetry = onRetry,
                    icon = Icons.Rounded.Forum,
                )
                else -> ThreadMessages(
                    window = window,
                    ownUserId = ownUserId,
                    groupChat = thread.chat.isGroup || window.chat?.isGroup == true,
                    downloading = downloading,
                    onDownload = onDownload,
                    loadingOlder = thread.loadingOlder,
                    olderError = thread.olderError,
                    hasMoreOlder = thread.hasMoreOlder,
                    onLoadOlder = onLoadOlder,
                )
            }
        }
        if (window != null) {
            Composer(
                chatId = thread.chat.chatId,
                sending = thread.sending,
                sendError = thread.sendError,
                onSend = onSend,
            )
        }
    }
}

@Composable
private fun ThreadMessages(
    window: ChatWindow,
    ownUserId: String?,
    groupChat: Boolean,
    downloading: Set<String>,
    onDownload: (ChatAttachment) -> Unit,
    loadingOlder: Boolean,
    olderError: String?,
    hasMoreOlder: Boolean,
    onLoadOlder: () -> Unit,
) {
    val listState = rememberLazyListState()
    val rows = remember(window.messages) { window.messages.toRows() }
    val lastMessageKey = window.messages.lastOrNull()?.let { it.messageId ?: it.hashCode() }
    val showOlderControl = window.messages.isNotEmpty() &&
        (hasMoreOlder || loadingOlder || olderError != null)

    // Only follow the newest message. Prepending older history must not yank the list back
    // down to the bottom.
    LaunchedEffect(window.chatId, lastMessageKey) {
        if (rows.isNotEmpty()) {
            listState.animateScrollToItem(rows.lastIndex + if (showOlderControl) 1 else 0)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (showOlderControl) {
            item(key = "older-messages") {
                OlderMessagesControl(
                    loading = loadingOlder,
                    error = olderError,
                    hasMore = hasMoreOlder,
                    onLoad = onLoadOlder,
                )
            }
        }
        items(rows, key = { it.key }) { row ->
            if (row.date != null) {
                DayDivider(date = row.date)
            } else {
                row.message?.let { message ->
                    val mine = ownUserId != null && message.senderId == ownUserId
                    MessageBubble(
                        message = message,
                        mine = mine,
                        showSender = groupChat && !mine,
                        downloading = downloading,
                        onDownload = onDownload,
                    )
                }
            }
        }
    }
}

@Composable
private fun OlderMessagesControl(
    loading: Boolean,
    error: String?,
    hasMore: Boolean,
    onLoad: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            loading -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.dms_loading_older),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            error != null -> {
                TextButton(onClick = onLoad) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(text = error, style = MaterialTheme.typography.labelMedium)
                }
            }
            hasMore -> {
                TextButton(onClick = onLoad) {
                    Icon(
                        Icons.Rounded.History,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.dms_show_older),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun DayDivider(date: LocalDate) {
    val label = if (date == LocalDate.now()) {
        stringResource(R.string.event_today)
    } else {
        date.format(dmDateFmt).replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    mine: Boolean,
    showSender: Boolean,
    downloading: Set<String>,
    onDownload: (ChatAttachment) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!mine && showSender) {
            InitialsBadge(
                name = message.senderName ?: message.senderId,
                shape = expressiveMessageShapeFor(message.senderId.hashCode()),
                size = 30.dp,
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
            modifier = Modifier.fillMaxWidth(0.84f),
        ) {
            if (showSender && !mine) {
                Text(
                    text = message.senderName ?: message.senderId,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 6.dp, bottom = 2.dp),
                )
            }
            Surface(
                shape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = if (mine) 20.dp else 6.dp,
                    bottomEnd = if (mine) 6.dp else 20.dp,
                ),
                color = if (mine) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                contentColor = if (mine) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (message.text.isNotBlank()) {
                        Text(
                            text = linkify(
                                text = message.text,
                                linkColor = if (mine) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    message.attachments.forEach { attachment ->
                        AttachmentLine(
                            attachment = attachment,
                            mine = mine,
                            downloading = attachment.src in downloading,
                            onDownload = { onDownload(attachment) },
                        )
                    }
                }
            }
            message.timestamp?.let { at ->
                Text(
                    text = at.format(dmTimeFmt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun AttachmentLine(
    attachment: ChatAttachment,
    mine: Boolean,
    downloading: Boolean,
    onDownload: () -> Unit,
) {
    val name = attachment.name?.takeIf { it.isNotBlank() }
        ?: attachment.src.substringAfterLast('/').substringBefore('?').ifBlank { attachment.src }
    val tint = if (mine) {
        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
    } else {
        MaterialTheme.colorScheme.primary
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (mine) {
            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceBright
        },
        onClick = onDownload,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = tint,
            )
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (downloading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 1.5.dp,
                    color = tint,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = stringResource(R.string.dms_download),
                    modifier = Modifier.size(16.dp),
                    tint = tint,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------- composer

@Composable
private fun Composer(
    chatId: Int,
    sending: Boolean,
    sendError: String?,
    onSend: (String, List<DmAttachmentPick>) -> Unit,
) {
    val context = LocalContext.current
    var draft by rememberSaveable(chatId) { mutableStateOf("") }
    var picks by remember(chatId) { mutableStateOf<List<DmAttachmentPick>>(emptyList()) }
    var submitted by remember(chatId) { mutableStateOf<String?>(null) }
    var submittedPicks by remember(chatId) { mutableStateOf<List<DmAttachmentPick>>(emptyList()) }
    val attachPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            picks = (picks + uris.mapNotNull { context.toAttachmentPick(it) })
                .distinctBy { it.uri }
        }
    }

    // Put the text and the chosen files back if the send failed, so nothing is lost.
    LaunchedEffect(sendError) {
        if (sendError != null && (submitted != null || submittedPicks.isNotEmpty())) {
            draft = submitted.orEmpty()
            picks = submittedPicks
            submitted = null
            submittedPicks = emptyList()
        }
    }

    fun submit() {
        val body = draft.trim()
        if ((body.isEmpty() && picks.isEmpty()) || sending) return
        val sendingPicks = picks
        submitted = draft
        submittedPicks = sendingPicks
        draft = ""
        picks = emptyList()
        onSend(body, sendingPicks)
    }

    Column(Modifier.fillMaxWidth()) {
        if (picks.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                picks.forEach { pick ->
                    PendingAttachmentChip(
                        pick = pick,
                        onRemove = { picks = picks.filterNot { it.uri == pick.uri } },
                    )
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(
                    onClick = { attachPicker.launch(arrayOf("*/*")) },
                    enabled = !sending,
                ) {
                    Icon(
                        Icons.Rounded.AttachFile,
                        contentDescription = stringResource(R.string.dms_attach),
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 10.dp),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submit() }),
                    decorationBox = { inner ->
                        if (draft.isEmpty()) {
                            Text(
                                text = stringResource(R.string.dms_message_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        inner()
                    },
                )
                FilledIconButton(
                    onClick = { submit() },
                    enabled = (draft.isNotBlank() || picks.isNotEmpty()) && !sending,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    if (sending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.chat_send),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
        if (sendError != null) {
            Text(
                text = sendError,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 24.dp, bottom = 6.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------- new chat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewChatSheet(
    state: DmPeopleState,
    createState: DmCreateState,
    onRetry: () -> Unit,
    onCreate: (List<String>, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberAppHaptics()
    var query by rememberSaveable { mutableStateOf("") }
    var groupName by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<List<DmPerson>>(emptyList()) }

    val people = (state as? DmPeopleState.Ready)?.people.orEmpty()
    val filtered = remember(people, query) {
        val needle = query.foldForSearch()
        if (needle.isEmpty()) people else people.filter { it.name.foldForSearch().contains(needle) }
    }

    fun toggle(person: DmPerson) {
        haptics.virtualKey()
        selected = if (selected.any { it.token == person.token }) {
            selected.filterNot { it.token == person.token }
        } else {
            selected + person
        }
    }

    AppBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.dms_new_chat),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.dms_pick_people),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (selected.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    selected.forEach { person ->
                        SelectedPersonChip(
                            person = person,
                            onRemove = { selected = selected.filterNot { it.token == person.token } },
                        )
                    }
                }
            }

            if (selected.size > 1) {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text(stringResource(R.string.dms_group_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.dms_search_people)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            when (state) {
                DmPeopleState.Idle, DmPeopleState.Loading -> Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                }

                is DmPeopleState.Error -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        onClick = { haptics.virtualKey(); onRetry() },
                    ) {
                        Text(
                            text = stringResource(R.string.overview_retry),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                        )
                    }
                }

                is DmPeopleState.Ready -> {
                    if (filtered.isEmpty()) {
                        Text(
                            text = stringResource(R.string.dms_people_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            items(filtered, key = { it.token }) { person ->
                                PersonRow(
                                    person = person,
                                    selected = selected.any { it.token == person.token },
                                    shape = buttonGroupShape(
                                        index = filtered.indexOf(person),
                                        count = filtered.size,
                                        outerRadius = 22.dp,
                                        innerRadius = 8.dp,
                                    ),
                                    onClick = { toggle(person) },
                                )
                            }
                        }
                    }
                }
            }

            createState.error?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Surface(
                onClick = {
                    haptics.virtualKey()
                    onCreate(
                        selected.map { it.token },
                        groupName.takeIf { selected.size > 1 && it.isNotBlank() },
                    )
                },
                enabled = selected.isNotEmpty() && !createState.creating,
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (createState.creating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.dms_create),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedPersonChip(person: DmPerson, onRemove: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = person.name,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 180.dp),
            )
            IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.dms_remove_person),
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun PersonRow(
    person: DmPerson,
    selected: Boolean,
    shape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceBright
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InitialsBadge(
                name = person.name,
                shape = expressiveMessageShapeFor(person.name.hashCode()),
                size = 36.dp,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = person.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        if (person.isTeacher) R.string.dms_teacher else R.string.dms_student,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun PendingAttachmentChip(pick: DmAttachmentPick, onRemove: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                Icons.Rounded.AttachFile,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = pick.name,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 180.dp),
            )
            IconButton(onClick = onRemove, modifier = Modifier.size(24.dp)) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.dms_remove_attachment),
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------- pieces

@Composable
private fun ChatAvatar(
    chat: Chat,
    name: String,
    size: Dp,
    viewModel: DmsViewModel,
) {
    val shape = expressiveMessageShapeFor(chat.chatId)

    if (chat.isGroup) {
        val picture by produceState<ImageBitmap?>(
            initialValue = null,
            key1 = chat.chatId,
            key2 = chat.pictureUrl,
        ) {
            value = viewModel.groupPicture(chat)
        }
        val bitmap = picture
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(shape),
            )
        } else {
            PastelIcon(
                icon = Icons.Rounded.Groups,
                key = name,
                containerSize = size,
                iconSize = size * 0.55f,
                shape = shape,
                contentDescription = name,
            )
        }
    } else {
        InitialsBadge(name = name, shape = shape, size = size)
    }
}

@Composable
private fun InitialsBadge(
    name: String,
    shape: androidx.compose.ui.graphics.Shape,
    size: Dp,
) {
    val darkTheme = isSystemInDarkTheme()
    val (pastel, vibrant) = pastelPair(name, darkTheme)
    Box(
        modifier = Modifier
            .size(size)
            .background(color = pastel, shape = shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initialsOf(name),
            style = if (size >= 44.dp) {
                MaterialTheme.typography.titleMedium
            } else {
                MaterialTheme.typography.labelMedium
            },
            fontWeight = FontWeight.Bold,
            color = vibrant,
        )
    }
}

@Composable
private fun DmLoading() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
    }
}

@Composable
private fun DmMessageState(
    text: String,
    onRetry: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Rounded.Forum,
) {
    val haptics = rememberAppHaptics()
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(32.dp),
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    onClick = {
                        haptics.virtualKey()
                        onRetry()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.overview_retry),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------- helpers

private data class ThreadRow(
    val date: LocalDate? = null,
    val message: ChatMessage? = null,
) {
    val key: String
        get() = when {
            date != null -> "day-$date"
            message != null -> "msg-${message.messageId ?: message.hashCode()}-${message.senderId}-${message.timestamp}"
            else -> "row"
        }
}

private fun List<ChatMessage>.toRows(): List<ThreadRow> = buildList {
    var lastDate: LocalDate? = null
    this@toRows.forEach { message ->
        val date = message.timestamp?.toLocalDate()
        if (date != null && date != lastDate) {
            add(ThreadRow(date = date))
            lastDate = date
        }
        add(ThreadRow(message = message))
    }
}

private fun conversationTitle(
    chat: Chat,
    window: ChatWindow? = null,
    ownUserId: String? = null,
): String {
    if (chat.isGroup) {
        return chat.name?.takeIf { it.isNotBlank() }
            ?: chat.participantIds.firstOrNull()?.let(::humanizeToken)
            ?: ""
    }

    val peerNames = window?.participants?.values
        ?.filter { it.userId != ownUserId }
        ?.mapNotNull { it.name.takeIf(String::isNotBlank) }
        ?.joinToString(", ")
    if (!peerNames.isNullOrBlank()) return peerNames

    val raw = chat.name?.takeIf { it.isNotBlank() }
        ?: chat.participantIds.firstOrNull { it != ownUserId }
        ?: return ""
    return stripPersonPrefix(raw).ifBlank { raw }
}

private fun stripPersonPrefix(name: String): String =
    name.replace(
        Regex("^(StudentOnly|Student|Ucitel|Učiteľ|Rodic|Rodič|Teacher)[-\\s]+"),
        "",
    ).trim()

private fun humanizeToken(token: String): String =
    token.replace('-', ' ').replace('+', ' ').trim()

private fun initialsOf(name: String): String =
    name.trim()
        .split(Regex("\\s+"))
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifBlank { "?" }

private fun listTime(at: LocalDateTime): String {
    val date = at.toLocalDate()
    val today = LocalDate.now()
    return when {
        date == today -> at.format(dmTimeFmt)
        date == today.minusDays(1) -> at.format(dmTimeFmt)
        else -> at.format(dmShortDateFmt)
    }
}

/** Turns bare http(s) URLs into tappable links without changing the surrounding text. */
private val dmUrlRegex = Regex("""https?://[^\s]+""", RegexOption.IGNORE_CASE)

private fun linkify(text: String, linkColor: Color): AnnotatedString = buildAnnotatedString {
    append(text)
    dmUrlRegex.findAll(text).forEach { match ->
        addLink(LinkAnnotation.Url(match.value), match.range.first, match.range.last + 1)
        addStyle(
            SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
            match.range.first,
            match.range.last + 1,
        )
    }
}

/** Reads the display name and MIME type of a document picked with the system picker. */
private fun Context.toAttachmentPick(uri: Uri): DmAttachmentPick? {
    var name: String? = null
    runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column >= 0 && cursor.moveToFirst()) name = cursor.getString(column)
            }
    }
    val fallback = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: "attachment"
    return DmAttachmentPick(
        uri = uri,
        name = name?.takeIf { it.isNotBlank() } ?: fallback,
        mimeType = contentResolver.getType(uri),
    )
}