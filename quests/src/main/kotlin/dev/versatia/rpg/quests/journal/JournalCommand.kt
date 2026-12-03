package dev.versatia.rpg.quests.journal

import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.kotlindsl.commandAPICommand
import dev.jorel.commandapi.kotlindsl.playerExecutor
import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.quests.QuestsPlugin

/** `/quest` opens the player's quest journal. Registered only while the CommandAPI plugin is on the server. */
@ConditionalOnPlugin("CommandAPI")
internal object JournalCommand {
    const val NAME = "quest"
    const val PERMISSION = "versatia.quests.command.quest"

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register(plugin: QuestsPlugin, journal: QuestJournal) = commandAPICommand(NAME, plugin) {
        withPermission(PERMISSION)
        playerExecutor { player, _ -> journal.open(player) }
    }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)
}
