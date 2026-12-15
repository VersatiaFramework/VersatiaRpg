package dev.versatia.rpg.characters.command

import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.arguments.ArgumentSuggestions
import dev.jorel.commandapi.kotlindsl.commandAPICommand
import dev.jorel.commandapi.kotlindsl.integerArgument
import dev.jorel.commandapi.kotlindsl.playerExecutor
import dev.jorel.commandapi.kotlindsl.stringArgument
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.characters.CharacterTexts
import dev.versatia.rpg.characters.CharactersPlugin
import dev.versatia.rpg.characters.config.CharacterSettings
import dev.versatia.rpg.characters.config.MAX_SLOTS
import dev.versatia.rpg.characters.session.CharacterSessions

/**
 * `/character` lists the player's character slots, `/character play <slot>` plays one, creating it in a free slot with no
 * class. An operator-like permission ([CLASS_PERMISSION], operators by default) adds the class to create it with:
 * `/character play <slot> <class>`. Registered only while the CommandAPI plugin is on the server.
 */
@ConditionalOnPlugin("CommandAPI")
internal object CharacterCommand {
    const val NAME = "character"
    const val PERMISSION = "versatia.characters.command.character"
    const val CLASS_PERMISSION = "versatia.characters.command.character.class"

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register(
        plugin: CharactersPlugin,
        sessions: CharacterSessions,
        lists: CharacterLists,
        settings: CharacterSettings,
        texts: CharacterTexts,
    ) = commandAPICommand(NAME, plugin) {
        withPermission(PERMISSION)
        subcommand("play") {
            integerArgument("slot", 1, MAX_SLOTS) {
                replaceSuggestions(ArgumentSuggestions.strings { (1..settings.slots).map { it.toString() }.toTypedArray() })
            }
            playerExecutor { player, args -> sessions.play(player, args["slot"] as Int) }
            stringArgument("class") {
                replaceSuggestions(ArgumentSuggestions.stringCollection { settings.classes })
                playerExecutor { player, args ->
                    if (player.hasPermission(CLASS_PERMISSION)) {
                        sessions.play(player, args["slot"] as Int, args["class"] as String)
                    } else {
                        texts.send(player, "play.class-denied")
                    }
                }
            }
        }
        playerExecutor { player, _ -> lists.showOwn(player) }
    }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)
}
