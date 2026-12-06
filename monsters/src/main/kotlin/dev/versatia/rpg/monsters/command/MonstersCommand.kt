package dev.versatia.rpg.monsters.command

import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.CommandAPICommand
import dev.jorel.commandapi.arguments.ArgumentSuggestions
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.commandAPICommand
import dev.jorel.commandapi.kotlindsl.integerArgument
import dev.jorel.commandapi.kotlindsl.namespacedKeyArgument
import dev.jorel.commandapi.kotlindsl.playerExecutor
import dev.jorel.commandapi.kotlindsl.stringArgument
import dev.jorel.commandapi.kotlindsl.subcommand
import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.rpg.monsters.MonsterBook
import dev.versatia.rpg.monsters.MonstersPlugin
import dev.versatia.rpg.monsters.definition.DropTable
import dev.versatia.rpg.monsters.definition.MonsterType
import dev.versatia.rpg.monsters.live.MonsterSpawner
import dev.versatia.rpg.monsters.pack.PackSlots
import dev.versatia.text.arg
import org.bukkit.NamespacedKey
import org.bukkit.command.CommandSender

/**
 * `/monsters spawn|drops|packs|respawn`: spawns a monster beside the player, lists what a monster drops and how likely,
 * lists the packs of every region, and fills the empty places of a region's packs at once. Registered only while the
 * CommandAPI plugin is on the server.
 */
@ConditionalOnPlugin("CommandAPI")
internal object MonstersCommand {
    const val NAME = "monsters"
    const val PERMISSION = "versatia.monsters.command.monsters"

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register(plugin: MonstersPlugin, book: MonsterBook, spawner: MonsterSpawner, packs: PackSlots, messages: Messages) =
        commandAPICommand(NAME, plugin) {
            withPermission(PERMISSION)
            anyExecutor { sender, _ -> messages["command.help"].send(sender) }
            subcommand("spawn") {
                monsterArgument(book)
                integerArgument("level", min = 1) {
                    replaceSuggestions(
                        ArgumentSuggestions.strings { info ->
                            val type = (info.previousArgs()["monster"] as? NamespacedKey)?.let { book.definitions.monsters[idOf(it)] }
                            type?.levels?.keys?.map { it.toString() }?.toTypedArray() ?: emptyArray()
                        },
                    )
                }
                playerExecutor { player, args ->
                    val type = monsterOf(player, book, messages, args["monster"] as NamespacedKey) ?: return@playerExecutor
                    val level = args["level"] as Int
                    if (level !in type.levels) {
                        return@playerExecutor messages["command.unknown-level"].send(player, arg("monster", type.id), arg("level", level), arg("levels", type.levels.keys.joinToString()))
                    }
                    val spawned = spawner.spawn(type, level, player.location, null)
                    messages[if (spawned == null) "command.spawn-failed" else "command.spawned"].send(player, arg("monster", type.id), arg("level", level))
                }
            }
            subcommand("drops") {
                monsterArgument(book)
                anyExecutor { sender, args ->
                    val type = monsterOf(sender, book, messages, args["monster"] as NamespacedKey) ?: return@anyExecutor
                    drops(sender, messages, type)
                }
            }
            subcommand("packs") {
                anyExecutor { sender, _ -> packs(sender, book, packs, messages) }
            }
            subcommand("respawn") {
                stringArgument("region") { replaceSuggestions(ArgumentSuggestions.stringCollection { packs.byRegion.keys.sorted() }) }
                anyExecutor { sender, args ->
                    val region = args["region"] as String
                    if (region !in packs.byRegion) {
                        return@anyExecutor messages["command.unknown-region"].send(sender, arg("region", region), arg("regions", packs.byRegion.keys.sorted().joinToString().ifEmpty { "-" }))
                    }
                    messages["command.respawned"].send(sender, arg("region", region), arg("count", packs.respawn(region)))
                }
            }
        }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)

    // A monster's id may hold folders (forest/wolf), which a word refuses and a key takes, its namespace left out
    private fun CommandAPICommand.monsterArgument(book: MonsterBook) =
        namespacedKeyArgument("monster") { replaceSuggestions(ArgumentSuggestions.stringCollection { book.definitions.monsters.keys.sorted() }) }

    private fun idOf(key: NamespacedKey) = if (key.namespace == NamespacedKey.MINECRAFT) key.key else key.asString()

    private fun monsterOf(sender: CommandSender, book: MonsterBook, messages: Messages, key: NamespacedKey): MonsterType? {
        book.failure?.let { messages["command.files-failed"].send(sender, arg("error", it)) }
        val id = idOf(key)
        return book.definitions.monsters[id] ?: run {
            messages["command.unknown-monster"].send(sender, arg("monster", id), arg("monsters", book.definitions.monsters.keys.sorted().joinToString().ifEmpty { "-" }))
            null
        }
    }

    private fun drops(sender: CommandSender, messages: Messages, type: MonsterType) {
        val table = type.drops
        if (table.entries.isEmpty()) return messages["command.drops-none"].send(sender, arg("monster", type.id))
        messages["command.drops-heading"].send(sender, arg("monster", type.id), arg("chance", DropTable.percent(table.chance).toPlainString()))
        for ((entry, percent) in table.percentages()) {
            val amount = if (entry.amount.first == entry.amount.last) "${entry.amount.first}" else "${entry.amount.first}-${entry.amount.last}"
            messages["command.drops-line"].send(sender, arg("item", entry.item), arg("amount", amount), arg("percent", percent.toPlainString()))
        }
    }

    private fun packs(sender: CommandSender, book: MonsterBook, packs: PackSlots, messages: Messages) {
        book.failure?.let { messages["command.files-failed"].send(sender, arg("error", it)) }
        if (packs.byRegion.values.all { it.isEmpty() }) return messages["command.packs-none"].send(sender)
        val now = System.currentTimeMillis()
        for ((region, slots) in packs.byRegion.toSortedMap()) {
            messages["command.packs-region"].send(sender, arg("region", region), arg("count", slots.count { !it.retired }))
            for (slot in slots) {
                val pack = arg("pack", slot.type.id)
                when {
                    slot.members.isNotEmpty() -> messages["command.packs-alive"].send(sender, pack, arg("alive", slot.members.size), arg("kills", slot.kills))
                    slot.retired -> messages["command.packs-retired"].send(sender, pack)
                    slot.blocked -> messages["command.packs-blocked"].send(sender, pack)
                    slot.dueAt <= now -> messages["command.packs-searching"].send(sender, pack)
                    else -> messages["command.packs-waiting"].send(sender, pack, arg("seconds", ((slot.dueAt - now + 999) / 1000).coerceAtLeast(0)))
                }
            }
        }
    }
}
