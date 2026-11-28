package dev.versatia.rpg.skills.bar

import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.rpg.skills.combat.CombatLink
import dev.versatia.rpg.skills.combat.NoCombat
import dev.versatia.rpg.skills.config.OutOfCombat
import dev.versatia.rpg.skills.config.SkillSettings
import dev.versatia.rpg.skills.registry.SkillArgument
import dev.versatia.rpg.skills.registry.SkillRegistry
import dev.versatia.rpg.skills.use.SkillUses
import dev.versatia.text.arg
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerItemHeldEvent

/**
 * Picking a slot that shows a skill, with its key or the mouse wheel alike, never moves the hand there: it uses the
 * skill, except out of combat mode under `out-of-combat: sneak` while the player does not hold Shift, which the action
 * bar then says. Every other slot is picked as ever.
 */
@LocalBean
internal class BarKeys(
    private val icons: SkillIcons,
    private val registry: SkillRegistry,
    private val uses: SkillUses,
    private val settings: SkillSettings,
    private val messages: Messages,
    private val combat: CombatLink = NoCombat,
) : Listener {
    @EventHandler(ignoreCancelled = true)
    fun onHeld(event: PlayerItemHeldEvent) {
        val player = event.player
        val id = icons.skillOf(player.inventory.getItem(event.newSlot)) ?: return
        event.isCancelled = true
        if (settings.outOfCombat == OutOfCombat.ALWAYS || player.isSneaking || combat.isInCombat(player)) uses.use(player, id)
        else registry[id]?.let { player.sendActionBar(messages["sneak-to-use"].get(arg("skill", SkillArgument(it)))) }
    }
}
