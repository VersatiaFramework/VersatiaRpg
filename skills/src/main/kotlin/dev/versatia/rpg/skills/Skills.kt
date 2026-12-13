package dev.versatia.rpg.skills

import kotlin.time.Duration
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

/**
 * The skills of the players, a bean VersatiaRpg-Skills exposes to the plugins started after it; a plugin injects it into
 * a bean carrying `@ConditionalOnPlugin("VersatiaRpg-Skills")`. With VersatiaRpg-Characters the skills, the bar and the
 * cooldowns belong to the character a player plays, else to the player. Server thread only; the events of
 * docs/events.md tell when a skill is granted, revoked or used, and let a plugin add lines to its icon.
 */
interface Skills {
    /** The ids of the skills registered now, in the order their plugins started. */
    val registered: List<String>

    /**
     * The icon of the skill [id] as the bar shows it to [player] when it is ready, whether they know it or not, with the
     * lines listeners of [SkillIconShowEvent][dev.versatia.rpg.skills.event.SkillIconShowEvent] add: for a menu of your
     * own. It is an icon as the bar's are, which VersatiaRpg-Skills takes out of a player's inventory. Fails naming the
     * registered skills when [id] is none of them.
     */
    fun icon(player: Player, id: String): ItemStack

    /**
     * Teaches [player] the skill [id], which takes the first free place of their bar, or none while every place is
     * taken; false when they knew it already. Fails naming the registered skills when [id] is none of them, and when
     * [player] plays no character on a server with VersatiaRpg-Characters.
     */
    fun grant(player: Player, id: String): Boolean

    /** Makes [player] forget the skill [id], whose place on the bar becomes free; false when they did not know it. */
    fun revoke(player: Player, id: String): Boolean

    /** The ids of the skills [player] knows, in the order they learned them; none while they play no character. */
    fun known(player: Player): List<String>

    /** The bar of [player], place by place from the first: the id of the skill on it, null for a free place. */
    fun loadout(player: Player): List<String?>

    /**
     * The hotbar slots of the bar of [player] as they are now: the id of the skill whose icon a slot holds, null where
     * there is none. It differs from [loadout] while a skill before a slot is not
     * [available][SkillAction.available].
     */
    fun shown(player: Player): List<String?>

    /**
     * Puts the skill [id] on [place] of the bar of [player], 0 being the first; the skill on that place takes the place
     * [id] had, or none. False when [player] does not know [id]; fails when [place] is no place of the bar.
     */
    fun place(player: Player, id: String, place: Int): Boolean

    /**
     * Uses the skill [id] for [player] as picking its slot does, with the same checks, messages and events, whether the
     * player holds Shift or not; true when it was used. Fails naming the registered skills when [id] is none of them.
     */
    fun use(player: Player, id: String): Boolean

    /**
     * Makes the skill [id] of [player] cool down for [duration] from now, whatever was left: after a change of weapon,
     * say. [Duration.ZERO] makes it ready at once. False when [player] does not know [id].
     */
    fun cooldown(player: Player, id: String, duration: Duration): Boolean

    /**
     * Makes the icons on the bar of [player] anew, after something the listeners of
     * [SkillIconShowEvent][dev.versatia.rpg.skills.event.SkillIconShowEvent] add to them has changed, such as a
     * proficiency of the server's own.
     */
    fun refresh(player: Player)
}
