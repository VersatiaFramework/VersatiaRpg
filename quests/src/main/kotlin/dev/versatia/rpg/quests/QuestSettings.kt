package dev.versatia.rpg.quests

import dev.versatia.config.Value
import dev.versatia.di.LocalBean

/** `config.yml` of the data folder, read at start and at every reload. See docs/quests.md. */
@LocalBean
internal class QuestSettings {
    /** How often objectives completed by their conditions alone (`completion: auto`) are checked, in ticks. */
    @Value("objectives.check-interval-ticks")
    var checkIntervalTicks = 20

    /** The layer of VersatiaRegions whose regions the condition `region` names. */
    @Value("objectives.region-layer")
    var regionLayer = "quest-regions"
}
