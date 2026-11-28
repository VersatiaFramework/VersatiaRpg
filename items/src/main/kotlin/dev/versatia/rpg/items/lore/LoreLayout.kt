package dev.versatia.rpg.items.lore

import dev.versatia.rpg.items.config.LoreEntry
import net.kyori.adventure.text.Component

/**
 * The lines of a lore laid out by [order]: each part with lines under its header, parts without lines left out with
 * their header. A space is an empty line only between a part with lines above it and one below it, and never next to a
 * force-space, which is an empty line wherever it stands.
 */
internal fun layOut(order: List<LoreEntry>, header: (String) -> List<Component>, lines: (String) -> List<Component>): List<Component> {
    val result = ArrayList<Component>()
    var space = false
    var forced = false
    for (entry in order) {
        when (entry) {
            is LoreEntry.Part -> {
                val part = lines(entry.id)
                if (part.isEmpty()) continue
                if (space && !forced && result.isNotEmpty()) result += Component.empty()
                result += header(entry.id)
                result += part
                space = false
                forced = false
            }
            LoreEntry.Space -> space = true
            LoreEntry.ForceSpace -> {
                result += Component.empty()
                space = false
                forced = true
            }
        }
    }
    return result
}
