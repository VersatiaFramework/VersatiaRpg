package dev.versatia.rpg.skills.event

import kotlin.time.Duration
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.Component
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.event.Cancellable
import org.bukkit.event.Event
import org.bukkit.event.HandlerList

/**
 * A skill event another plugin may [deny]: what it announces does not happen, and the player reads [reason], a whole
 * sentence from the denying plugin's messages, or VersatiaRpg-Skills' own sentence when a plugin cancels the event
 * without one. All events: docs/events.md.
 */
abstract class DeniableSkillEvent(val player: Player) : Event(), Cancellable {
    private var cancelled = false

    /** Why it was denied; null while it is not, or when a plugin cancelled it without a reason. */
    var reason: Component? = null
        private set

    /** Denies it for [reason], which the player reads; an empty component tells them nothing, for a plugin that shows it another way. */
    fun deny(reason: Component) {
        this.reason = reason
        cancelled = true
    }

    override fun isCancelled() = cancelled

    override fun setCancelled(cancel: Boolean) {
        cancelled = cancel
        if (!cancel) reason = null
    }
}

/**
 * Before [player] uses the skill [id], which is ready: they picked its slot, or a plugin uses it for them.
 * A listener may deny it (a cost the player cannot pay, a place where no skill is used), set the [level] it is used at,
 * such as one that grows with the player's level, or change the [cooldown] this use starts.
 */
class SkillUseEvent(player: Player, val id: String, var level: Int, var cooldown: Duration) : DeniableSkillEvent(player) {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** After [player] used the skill [id] at [level]; its cooldown has started. */
class SkillUsedEvent(val player: Player, val id: String, val level: Int) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/**
 * Before the icon of the skill [id] shows on the bar of [player], whenever VersatiaRpg-Skills makes it: when it first
 * shows, when its cooldown starts or ends, at a reload of VersatiaRpg-Skills and when a plugin calls `Skills.refresh`.
 * A listener may add [lines] below the skill's own lore and [linesAbove] above it, such as a proficiency of the server's
 * own; a line takes the look of the style `skillLore` wherever it sets none. It may also set another [model] and a
 * [tooltipStyle], such as ones showing that proficiency.
 */
class SkillIconShowEvent(
    val player: Player,
    val id: String,
    /**
     * The model of the server's resource pack the icon is about to show: the one the skill's file names for the state
     * it is in (ready, cooling down, switched on, unusable or unaffordable), null for the material's own. The pack must hold a model
     * set here.
     */
    var model: NamespacedKey? = null,
    /** The name the icon is about to show, the skill's own until a listener sets another, such as one in a colour of the player's proficiency. */
    var name: Component = Component.empty(),
) : Event() {
    /**
     * The id of the tooltip style the icon shows, a frame and a background of the server's resource pack, such as
     * `rpg:skill_master` for the sprites `tooltip/skill_master_frame` and `tooltip/skill_master_background` of `rpg`; null,
     * until a listener sets one, for the material's own.
     */
    var tooltipStyle: Key? = null

    /** The lines above the skill's lore, none until a listener adds them; an empty one sets them apart from it. */
    val linesAbove: MutableList<Component> = ArrayList()

    /** The lines below the skill's lore, none until a listener adds them. */
    val lines: MutableList<Component> = ArrayList()

    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** After [player] learned the skill [id], which took [place] of their bar, 0 being the first; null when it was full. */
class SkillGrantedEvent(val player: Player, val id: String, val place: Int?) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** After [player] forgot the skill [id]; its place on the bar is free. */
class SkillRevokedEvent(val player: Player, val id: String) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}
