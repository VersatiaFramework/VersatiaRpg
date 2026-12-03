package dev.versatia.rpg.economy

import dev.versatia.messages.Messages
import dev.versatia.text.Presenter
import dev.versatia.text.ServerPresentation
import dev.versatia.text.arg
import dev.versatia.text.presentation

/** How [Money] appears in the messages of every plugin: "5 coins", in the form messages/economy.yml gives its number. */
@ServerPresentation(style = "money")
internal class MoneyPresenter(private val messages: Messages) : Presenter<Money> {
    override fun present(value: Money) = presentation {
        component { messages["money.${Plural.of(value.amount).key}"].get(arg("amount", value.amount)) }
        property("amount") { value.amount }
    }
}

/** The form a noun takes after a number: one after 1, few after 2 to 4 but not 12 to 14, many after any other. */
internal enum class Plural(val key: String) {
    ONE("one"),
    FEW("few"),
    MANY("many"),
    ;

    companion object {
        fun of(count: Long): Plural {
            val lastTwo = Math.floorMod(count, 100L)
            return when {
                count == 1L -> ONE
                lastTwo % 10 in 2..4 && lastTwo !in 12..14 -> FEW
                else -> MANY
            }
        }
    }
}
