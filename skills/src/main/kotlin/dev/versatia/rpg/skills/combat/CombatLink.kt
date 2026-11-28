package dev.versatia.rpg.skills.combat

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.rpg.combat.Combat
import org.bukkit.entity.Player

/** What Skills needs of VersatiaRpg-Combat: a bean with that plugin on the server, [NoCombat] without it. */
internal interface CombatLink {
    fun isInCombat(player: Player): Boolean
}

/** Without VersatiaRpg-Combat on the server: nobody is in combat mode. */
internal object NoCombat : CombatLink {
    override fun isInCombat(player: Player) = false
}

@ConditionalOnPlugin("VersatiaRpg-Combat")
@LocalBean
internal class CombatBridge(private val combat: Combat) : CombatLink {
    override fun isInCombat(player: Player) = combat.isInCombat(player)
}
