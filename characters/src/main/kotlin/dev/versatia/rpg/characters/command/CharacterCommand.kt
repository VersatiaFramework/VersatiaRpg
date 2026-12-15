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
            // The class is offered only to those who may give one; anyone else who types it gets play.class-denied
            stringArgument("class", optional = true) {
                replaceSuggestions(ArgumentSuggestions.stringCollection { info ->
                    if (info.sender().hasPermission(CLASS_PERMISSION)) settings.classes else emptyList()
                })
            }
            playerExecutor { player, args ->
                val slot = args["slot"] as Int
                val classId = args["class"] as String?
                when {
                    classId == null -> sessions.play(player, slot)
                    player.hasPermission(CLASS_PERMISSION) -> sessions.play(player, slot, classId)
                    else -> texts.send(player, "play.class-denied")
                }
            }
        }
        playerExecutor { player, _ -> lists.showOwn(player) }
    }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)
}
