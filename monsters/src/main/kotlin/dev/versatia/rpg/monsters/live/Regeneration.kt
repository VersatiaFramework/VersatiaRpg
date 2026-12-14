package dev.versatia.rpg.monsters.live

import dev.versatia.di.LocalBean
import dev.versatia.rpg.monsters.link.CombatLink
import dev.versatia.rpg.monsters.link.NoCombat
import dev.versatia.rpg.monsters.MonsterSettings
import dev.versatia.task.BackgroundTask
import dev.versatia.task.every
import kotlin.math.min
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Player

/**
 * Gives every hurt monster back a part of its maximum health: its file's `regeneration`, or `regeneration.fraction` of
 * config.yml, every `regeneration.interval`, at the pace of combat mode while the player it targets is in it. Server thread only.
 */
@LocalBean
internal class Regeneration(
    private val settings: MonsterSettings,
    private val live: LiveMonsters,
    private val nameplates: Nameplates,
    private val combat: CombatLink = NoCombat,
) {
    fun tick() {
        for (monster in live.all.toList()) {
            val entity = monster.entity
            if (!entity.isValid || entity.isDead) continue
            val max = entity.getAttribute(Attribute.MAX_HEALTH)?.value ?: continue
            val missing = max - entity.health
            val amount = max * (monster.type.regeneration ?: settings.regenerationFraction) * combat.regenerationPace(entity.target as? Player)
            val healed = min(amount, missing)
            if (healed <= 0.0) continue
            entity.health = min(max, entity.health + healed)
            nameplates.update(monster)
        }
    }
}

/** Every `regeneration.interval`, lets the monsters regain health. */
internal class RegenerationTask(private val regeneration: Regeneration, private val settings: MonsterSettings) : BackgroundTask {
    override suspend fun run() = every(settings.regenerationInterval) { regeneration.tick() }
}
