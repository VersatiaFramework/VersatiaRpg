package dev.versatia.rpg.skills

import kotlin.time.Duration
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player

/**
 * What a [Skill] does. VersatiaRpg-Skills calls [use] on the server thread when the player picks the skill's slot, or a
 * plugin calls [Skills.use], once nothing keeps the skill from being used: it is ready, and no listener of
 * [SkillUseEvent][dev.versatia.rpg.skills.event.SkillUseEvent] denied it. Its cooldown starts right after.
 */
interface SkillAction {
    /** How long the skill cools down after each use, unless a listener of `SkillUseEvent` changes it for one use. */
    val cooldown: Duration

    /**
     * Uses the skill for the player of [use]. It hurts others with [SkillUse.hit], as the player, so that PvP and the
     * rules of protection plugins apply by themselves, and a hit puts the player into combat mode of VersatiaRpg-Combat
     * as any hit does; a skill that hurts nobody starts none.
     */
    fun use(use: SkillUse)
}

/** One use of a skill: [player] uses the skill [id] at [level], 1 unless a listener of `SkillUseEvent` set another. */
interface SkillUse {
    val player: Player
    val id: String
    val level: Int

    /**
     * Hurts [target] by [amount] as [player], as `target.damage(amount, player)` does, and answers whether the hit
     * landed: true when nothing stopped it, neither vanilla (the pvp game rule, invulnerability, a creature still
     * shielded by a hit a moment before) nor a plugin (a protected region of WorldGuard, an ally in a guild), which the
     * damage event shows once every plugin has had its say. Server thread only, also after [SkillAction.use] has
     * returned, from a task the skill started.
     */
    fun hit(target: LivingEntity, amount: Double): Boolean
}
