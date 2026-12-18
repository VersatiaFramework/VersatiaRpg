package dev.versatia.rpg.combat.indicator

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.rpg.combat.config.CombatSettings
import dev.versatia.text.arg
import dev.versatia.util.scheduler.runTask
import dev.versatia.util.scheduler.runTaskLater
import java.util.Locale
import kotlin.math.pow
import kotlin.random.Random
import net.kyori.adventure.text.Component
import org.bukkit.Color
import org.bukkit.entity.ArmorStand
import org.bukkit.entity.Display
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.entity.TextDisplay
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.plugin.Plugin
import org.bukkit.tag.DamageTypeTags
import org.bukkit.util.Transformation
import org.joml.AxisAngle4f
import org.joml.Vector3f

/**
 * The text that floats up from the centre of a creature's hitbox and fades: the whole damage of a blow a player dealt it, a creature
 * or another player, whatever it had left, times `indicators.scale`, `indicator.damage`, in another colour for a critical blow (`indicator.critical`), one that ignores
 * armour (`indicator.piercing`) and one that is both (`indicator.critical-piercing`). An indicator is a text display
 * that lives `indicators.lifetime-ticks` and is never saved with the world. Health regained shows nothing.
 */
@LocalBean
internal class Indicators(
    private val plugin: Plugin,
    private val messages: Messages,
    private val settings: CombatSettings,
) : Listener {
    private val shown = HashSet<TextDisplay>()

    private class Flag(val event: EntityDamageByEntityEvent, val critical: Boolean, val piercing: Boolean)

    private var flagged: Flag? = null

    /** What a plugin says of the blow of [event]: it counts for that event alone. */
    fun flag(event: EntityDamageByEntityEvent, critical: Boolean, piercing: Boolean) {
        flagged = Flag(event, critical, piercing)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onDamage(event: EntityDamageByEntityEvent) {
        val flag = flagged?.takeIf { it.event === event }
        flagged = null
        if (!settings.indicators) return
        val victim = event.entity as? LivingEntity ?: return
        if (victim is ArmorStand) return
        val attacker = when (val damager = event.damager) {
            is Player -> damager
            is Projectile -> damager.shooter as? Player
            else -> null
        } ?: return
        if (!attacker.isValid) return
        val dealt = event.finalDamage * settings.indicatorScale
        if (dealt < minShown()) return
        // A plugin that flags its blows works out its own critical ones: vanilla's (an arrow of a full draw) counts for no flagged blow
        val critical = flag?.critical ?: event.isCritical
        val piercing = DamageTypeTags.BYPASSES_ARMOR.isTagged(event.damageSource.damageType) || flag?.piercing == true
        val key = when {
            critical && piercing -> "indicator.critical-piercing"
            critical -> "indicator.critical"
            piercing -> "indicator.piercing"
            else -> "indicator.damage"
        }
        show(victim, messages[key].get(arg("amount", amount(dealt))))
    }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun removeAll() {
        shown.toList().forEach { it.remove() }
        shown.clear()
    }

    private fun show(victim: LivingEntity, text: Component) {
        if (!victim.isValid) return
        val at = victim.location.apply {
            x += Random.nextDouble(-SCATTER, SCATTER)
            y = victim.boundingBox.centerY
            z += Random.nextDouble(-SCATTER, SCATTER)
        }
        val lifetime = settings.indicatorLifetimeTicks
        val indicator = victim.world.spawn(at, TextDisplay::class.java) { display ->
            display.text(text)
            display.billboard = Display.Billboard.CENTER
            display.isPersistent = false
            display.backgroundColor = Color.fromARGB(0, 0, 0, 0)
            display.isShadowed = true
            display.isSeeThrough = false
            display.viewRange = VIEW_RANGE
        }
        shown += indicator
        // The rise is animated by the client: it takes the new transformation over the duration set before it
        plugin.runTask {
            if (!indicator.isValid) return@runTask
            indicator.interpolationDelay = 0
            indicator.interpolationDuration = lifetime
            indicator.transformation = Transformation(Vector3f(0f, settings.indicatorRise.toFloat(), 0f), AxisAngle4f(), Vector3f(1f, 1f, 1f), AxisAngle4f())
        }
        plugin.runTaskLater(lifetime + 2L) {
            shown -= indicator
            indicator.remove()
        }
    }

    private fun amount(value: Double) = String.format(Locale.ROOT, "%.${settings.indicatorDecimals}f", value)

    /** The least amount, as shown (scale applied), that reads as more than zero with the places shown. */
    private fun minShown() = 0.5 / 10.0.pow(settings.indicatorDecimals)

    private companion object {
        /** How far, in blocks, to either side of the centre of its hitbox an indicator may start. */
        const val SCATTER = 0.3

        /** How far, as a part of the usual view range of a display, players see an indicator from. */
        const val VIEW_RANGE = 0.5f
    }
}
