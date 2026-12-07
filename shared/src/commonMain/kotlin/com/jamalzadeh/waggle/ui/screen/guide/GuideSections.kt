package com.jamalzadeh.waggle.ui.screen.guide

import androidx.compose.ui.graphics.Color
import com.jamalzadeh.waggle.domain.fieldguide.FieldGuide
import com.jamalzadeh.waggle.domain.fieldguide.GuideEntry
import com.jamalzadeh.waggle.ui.components.BeeRole
import com.jamalzadeh.waggle.ui.theme.HiveColors

/** The themed groups of the Field Guide. Each one has its own colour in the comb. */
internal enum class GuideSection(val title: String, val about: String, val tint: Color) {
    Hive("The Hive", "Your servers and how healthy they are.", HiveColors.Honey),
    Comb("The Comb", "The live readings in every comb cell.", HiveColors.Clover),
    Guard("The Guard", "Guard Bee, the AI, and what keeps it safe.", Color(0xFFA88BFF)),
    Keeping("Beekeeping", "Approvals, reports and settings.", HiveColors.Nectar),
}

// Unknown ids land in Beekeeping, so a new entry still shows up without touching this file.
internal fun sectionOf(id: String): GuideSection = when (id) {
    "apiary", "hive", "vitality", "demo" -> GuideSection.Hive

    "cpu", "memory", "disk", "load", "swap", "services", "containers", "processes",
    "inspection", "flower-patrol", "honey-reserve",
    -> GuideSection.Comb

    "guard-bee", "foragers", "robber", "scent-check", "hive-memory", "capping", "night-watch" -> GuideSection.Guard

    else -> GuideSection.Keeping
}

/** Every entry, ordered so each section sits together in the comb. */
internal val guideEntries: List<GuideEntry> = FieldGuide.all.sortedBy { sectionOf(it.id).ordinal }

internal fun roleFor(id: String): BeeRole = when (id) {
    "guard-bee", "scent-check", "hive-memory", "propolis", "night-watch" -> BeeRole.Guard
    "robber", "services" -> BeeRole.Robber
    "apiary", "hive", "vitality", "kit", "demo" -> BeeRole.Queen
    "foragers", "cpu", "waggle-dance", "containers", "flower-patrol" -> BeeRole.Forager
    else -> BeeRole.Worker
}

internal fun matchesForager(tool: String, name: String, query: String): Boolean {
    val q = query.trim()
    return q.isEmpty() || name.contains(q, ignoreCase = true) || tool.contains(q, ignoreCase = true)
}

internal fun matches(entry: GuideEntry, query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    if (entry.name.contains(q, ignoreCase = true) ||
        entry.inTheHive.contains(q, ignoreCase = true) ||
        entry.onYourServer.contains(q, ignoreCase = true) ||
        sectionOf(entry.id).title.contains(q, ignoreCase = true)
    ) {
        return true
    }
    // Searching for a tool or a forager's name should light up the Forager Bees cell too.
    return entry.id == FieldGuide.Foragers.id && FieldGuide.foragerNames.any { (tool, name) -> matchesForager(tool, name, q) }
}
