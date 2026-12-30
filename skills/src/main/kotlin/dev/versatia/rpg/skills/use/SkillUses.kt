package dev.versatia.rpg.skills.use

import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.rpg.skills.bar.SkillBar
import dev.versatia.rpg.skills.bar.secondsOf
import dev.versatia.rpg.skills.config.SkillSettings
import dev.versatia.rpg.skills.event.SkillUseEvent
import dev.versatia.rpg.skills.event.SkillUsedEvent
import dev.versatia.rpg.skills.registry.SkillArgument
import dev.versatia.rpg.skills.registry.SkillRegistry
import dev.versatia.rpg.skills.store.SkillSets
import dev.versatia.text.arg
import java.time.Instant
import java.util.logging.Level
import java.util.logging.Logger
import kotlin.time.toJavaDuration
import net.kyori.adventure.text.Component
import org.bukkit.entity.Player
import org.bukkit.util.BoundingBox

/** A use of a skill, from its slot on the bar or from code: the checks, the event, the skill itself, its cooldown. */
@LocalBean
internal class SkillUses(
    private val registry: SkillRegistry,
    private val sets: SkillSets,
    private val bar: SkillBar,
    private val messages: Messages,
    private val logger: Logger,
    private val hits: Hits,
    private val settings: SkillSettings,
) {
    /** Uses the skill [id] for [player], telling them why when it cannot be used now; true when it was used. */
    fun use(player: Player, id: String): Boolean {
        val skill = registry[id] ?: return false
        val owner = sets.ownerOf(player) ?: return false
        val known = sets.of(player)?.get(id) ?: return false
        // Its icon may still be on the bar for a moment after what it needs was put away
        if (!skill.action.available(player)) {
            bar.refresh(player)
            return false
        }
        val now = Instant.now()
        val skillArgument = arg("skill", SkillArgument(skill))
        known.left(now)?.let { left ->
            messages["cooling-down"].send(player, skillArgument, arg("seconds", secondsOf(left)))
            return false
        }
        val places = skill.look.places
        val place = when {
            !(places.underwater ?: settings.useUnderwater) && player.breathesWater() -> "underwater"
            !(places.inAir ?: settings.useInAir) && player.isInAir() -> "in-air"
            else -> null
        }
        if (place != null) {
            messages[place].send(player, skillArgument)
            return false
        }
        val event = SkillUseEvent(player, id, 1, skill.action.cooldown)
        if (!event.callEvent()) {
            val reason = event.reason ?: messages["use-denied"].get(skillArgument)
            if (reason != Component.empty()) player.sendMessage(reason)
            return false
        }
        try {
            skill.action.use(SkillUseImpl(player, id, event.level, hits))
        } catch (e: RuntimeException) {
            logger.log(Level.SEVERE, "The skill \"$id\" of ${skill.owner} failed for ${player.name}", e)
            return false
        }
        if (event.cooldown.isPositive()) sets.update(player, owner) { it.cooled(id, now.plus(event.cooldown.toJavaDuration())) }
        bar.refresh(player)
        SkillUsedEvent(player, id, event.level).callEvent()
        return true
    }

    /** Whether the player is under water as their air bar shows it: their eyes in water, or their air not full yet. */
    private fun Player.breathesWater() = remainingAir < maximumAir || isUnderWater

    /** Whether the player is in the air: standing on nothing, as the server sees them, and neither swimming, climbing nor riding. */
    private fun Player.isInAir(): Boolean {
        if (isInWater || isInLava || isClimbing || isInsideVehicle) return false
        val box = boundingBox
        return !world.hasCollisionsIn(BoundingBox(box.minX, box.minY - GROUND, box.minZ, box.maxX, box.minY, box.maxZ))
    }

    private companion object {
        /** How far below their feet a player standing on the ground touches it. */
        const val GROUND = 0.05
    }
}
