package dev.versatia.rpg.monsters.live

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.rpg.monsters.MonsterSettings
import dev.versatia.rpg.monsters.MonstersPlugin
import dev.versatia.text.arg
import dev.versatia.util.scheduler.runTask
import dev.versatia.util.scheduler.runTaskLater
import java.util.Locale
import kotlin.math.min
import kotlin.random.Random
import net.kyori.adventure.text.Component
import org.bukkit.Color
import org.bukkit.entity.Display
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.entity.TextDisplay
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.tag.DamageTypeTags
import org.bukkit.util.Transformation
import org.joml.AxisAngle4f
import org.joml.Vector3f

/**
 * The text that floats up from a monster and fades: the damage a player dealt it, `popup.damage` (`popup.damage-special`
 * for a critical blow or one that ignores armour), and the health it regained, `popup.heal`. A popup is a text display
 * that lives `popups.lifetime-ticks` and is never saved with the world.
 */
@LocalBean
internal class Popups(
    private val plugin: MonstersPlugin,
    private val messages: Messages,
    private val settings: MonsterSettings,
    private val live: LiveMonsters,
) : Listener {
    private val shown = HashSet<TextDisplay>()

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onDamage(event: EntityDamageByEntityEvent) {
        if (!settings.popups) return
        val monster = live[event.entity] ?: return
        val attacker = when (val damager = event.damager) {
            is Player -> damager
            is Projectile -> damager.shooter as? Player
            else -> null
        } ?: return
        if (!attacker.isValid) return
        // The health only falls after the event: a blow that kills shows what was left to take
        val dealt = min(event.finalDamage, monster.entity.health)
        val special = event.isCritical || DamageTypeTags.BYPASSES_ARMOR.isTagged(event.damageSource.damageType)
        if (dealt >= MIN_SHOWN) show(monster, messages[if (special) "popup.damage-special" else "popup.damage"].get(arg("amount", amount(dealt))))
    }

    /** Shows that [monster] regained [healed] health. */
    fun heal(monster: LiveMonster, healed: Double) {
        if (settings.popups && healed >= MIN_SHOWN) show(monster, messages["popup.heal"].get(arg("amount", amount(healed))))
    }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun removeAll() {
        shown.toList().forEach { it.remove() }
        shown.clear()
    }

    private fun show(monster: LiveMonster, text: Component) {
        val entity = monster.entity
        if (!entity.isValid) return
        val at = entity.location.apply {
            x += Random.nextDouble(-SCATTER, SCATTER)
            y = entity.boundingBox.maxY + START
            z += Random.nextDouble(-SCATTER, SCATTER)
        }
        val lifetime = settings.popupLifetimeTicks
        val popup = entity.world.spawn(at, TextDisplay::class.java) { display ->
            display.text(text)
            display.billboard = Display.Billboard.CENTER
            display.isPersistent = false
            display.backgroundColor = Color.fromARGB(0, 0, 0, 0)
            display.isShadowed = true
            display.isSeeThrough = false
            display.viewRange = VIEW_RANGE
        }
        shown += popup
        // The rise is animated by the client: it takes the new transformation over the duration set before it
        plugin.runTask {
            if (!popup.isValid) return@runTask
            popup.interpolationDelay = 0
            popup.interpolationDuration = lifetime
            popup.transformation = Transformation(Vector3f(0f, settings.popupRise.toFloat(), 0f), AxisAngle4f(), Vector3f(1f, 1f, 1f), AxisAngle4f())
        }
        plugin.runTaskLater(lifetime + 2L) {
            shown -= popup
            popup.remove()
        }
    }

    private fun amount(value: Double) = String.format(Locale.ROOT, "%.2f", value)

    private companion object {
        /** The least amount, in health, worth a popup: anything less reads as 0.00. */
        const val MIN_SHOWN = 0.005

        /** How far, in blocks, a popup starts above the top of its monster, and how far to either side it may start. */
        const val START = 0.6
        const val SCATTER = 0.3

        /** How far, as a part of the usual view range of a display, players see a popup from. */
        const val VIEW_RANGE = 0.5f
    }
}
