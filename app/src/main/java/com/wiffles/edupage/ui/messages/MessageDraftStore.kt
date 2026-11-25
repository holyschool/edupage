package com.wiffles.edupage.ui.messages

import android.content.Context

/**
 * Tiny persistence layer for the new-message composer.
 *
 * The composer lives in a dialog backed by `remember` state, so anything the user types is gone
 * the moment the sheet is dismissed. This keeps the body (and the important flag) in
 * SharedPreferences and restores it the next time the composer opens. Attachments are not
 * persisted: the upload reference is already consumed server-side and re-attaching it would
 * duplicate files.
 */
internal class MessageDraftStore(context: Context) {

    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    var body: String
        get() = prefs.getString(KEY_BODY, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_BODY, value).apply()

    var isImportant: Boolean
        get() = prefs.getBoolean(KEY_IMPORTANT, false)
        set(value) = prefs.edit().putBoolean(KEY_IMPORTANT, value).apply()

    val hasDraft: Boolean
        get() = body.isNotBlank()

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val FILE_NAME = "message_composer_draft"
        const val KEY_BODY = "body"
        const val KEY_IMPORTANT = "important"
    }
}