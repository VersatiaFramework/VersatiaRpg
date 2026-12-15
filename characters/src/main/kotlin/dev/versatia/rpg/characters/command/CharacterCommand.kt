package dev.versatia.rpg.characters.command

import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.arguments.ArgumentSuggestions
import dev.jorel.commandapi.kotlindsl.commandAPICommand
import dev.jorel.commandapi.kotlindsl.playerExecutor
import dev.jorel.commandapi.kotlindsl.stringArgument
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.characters.CharactersPlugin
import dev.versatia.rpg.characters.config.CharacterSettings
import dev.versatia.rpg.characters.session.CharacterSessions

/** `/character` lists the player's character slots, `/character play <slot>` plays one (a class id plays the character that has it). Registered only while the CommandAPI plugin is on the server. */
@ConditionalOnPlugin("CommandAPI")
internal object CharacterCommand {
    const val NAME = "character"
    const val PERMISSION = "versatia.characters.command.character"

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register(plugin: CharactersPlugin, sessions: CharacterSessions, lists: CharacterLists, settings: CharacterSettings) = commandAPICommand(NAME, plugin) {
        withPermission(PERMISSION)
        subcommand("play") {
            stringArgument("slot") {
                replaceSuggestions(ArgumentSuggestions.stringCollection { (1..settings.slots).map { it.toString() } + settings.classes })
            }
            playerExecutor { player, args ->
                val target = args["slot"] as String
                target.toIntOrNull()?.let { sessions.play(player, it) } ?: sessions.play(player, target)
            }
        }
        playerExecutor { player, _ -> lists.showOwn(player) }
    }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)
}
