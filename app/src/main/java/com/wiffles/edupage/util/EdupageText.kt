package com.wiffles.edupage.util

/**
 * EduPage embeds user mentions as opaque `{#123}` tokens in timeline and chat text.
 * They mean nothing outside the web client, so strip them before showing a preview or
 * sending a push notification.
 */
private val MENTION_TOKEN = Regex("\\{#\\d+\\}")
private val WHITESPACE = Regex("\\s+")

/** Removes `{#id}` mention tokens and collapses the whitespace they leave behind. */
fun String.cleanEdupageMentions(): String =
    replace(MENTION_TOKEN, " ")
        .replace(WHITESPACE, " ")
        .trim()

/** Same as [cleanEdupageMentions] but keeps line breaks, for multi-line message bodies. */
fun String.cleanEdupageMentionsMultiline(): String =
    replace(MENTION_TOKEN, " ")
        .replace(Regex(" {2,}"), " ")
        .trim()

private val COMBINING_MARKS = Regex("\\p{Mn}+")

/**
 * Case- and diacritic-insensitive form used for name search, so "tomas" matches
 * "Tomáš" and "zazvorka" matches "Zázvorka".
 */
fun String.foldForSearch(): String =
    java.text.Normalizer.normalize(this, java.text.Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .lowercase()
        .trim()