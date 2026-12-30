package dev.versatia.rpg.combat.dodge

import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.rpg.combat.CombatModes
import dev.versatia.rpg.combat.config.CombatSettings
import dev.versatia.rpg.combat.event.DodgeEvent
import dev.versatia.rpg.combat.event.DodgedEvent
import java.time.Instant
import java.util.UUID
import kotlin.time.toJavaDuration
import net.kyori.adventure.text.Component
import org.bukkit.GameMode
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerToggleSneakEvent
import org.bukkit.util.BoundingBox

/**
 * A dodge: a player who presses sneak while holding a movement key leaps that way, as `dodge` of config.yml says, in
 * combat mode alone by default, further for a faster player ([DodgeSpeed]). Sneak pressed without a movement key is
 * plain sneaking. Server thread only.
 */
@LocalBean
internal class Dodges(private val modes: CombatModes, private val settings: CombatSettings, private val messages: Messages) : Listener {
    private val ready = HashMap<UUID, Instant>()

    @EventHandler(ignoreCancelled = true)
    fun onSneak(event: PlayerToggleSneakEvent) {
        val player = event.player
        if (!event.isSneaking || !mayDodge(player)) return
        val direction = DodgeDirections.of(player.currentInput, player.location.yaw) ?: return
        val strength = settings.dodgeStrength * if (settings.dodgeScalesWithSpeed) DodgeSpeed.of(player) else 1.0
        val dodge = DodgeEvent(player, direction, strength, settings.dodgeLift)
        if (!dodge.callEvent()) {
            val reason = dodge.reason ?: messages["dodge-denied"].get()
            if (reason != Component.empty()) player.sendMessage(reason)
            return
        }
        val velocity = dodge.direction.setY(0).normalize().multiply(dodge.strength).setY(dodge.lift)
        player.velocity = velocity
        ready[player.uniqueId] = Instant.now().plus(settings.dodgeCooldown.toJavaDuration())
        DodgedEvent(player, velocity.clone()).callEvent()
    }

    private fun mayDodge(player: Player) = settings.dodge &&
        player.gameMode != GameMode.SPECTATOR &&
        !player.isFlying && !player.isGliding && !player.isSwimming && !player.isRiptiding && !player.isInsideVehicle &&
        (settings.dodgeInAir || player.standsOnGround()) &&
        (!settings.dodgeOnlyInCombat || modes.isInCombat(player)) &&
        ready[player.uniqueId]?.isAfter(Instant.now()) != true

    /** Whether a block or another solid thing lies right under the player's feet; the client's own flag is theirs to fake. */
    private fun Player.standsOnGround() =
        boundingBox.let { world.hasCollisionsIn(BoundingBox(it.minX, it.minY - GROUND, it.minZ, it.maxX, it.minY, it.maxZ)) }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onQuit(event: PlayerQuitEvent) {
        ready.remove(event.player.uniqueId)
    }

    private companion object {
        const val GROUND = 0.05
    }
}
