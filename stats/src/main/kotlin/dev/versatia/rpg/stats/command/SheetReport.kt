package dev.versatia.rpg.stats.command

import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.rpg.stats.StatNames
import dev.versatia.rpg.stats.config.StatSettings
import dev.versatia.rpg.stats.sheet.Amounts
import dev.versatia.rpg.stats.sheet.StatSheets
import dev.versatia.text.arg
import java.math.BigDecimal
import java.math.RoundingMode
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

/**
 * The lines of `/stats`: every stat of stats.yml and every vanilla attribute a source gives a part of, with its value and
 * what each source gives it. Every text comes from `messages/stats.yml`.
 */
@LocalBean
internal class SheetReport(private val sheets: StatSheets, private val settings: StatSettings, private val names: StatNames, private val messages: Messages) {
    fun show(sender: CommandSender, target: Player) {
        messages[if (sender == target) "sheet.heading" else "sheet.heading-of"].send(sender, arg("player", target))
        val parts = sheets.partsOf(target)
        val shown = settings.definitions.keys + parts.values.flatMap { it.keys }.filter { it.attribute != null }
        if (shown.isEmpty()) return messages["sheet.empty"].send(sender)
        for (stat in shown) {
            val sources = parts.flatMap { (source, amounts) -> amounts[stat]?.let { describe(source, it) }.orEmpty() }
            val name = arg("stat", names.of(stat))
            val value = arg("value", plain(sheets.value(target, stat)))
            if (sources.isEmpty()) messages["sheet.plain"].send(sender, name, value) else messages["sheet.line"].send(sender, name, value, arg("sources", sources))
        }
    }

    private fun describe(source: String, amounts: Amounts) = listOfNotNull(
        amounts.add.takeIf { it != 0.0 }?.let { messages["sheet.add"].get(arg("source", source), arg("amount", signed(it))) },
        amounts.multiply.takeIf { it != 0.0 }?.let { messages["sheet.multiply"].get(arg("source", source), arg("percent", signed(it * 100))) },
        amounts.totalFactor.takeIf { it != 1.0 }?.let { messages["sheet.multiply-total"].get(arg("source", source), arg("factor", plain(it))) },
    )

    private fun signed(number: Double) = (if (number >= 0) "+" else "") + plain(number)

    private fun plain(number: Double) = BigDecimal(number).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
}
