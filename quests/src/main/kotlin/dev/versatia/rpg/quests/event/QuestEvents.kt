package dev.versatia.rpg.quests.event

import dev.versatia.rpg.quests.QuestStatus
import net.kyori.adventure.text.Component
import org.bukkit.entity.Player
import org.bukkit.event.Cancellable
import org.bukkit.event.Event
import org.bukkit.event.HandlerList

/**
 * Before [player] starts [quest], the id of its file, at [objective], its start; [anew] when they ran it before and that
 * run is forgotten. Another plugin may [deny] it, such as a server's glue asking for a level: the quest does not start,
 * and the player reads [reason], a whole sentence from the denying plugin's messages, or VersatiaRpg-Quests' own sentence
 * when a plugin cancels the event without one. All events: docs/events.md.
 */
class QuestStartEvent(val player: Player, val quest: String, val objective: String, val anew: Boolean) : Event(), Cancellable {
    private var cancelled = false

    /** Why it was denied; null while it is not, or when a plugin cancelled it without a reason. */
    var reason: Component? = null
        private set

    fun deny(reason: Component) {
        this.reason = reason
        cancelled = true
    }

    override fun isCancelled() = cancelled

    override fun setCancelled(cancel: Boolean) {
        cancelled = cancel
        if (!cancel) reason = null
    }

    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** After [player] started [quest] at [objective], its start. */
class QuestStartedEvent(val player: Player, val quest: String, val objective: String) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** After the active [quest] of [player] went from the objective [from] to [to], a stage, for [cause]. */
class QuestObjectiveChangedEvent(val player: Player, val quest: String, val from: String, val to: String, val cause: Cause) : Event() {
    enum class Cause {
        /** The objective completed, its conditions met: by their meeting, a right click on its NPC, a dialogue or a plugin. */
        COMPLETE,

        /** A move forward, by a plugin, a dialogue or `/quests next`. */
        MOVE,

        /** `/quests back`, to an objective leading to the one it was at. */
        BACK,
    }

    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** After [quest] of [player] went from the objective [from] to [ending], a finish: the quest is completed, the time for a reward. */
class QuestCompletedEvent(val player: Player, val quest: String, val from: String, val ending: String) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/** After [quest] of [player] went from the objective [from] to [ending], a fail: the quest failed. */
class QuestFailedEvent(val player: Player, val quest: String, val from: String, val ending: String) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}

/**
 * After [quest] of [player] was forgotten, by `/quests remove` or a plugin, when it was [status]; they may start it
 * again. A deleted character's quests go without this event.
 */
class QuestRemovedEvent(val player: Player, val quest: String, val status: QuestStatus) : Event() {
    override fun getHandlers() = handlerList

    companion object {
        private val handlerList = HandlerList()

        @JvmStatic
        fun getHandlerList() = handlerList
    }
}
