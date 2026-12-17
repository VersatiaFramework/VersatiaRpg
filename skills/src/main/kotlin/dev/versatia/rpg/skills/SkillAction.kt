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

    /**
     * Whether [player] holds what the skill needs, such as a weapon of the right kind. While they do not, the icon of
     * the ready skill shows its `unusable-model`, if it names one. It changes the look only: keeping the skill from
     * being used, with a reason the player reads, stays with a listener of `SkillUseEvent`. Asked on the server thread
     * several times a second for every player who has the skill, so it only reads.
     */
    fun equipped(player: Player) = true

    /**
     * Whether [player] has what using the skill costs now, such as its energy. While they do not, the icon of the ready
     * skill shows its `unaffordable-model`, if it names one, unless its `unusable-model` shows already. It changes the
     * look only: keeping the skill from being used, with a reason the player reads, stays with a listener of
     * `SkillUseEvent`. Asked as [equipped] is, so it only reads.
     */
    fun affordable(player: Player) = true

    /**
     * Whether the skill is switched on for [player]: a passive skill, which the player switches on and off by using it,
     * answers so, and has a [cooldown] of zero. While it is on, its icon shows its `active-model`, if it names one. It
     * changes the look only: what being on does, and when it ends, is the skill's own. Asked as [equipped] is, so it only
     * reads.
     */
    fun active(player: Player) = false

    /**
     * Whether the bar shows the skill to [player] now, such as one of a shield they do not carry. While it answers
     * `false`, the icon leaves the bar, the skills after it move up, and the skill cannot be used; that the player knows
     * it, its place and its cooldown stay. Asked as [equipped] is, so it only reads.
     */
    fun available(player: Player) = true

    /**
     * How full the charge of the skill is for [player], from 0 to 1, for a skill that charges as its player plays (by
     * blocking blows, say) instead of cooling down for a while; null, the default, for a skill without one. While the
     * charge is below 1 the icon shows the skill's cooldown look, or its active look while it is switched on, with a bar
     * under it that fills with the charge, the bar a damaged tool shows; a full charge shows the ready look, glinting.
     * It changes the look only: keeping the skill from being used before it is full, with a reason the player reads,
     * stays with a listener of `SkillUseEvent`. Asked as [equipped] is, so it only reads.
     */
    fun charge(player: Player): Double? = null

    /**
     * How long what the last use of the skill started (a buff, a stance, a dance) still lasts for [player]; null, the
     * default, once it is over and for a skill whose use is over at once. While it lasts the icon shows the skill's active
     * look, its count the seconds left, rounded up; then the bar under the cooldown look fills as the rest of the
     * cooldown passes. It changes the look only. Asked as [equipped] is, so it only reads.
     */
    fun lasting(player: Player): Duration? = null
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
