package dev.versatia.rpg.quests

import dev.versatia.config.Value
import dev.versatia.di.LocalBean
import org.bukkit.Particle

/** `config.yml` of the data folder, read at start and at every reload. See docs/quests.md. */
@LocalBean
internal class QuestSettings {
    /** How often objectives completed by their conditions alone (`completion: auto`) are checked, in ticks. */
    @Value("objectives.check-interval-ticks")
    var checkIntervalTicks = 20

    /** The layer of VersatiaRegions whose regions the condition `region` names. */
    @Value("objectives.region-layer")
    var regionLayer = "quest-regions"

    /** Particles above the NPC of an active objective, which only the player running it sees. */
    @Value("objectives.marker.enabled")
    var markerEnabled = true

    @Value("objectives.marker.particle")
    var markerParticle = Particle.HAPPY_VILLAGER

    /** How near, in blocks, the player must be to see the particles. */
    @Value("objectives.marker.range")
    var markerRange = 48.0

    /** The distance to the nearest NPC of an active objective, on the action bar. */
    @Value("objectives.action-bar.enabled")
    var actionBarEnabled = true

    /** The journal as a book in the corner of the inventory's crafting grid, besides `/quest`. */
    @Value("journal.crafting-slot")
    var journalCraftingSlot = false
}
