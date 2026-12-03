package dev.versatia.rpg.skills.regions

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.regions.Regions
import dev.versatia.regions.value
import dev.versatia.rpg.skills.event.SkillUseEvent
import dev.versatia.rpg.skills.registry.SkillArgument
import dev.versatia.rpg.skills.registry.SkillRegistry
import dev.versatia.text.arg
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener

/**
 * With VersatiaRegions on the server: no skill is used where the innermost region setting `skills` sets it to false.
 * Denied at the lowest priority, so that a server's glue may lift it through the event.
 */
@ConditionalOnPlugin("VersatiaRegions")
@LocalBean
internal class RegionRule(private val regions: Regions, private val registry: SkillRegistry, private val messages: Messages) : Listener {
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    fun onUse(event: SkillUseEvent) {
        if (regions.at(event.player.location).value<Boolean>(KEY) != false) return
        val skill = registry[event.id] ?: return
        event.deny(messages["region"].get(arg("skill", SkillArgument(skill))))
    }

    companion object {
        /** The key of regions.yml that forbids skills in a region (false) or allows them again in a region inside it (true). */
        const val KEY = "skills"
    }
}
