package com.wiffles.edupage.data

/**
 * Every action that can appear in the Overview "Quick actions" card, in the order
 * the card lists them.
 */
enum class OverviewQuickAction(val key: String) {
    COMPOSE("compose"),
    HOMEWORK("homework"),
    TIMETABLE("timetable"),
    GRADES("grades"),
    EVENTS("events"),
    NEWS("news"),
    PHOTOS("photos"),
    DMS("dms"),
    CURRICULUM("curriculum"),
    MEALS("meals");

    companion object {
        fun fromKey(key: String?): OverviewQuickAction? =
            entries.firstOrNull { it.key == key }
    }
}

/**
 * Serialises the enabled quick actions into one preference string (`key,key,…`).
 * A null preference means "never edited": every action is enabled, so a fresh
 * install still shows the full card.
 */
object OverviewQuickActionsLayout {
    val DEFAULT: Set<OverviewQuickAction> = OverviewQuickAction.entries.toSet()

    fun decode(raw: String?): Set<OverviewQuickAction> {
        if (raw == null) return DEFAULT
        if (raw.isBlank()) return emptySet()
        return raw.split(",")
            .mapNotNull { OverviewQuickAction.fromKey(it.trim()) }
            .toSet()
    }

    fun encode(actions: Set<OverviewQuickAction>): String =
        OverviewQuickAction.entries
            .filter { it in actions }
            .joinToString(",") { it.key }
}