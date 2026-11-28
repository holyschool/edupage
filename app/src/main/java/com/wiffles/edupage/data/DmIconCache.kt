package com.wiffles.edupage.data

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * On-device cache for EduPage group-chat pictures.
 *
 * The pictures sit behind the authenticated EduPage session, so they cannot go through Coil's
 * default loader. Keeping the raw bytes here means a group icon shows up immediately on the next
 * launch instead of flickering in after a network round trip. Files are keyed by chat id plus a
 * hash of the picture URL, so a group that changes its picture gets a fresh file instead of a
 * stale one.
 */
@Singleton
class DmIconCache internal constructor(
    private val root: File,
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(File(context.filesDir, DIR_NAME))

    companion object {
        private const val TAG = "DmIconCache"
        private const val DIR_NAME = "dm_icons"

        /** Small avatars only; keep the directory bounded even for heavy group chatters. */
        private const val MAX_FILES = 200
    }

    private val dir: File
        get() = root.apply { if (!exists()) mkdirs() }

    /** Writes and pruning touch the same directory, so keep them from interleaving. */
    private val writeLock = Any()

    /** Returns the cached picture bytes for [chatId], or `null` when it is not cached. */
    fun read(chatId: Int, url: String): ByteArray? {
        val file = fileFor(chatId, url)
        if (!file.isFile) return null
        return runCatching { file.readBytes() }
            .onFailure { error ->
                Log.w(TAG, "could not read cached icon for chat $chatId: ${error.message}")
                file.delete()
            }
            .getOrNull()
    }

    /** Whether [chatId]'s current picture is already on disk. */
    fun contains(chatId: Int, url: String): Boolean = fileFor(chatId, url).isFile

    /** Stores [bytes] for [chatId], replacing any earlier picture of the same chat. */
    fun write(chatId: Int, url: String, bytes: ByteArray) {
        if (bytes.isEmpty()) return
        val target = fileFor(chatId, url)
        synchronized(writeLock) {
            runCatching {
                val temp = File(dir, "${target.name}.tmp")
                temp.writeBytes(bytes)
                if (target.exists() && !target.delete()) {
                    error("could not replace ${target.name}")
                }
                if (!temp.renameTo(target)) {
                    error("could not move ${temp.name} into place")
                }
                prune(keep = target)
            }.onFailure { error ->
                Log.w(TAG, "could not cache icon for chat $chatId: ${error.message}")
            }
        }
    }

    /** Drops old pictures of [chatId] (a changed group image) and trims the directory. */
    private fun prune(keep: File) {
        val chatPrefix = keep.name.substringBefore('-') + "-"
        dir.listFiles()
            ?.filter { it.isFile && it.name.startsWith(chatPrefix) && it.name != keep.name }
            ?.forEach { it.delete() }

        val files = dir.listFiles()?.filter { it.isFile } ?: return
        if (files.size <= MAX_FILES) return
        files.sortedBy { it.lastModified() }
            .take(files.size - MAX_FILES)
            .forEach { it.delete() }
    }

    private fun fileFor(chatId: Int, url: String): File =
        File(dir, "$chatId-${urlHash(url)}.img")

    private fun urlHash(url: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(url.toByteArray())
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }.take(16)
    }
}