package com.wiffles.edupage.ui.attachments

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.edupage.api.Edupage
import com.edupage.api.model.MessageAttachment
import com.edupage.api.model.chats.ChatAttachment
import com.wiffles.edupage.R
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

private val IMAGE_EXTENSIONS =
    setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif")

/** Best-effort display name for a chat attachment (chat files often have no explicit name). */
fun chatAttachmentName(attachment: ChatAttachment): String =
    attachment.name?.takeIf { it.isNotBlank() }
        ?: attachment.src.substringAfterLast('/').substringBefore('?').ifBlank { "attachment" }

/** True when a chat attachment can be previewed as an image inside the app. */
fun isImageChatAttachment(attachment: ChatAttachment): Boolean {
    val ext = chatAttachmentName(attachment).substringAfterLast('.', "").lowercase()
    return ext in IMAGE_EXTENSIONS || (attachment.width != null && attachment.height != null)
}

/** How an attachment can be rendered inside the app. */
enum class AttachmentKind { IMAGE, PDF, TEXT, OTHER }

sealed interface AttachmentViewState {
    object Idle : AttachmentViewState
    object Loading : AttachmentViewState
    data class Ready(
        val file: File,
        val kind: AttachmentKind,
        val name: String,
    ) : AttachmentViewState
    data class Error(val message: String) : AttachmentViewState
}

@HiltViewModel
class AttachmentViewerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val edupage: Edupage,
) : ViewModel() {

    companion object { private const val TAG = "AttachmentViewer" }

    private val _state = MutableStateFlow<AttachmentViewState>(AttachmentViewState.Idle)
    val state: StateFlow<AttachmentViewState> = _state.asStateFlow()

    private var loadedKey: String? = null

    /** Downloads [attachment] (once per URL) and prepares it for in-app preview. */
    fun load(attachment: MessageAttachment) {
        val key = "cloud:${attachment.url}"
        if (loadedKey == key && _state.value is AttachmentViewState.Ready) return
        loadedKey = key
        viewModelScope.launch {
            _state.value = AttachmentViewState.Loading
            try {
                val name = attachment.name.ifBlank { "attachment" }
                val file = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "attachments").apply { mkdirs() }
                    edupage.cloudDownload(attachment.url, File(dir, sanitize(name)))
                }
                ready(file, attachment.name.ifBlank { file.name })
            } catch (e: Exception) {
                Log.e(TAG, "download failed for ${attachment.url}: ${e.message}", e)
                _state.value = AttachmentViewState.Error(
                    context.getString(R.string.attachment_download_failed),
                )
            }
        }
    }

    /**
     * Downloads a chat attachment through the chat session and prepares it for in-app
     * preview. Chat files live behind a different endpoint than cloud messages, so they
     * cannot go through [load].
     */
    fun loadChatAttachment(attachment: ChatAttachment) {
        val key = "chat:${attachment.src}"
        if (loadedKey == key && _state.value is AttachmentViewState.Ready) return
        loadedKey = key
        val name = chatAttachmentName(attachment)
        viewModelScope.launch {
            _state.value = AttachmentViewState.Loading
            try {
                val file = withContext(Dispatchers.IO) {
                    val dir = File(context.cacheDir, "chat_attachments").apply { mkdirs() }
                    val destination = File(
                        dir,
                        "${attachment.src.hashCode().toUInt().toString(16)}-${sanitize(name)}",
                    )
                    if (destination.length() == 0L) {
                        val bytes = edupage.downloadChatAttachment(attachment.src)
                            ?: throw IllegalStateException("empty attachment")
                        destination.writeBytes(bytes)
                    }
                    destination
                }
                ready(file, name)
            } catch (e: Exception) {
                Log.e(TAG, "chat download failed for ${attachment.src}: ${e.message}", e)
                _state.value = AttachmentViewState.Error(
                    context.getString(R.string.attachment_download_failed),
                )
            }
        }
    }

    private fun ready(file: File, name: String) {
        if (file.length() == 0L) throw RuntimeException("empty file")
        _state.value = AttachmentViewState.Ready(
            file = file,
            kind = kindOf(name, file),
            name = name,
        )
    }

    fun reset() {
        loadedKey = null
        _state.value = AttachmentViewState.Idle
    }

    /** Hands the downloaded file to an external viewer of the user's choice. */
    fun openExternal() {
        val ready = _state.value as? AttachmentViewState.Ready ?: return
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", ready.file,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeOf(ready.name, ready.kind))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "no activity to open attachment", e)
            Toast.makeText(
                context, R.string.attachment_no_app, Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "attachment" }

    private fun kindOf(name: String, file: File): AttachmentKind {
        val ext = (name.substringAfterLast('.', "") .ifBlank { file.extension }).lowercase()
        return when (ext) {
            in IMAGE_EXTENSIONS -> AttachmentKind.IMAGE
            "pdf" -> AttachmentKind.PDF
            "txt", "csv", "json", "xml", "log", "md", "yml", "yaml", "html", "htm",
            "ini", "properties" -> AttachmentKind.TEXT
            else -> AttachmentKind.OTHER
        }
    }

    private fun mimeOf(name: String, kind: AttachmentKind): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        val fromMap = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        if (!fromMap.isNullOrBlank()) return fromMap
        return when (kind) {
            AttachmentKind.IMAGE -> "image/*"
            AttachmentKind.PDF -> "application/pdf"
            AttachmentKind.TEXT -> "text/plain"
            AttachmentKind.OTHER -> "*/*"
        }
    }
}
