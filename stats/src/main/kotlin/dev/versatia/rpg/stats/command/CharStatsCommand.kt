package dev.versatia.rpg.stats.command

import dev.jorel.commandapi.CommandAPI
import dev.jorel.commandapi.arguments.ArgumentSuggestions
import dev.jorel.commandapi.kotlindsl.anyExecutor
import dev.jorel.commandapi.kotlindsl.commandAPICommand
import dev.jorel.commandapi.kotlindsl.multiLiteralArgument
import dev.jorel.commandapi.kotlindsl.stringArgument
import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.onlinePlayers
import dev.versatia.playerOrNull
import dev.versatia.rpg.stats.Stats
import dev.versatia.rpg.stats.StatsPlugin
import dev.versatia.rpg.stats.config.PointSettings
import dev.versatia.rpg.stats.points.PointStat
import dev.versatia.rpg.stats.points.PointsState
import dev.versatia.rpg.stats.points.StatPointsImpl
import dev.versatia.text.arg
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.JoinConfiguration
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

/**
 * `/charstats [player]` shows the points of the five stats of the character a player plays and the pool left to give
 * out, `/charstats [player] <stat> <points>` sets one of them for good (saved with the character), `+N` and `-N` adding
 * and taking away; without a name, the sender's own. It is not held to the pool: more than the level earned leaves the pool negative. The player must be
 * online and playing a character. Registered only while CommandAPI, VersatiaRpg-Characters and
 * VersatiaModule-Database are on the server.
 */
@ConditionalOnPlugin("CommandAPI", "VersatiaRpg-Characters", "VersatiaModule-Database")
internal object CharStatsCommand {
    const val NAME = "charstats"
    const val PERMISSION = "versatia.stats.command.charstats"

    @AutoInvoke(Phase.PLUGIN_START_ONLY)
    fun register(plugin: StatsPlugin, points: StatPointsImpl, stats: Stats, settings: PointSettings, messages: Messages) {
        fun nameOf(stat: PointStat): Component {
            val key = settings.statOf(stat)
            return if (key in stats) stats.nameOf(key) else Component.text(stat.id)
        }

        fun run(sender: CommandSender, name: String?, statId: String?, amount: String?) {
            val player = if (name == null) sender as? Player ?: return messages["charstats.who"].send(sender)
            else VersatiaEngine.playerOrNull(name) ?: return messages["charstats.offline"].send(sender, arg("name", name))
            val own = points[player] ?: return when (points.check(player)) {
                PointsState.NO_CHARACTER -> messages["charstats.no-character"]
                PointsState.FAILED -> messages["charstats.load-failed"]
                else -> messages["charstats.not-loaded"]
            }.send(sender, arg("player", player))
            if (statId == null) {
                val list = PointStat.entries.map { messages["charstats.entry"].get(arg("stat", nameOf(it)), arg("points", own[it])) }
                return messages["charstats.shown"].send(
                    sender,
                    arg("player", player),
                    arg("stats", Component.join(JoinConfiguration.commas(true), list)),
                    arg("total", own.total),
                    arg("pool", points.available(player)),
                )
            }
            val stat = PointStat.byId(statId) ?: return
            if (amount == null) return messages["charstats.usage"].send(sender)
            val target = CharStatsAmounts.resolve(own[stat], amount) ?: return messages["charstats.bad-points"].send(sender, arg("points", amount))
            if (!points.set(player, stat, target)) return messages["charstats.no-character"].send(sender, arg("player", player))
            messages["charstats.set"].send(
                sender,
                arg("player", player),
                arg("stat", nameOf(stat)),
                arg("points", target),
                arg("pool", points.available(player)),
            )
        }

        for (named in listOf(false, true)) commandAPICommand(NAME, plugin) {
            withPermission(PERMISSION)
            if (named) stringArgument("player") { replaceSuggestions(ArgumentSuggestions.stringCollection { VersatiaEngine.onlinePlayers.map { it.name } }) }
            multiLiteralArgument("stat", *PointStat.entries.map { it.id }.toTypedArray(), optional = true)
            stringArgument("points", optional = true) { replaceSuggestions(ArgumentSuggestions.strings("10", "+5", "-5")) }
            anyExecutor { sender, args -> run(sender, args["player"] as String?, args["stat"] as String?, args["points"] as String?) }
        }
    }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun unregister() = CommandAPI.unregister(NAME, true)
}

internal object CharStatsAmounts {
    /** The points [typed] makes of [current]: a number sets them, `+N` adds and `-N` takes away; kept from 0 to Int.MAX_VALUE, null for no number. */
    fun resolve(current: Int, typed: String): Int? {
        val text = typed.trim()
        val number = text.removePrefix("+").toIntOrNull() ?: return null
        val result = if (text.startsWith("+") || text.startsWith("-")) current.toLong() + number else number.toLong()
        return result.coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
    }
}
