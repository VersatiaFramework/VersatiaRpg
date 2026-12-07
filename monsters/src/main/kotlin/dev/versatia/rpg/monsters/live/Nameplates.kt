package dev.versatia.rpg.monsters.live

import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.rpg.monsters.MonsterSettings
import dev.versatia.rpg.monsters.MonstersPlugin
import dev.versatia.text.arg
import dev.versatia.util.scheduler.runTask
import dev.versatia.util.scheduler.runTaskLater
import io.papermc.paper.event.player.PlayerTrackEntityEvent
import java.util.UUID
import kotlin.math.ceil
import org.bukkit.Color
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Display
import org.bukkit.entity.Entity
import org.bukkit.entity.Mob
import org.bukkit.entity.TextDisplay
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.EntityRegainHealthEvent
import org.bukkit.event.entity.EntityTeleportEvent
import org.bukkit.util.Transformation
import org.joml.AxisAngle4f
import org.joml.Vector3f

/**
 * The text above every monster, the message `nameplate`: its level, its name and, below, a bar of its health, drawn
 * again the tick after it loses or regains health. A name tag shows one line only, so it is a text display riding the
 * monster, `nameplate.offset` blocks above where the model carries a rider.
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
        val text = messages["nameplate"].get(arg("level", monster.level), arg("name", monster.type.name), arg("bar", bar))
        plateOf(monster)?.text(text)
    }

    /** The text display of [monster] riding it; made when it has none, or seated again when a teleport threw it off. */
    private fun plateOf(monster: LiveMonster): TextDisplay? {
        val mob = monster.entity
        if (!mob.isValid) return null
        monster.plate?.takeIf { it.isValid }?.let { plate ->
            if (plate.vehicle !== mob) mob.addPassenger(plate)
            return plate
        }
        val plate = mob.world.spawn(mob.location, TextDisplay::class.java) { display ->
            display.billboard = Display.Billboard.CENTER
            display.alignment = TextDisplay.TextAlignment.CENTER
            display.isPersistent = false
            display.backgroundColor = Color.fromARGB(0, 0, 0, 0)
            display.isShadowed = true
            display.isSeeThrough = false
            display.transformation = Transformation(Vector3f(0f, settings.nameplateOffset.toFloat(), 0f), AxisAngle4f(), Vector3f(1f, 1f, 1f), AxisAngle4f())
        }
        mob.addPassenger(plate)
        monster.plate = plate
        return plate
    }

    /**
     * Takes the text of [monster] away; it is gone or dying. Not at once: a monster leaves the world while the server
     * is still updating the sections of its chunk, which refuses to remove an entity then and complains of it.
     */
    fun remove(monster: LiveMonster) {
        val plate = monster.plate ?: return
        monster.plate = null
        plugin.runTask { plate.remove() }
    }

    /** The players, with the text, whose client is being told again that the text rides its monster, until their window ends. */
    private val relinking = HashSet<Pair<UUID, UUID>>()

    /**
     * A client that meets the text before its monster, as when a player comes to many monsters at once, ignores that the
     * text rides it and leaves the text where it was first seen. Some ticks after a player begins to see either, the text
     * is hidden from them and shown again, which sends the link once both are known.
     */
    @EventHandler
    fun onTrack(event: PlayerTrackEntityEvent) {
        val monster = when (val entity = event.entity) {
            is TextDisplay -> entity.vehicle?.let { live[it] }
            is Mob -> live[entity]
            else -> null
        } ?: return
        val plate = monster.plate ?: return
        val player = event.player
        val key = player.uniqueId to plate.uniqueId
        if (!relinking.add(key)) return
        plugin.runTaskLater(RELINK_TICKS) {
            if (player.isOnline && plate.isValid) {
                player.hideEntity(plugin, plate)
                player.showEntity(plugin, plate)
            }
        }
        // The window outlasts the tracking that showing the text again brings about
        plugin.runTaskLater(RELINK_WINDOW_TICKS) { relinking.remove(key) }
    }

    private companion object {
        /** How long, in ticks, after a player begins to see a monster or its text the text is shown again. */
        const val RELINK_TICKS = 5L

        /** How long, in ticks, a player's text is not shown again once it has been. */
        const val RELINK_WINDOW_TICKS = 100L
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onDamage(event: EntityDamageEvent) = updateLater(event.entity)

    // A teleport may throw off the text riding the monster: the update seats it again
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onTeleport(event: EntityTeleportEvent) = updateLater(event.entity)

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onRegain(event: EntityRegainHealthEvent) = updateLater(event.entity)

    // The event comes before the health changes
    private fun updateLater(entity: Entity) {
        if (live[entity] != null) plugin.runTask { live[entity]?.let(::update) }
    }
}
