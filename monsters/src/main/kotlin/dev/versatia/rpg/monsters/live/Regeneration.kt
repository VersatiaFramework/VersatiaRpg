package dev.versatia.rpg.monsters.live

import dev.versatia.di.LocalBean
import dev.versatia.rpg.monsters.MonsterSettings
import dev.versatia.task.BackgroundTask
import dev.versatia.task.every
import kotlin.math.min
import org.bukkit.attribute.Attribute

/**
 * Gives every hurt monster back a part of its maximum health: its file's `regeneration`, or `regeneration.fraction` of
 * config.yml, every `regeneration.interval`. Each shows a popup of what it regained. Server thread only.
 */
@LocalBean
internal class Regeneration(
    private val settings: MonsterSettings,
    private val live: LiveMonsters,
    private val nameplates: Nameplates,
    private val popups: Popups,
) {
    fun tick() {
        for (monster in live.all.toList()) {
            val entity = monster.entity
            if (!entity.isValid || entity.isDead) continue
            val max = entity.getAttribute(Attribute.MAX_HEALTH)?.value ?: continue
            val missing = max - entity.health
            val amount = max * (monster.type.regeneration ?: settings.regenerationFraction)
            val healed = min(amount, missing)
            if (healed <= 0.0) continue
            entity.health = min(max, entity.health + healed)
            nameplates.update(monster)
            popups.heal(monster, healed)
        }
    }
}

/** Every `regeneration.interval`, lets the monsters regain health. */
internal class RegenerationTask(private val regeneration: Regeneration, private val settings: MonsterSettings) : BackgroundTask {
    override suspend fun run() = every(settings.regenerationInterval) { regeneration.tick() }
}
