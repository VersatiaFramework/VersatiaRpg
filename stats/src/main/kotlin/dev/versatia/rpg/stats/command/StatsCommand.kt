package dev.versatia.rpg.stats.command

import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.arguments.ArgumentSuggestions
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.commandAPICommand
import dev.jorel.commandapi.kotlindsl.stringArgument
import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.onlinePlayers
import dev.versatia.playerOrNull
import dev.versatia.rpg.stats.StatsPlugin
import dev.versatia.text.arg
import org.bukkit.entity.Player

/** `/stats` shows one's own stats, `/stats <player>` anyone's online. Registered only while the CommandAPI plugin is on the server. */
@ConditionalOnPlugin("CommandAPI")
internal object StatsCommand {
    const val NAME = "stats"
    const val PERMISSION = "versatia.stats.command.stats"
    const val OTHERS = "versatia.stats.command.stats.others"

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register(plugin: StatsPlugin, report: SheetReport, messages: Messages) =
        commandAPICommand(NAME, plugin) {
            withPermission(PERMISSION)
            stringArgument("player", optional = true) {
                withPermission(OTHERS)
                replaceSuggestions(ArgumentSuggestions.stringCollection { VersatiaEngine.onlinePlayers.map { it.name } })
            }
            anyExecutor { sender, args ->
                val name = args["player"] as String?
                val target = if (name == null) sender as? Player ?: return@anyExecutor messages["sheet.who"].send(sender)
                else VersatiaEngine.playerOrNull(name) ?: return@anyExecutor messages["sheet.offline"].send(sender, arg("name", name))
                report.show(sender, target)
            }
        }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)
}
