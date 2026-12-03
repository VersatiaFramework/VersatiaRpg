package dev.versatia.rpg.quests.objective

import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.regions.Regions
import dev.versatia.rpg.quests.ConditionProgress
import dev.versatia.rpg.quests.ObjectiveCondition
import dev.versatia.rpg.quests.QuestSettings
import dev.versatia.rpg.quests.QuestValue
import dev.versatia.rpg.quests.QuestsPlugin
import net.kyori.adventure.text.Component
import org.bukkit.entity.Player

/** The condition `region: harbour`: the player stands in that region of the layer `objectives.region-layer` of config.yml. */
@ConditionalOnPlugin("VersatiaRegions")
@LocalBean
internal class RegionCondition(private val regions: Regions, private val settings: QuestSettings) : ObjectiveCondition<String> {
    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register(plugin: QuestsPlugin, registry: ConditionRegistry) = registry.add(plugin, NAME, this)

    override fun read(value: QuestValue) = value[NAME].string()

    override fun progress(player: Player, value: String) =
        ConditionProgress(if (regions.at(player.location).inLayer(settings.regionLayer)?.id == value) 1 else 0, 1)

    override fun describe(value: String): Component = Component.text(value)

    private companion object {
        const val NAME = "region"
    }
}
