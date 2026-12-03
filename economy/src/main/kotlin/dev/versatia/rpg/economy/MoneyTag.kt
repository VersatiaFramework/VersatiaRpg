package dev.versatia.rpg.economy

import dev.versatia.text.ArgumentTag
import dev.versatia.text.Arguments
import dev.versatia.text.ServerTag
import dev.versatia.text.Text
import dev.versatia.text.arg
import net.kyori.adventure.text.minimessage.Context
import net.kyori.adventure.text.minimessage.tag.Tag
import net.kyori.adventure.text.minimessage.tag.resolver.ArgumentQueue

/** The tag `<money:5>` of every plugin's texts: an amount of coins as every plugin's messages show money, "5 coins". */
@ServerTag("money")
internal class MoneyTag(private val text: Text) : ArgumentTag {
    override fun resolve(arguments: ArgumentQueue, context: Context, values: Arguments): Tag {
        val written = arguments.popOr("<$NAME> names an amount: <$NAME:5>").value()
        val amount = written.toLongOrNull()?.takeIf { it >= 0 } ?: throw IllegalArgumentException("<$NAME:$written> names no amount; write a whole number, such as <$NAME:5>")
        return Tag.selfClosingInserting(text.parse("{money}", arg("money", Money(amount))))
    }

    private companion object {
        const val NAME = "money"
    }
}
