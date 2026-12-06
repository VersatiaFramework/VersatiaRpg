package dev.versatia.rpg.monsters.live

import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.rpg.monsters.MonsterSettings
import dev.versatia.rpg.monsters.MonstersPlugin
import dev.versatia.text.arg
import dev.versatia.util.scheduler.runTask
import kotlin.math.ceil
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Entity
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.EntityRegainHealthEvent

/**
 * The name above every monster, the message `nameplate`: its level, its name and a bar of its health, drawn again the
 * tick after it loses or regains health.
 */
@LocalBean
internal class Nameplates(
    private val plugin: MonstersPlugin,
    private val messages: Messages,
    private val settings: MonsterSettings,
    private val live: LiveMonsters,
) : Listener {
    fun update(monster: LiveMonster) {
        val entity = monster.entity
        val max = entity.getAttribute(Attribute.MAX_HEALTH)?.value ?: monster.stats.health
        val health = if (entity.isDead) 0.0 else entity.health
        val length = settings.barLength.coerceAtLeast(1)
        val full = if (health <= 0.0 || max <= 0.0) 0 else ceil(health / max * length).toInt().coerceIn(1, length)
        val bar = messages["nameplate-bar"].get(arg("full", settings.barFull.repeat(full)), arg("lost", settings.barLost.repeat(length - full)))
        entity.customName(messages["nameplate"].get(arg("level", monster.level), arg("name", monster.type.name), arg("bar", bar)))
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onDamage(event: EntityDamageEvent) = updateLater(event.entity)

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onRegain(event: EntityRegainHealthEvent) = updateLater(event.entity)

    // The event comes before the health changes
    private fun updateLater(entity: Entity) {
        if (live[entity] != null) plugin.runTask { live[entity]?.let(::update) }
    }
}
