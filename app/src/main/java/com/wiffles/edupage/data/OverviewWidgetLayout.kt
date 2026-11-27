package com.wiffles.edupage.data

import java.util.Locale

/** Every card that can appear on the Overview page, in the order they are listed by default. */
enum class OverviewWidget(val key: String) {
    PREPARE("prepare"),
    TIMETABLE("timetable"),
    GRADES("grades"),
    HOMEWORK("homework"),
    MESSAGES("messages"),
    EVENTS("events"),
    MEALS("meals"),
    QUICK_ACTIONS("quick_actions"),
    AI_STUDY("ai_study"),

    /** Calendar strip of upcoming exams and school events. Optional, never on by default. */
    UPCOMING("upcoming");

    companion object {
        fun fromKey(key: String?): OverviewWidget? = entries.firstOrNull { it.key == key }
    }
}

/** One Overview widget plus the user's preferred visual scale. */
data class OverviewWidgetConfig(
    val widget: OverviewWidget,
    val scale: Float = 1f,
) {
    val safeScale: Float
        get() = scale.coerceIn(MIN_SCALE, MAX_SCALE)

    companion object {
        const val MIN_SCALE = 0.85f
        const val MAX_SCALE = 1.25f
        const val STEP = 0.05f
    }
}

/**
 * Serialises the Overview widget order/scale into one preference string. The format is
 * `key:scale,key:scale,…`, which stays readable and tolerant of hand-edited backups.
 */
object OverviewWidgetLayout {
    /** Every widget except [OverviewWidget.UPCOMING], which the user opts into explicitly. */
    val DEFAULT: List<OverviewWidgetConfig> =
        OverviewWidget.entries
            .filter { it != OverviewWidget.UPCOMING }
            .map { OverviewWidgetConfig(it) }

    fun decode(raw: String?): List<OverviewWidgetConfig> {
        // A null preference means "never edited": start from the default order. Once the user
        // has saved a layout we honour it exactly, including removals, otherwise deleting a
        // widget would reappear the next time preferences are read.
        if (raw == null) return DEFAULT
        if (raw.isBlank()) return emptyList()
        val parsed = raw.split(",").mapNotNull { part ->
            val bits = part.split(":", limit = 2)
            val widget = OverviewWidget.fromKey(bits.getOrNull(0)?.trim()) ?: return@mapNotNull null
            val scale = bits.getOrNull(1)?.trim()?.toFloatOrNull() ?: 1f
            OverviewWidgetConfig(widget, scale)
        }.distinctBy { it.widget }
        return parsed.ifEmpty { DEFAULT }
    }

    fun encode(layout: List<OverviewWidgetConfig>): String =
        layout.joinToString(",") { config ->
            val scale = String.format(Locale.US, "%.2f", config.safeScale)
            "${config.widget.key}:$scale"
        }
}