package dev.versatia.rpg.economy

import dev.versatia.config.Value
import dev.versatia.di.LocalBean
import kotlin.math.abs

/** The name of the currency in `config.yml`, in the three forms Polish needs for a count. */
@LocalBean
internal class CurrencySettings {
    /** The name after 1: "poteflon". */
    @Value("currency.one")
    var one = "poteflon"

    /** The name after 2, 3 and 4 (but not 12, 13 and 14): "poteflony". */
    @Value("currency.few")
    var few = "poteflony"

    /** The name after every other count: "poteflonów". */
    @Value("currency.many")
    var many = "poteflonów"

    /** The currency name that goes with [amount]. */
    fun name(amount: Long): String = PolishPlural.pick(amount, one, few, many)

    /** [amount] with its currency name: "5 poteflonów". */
    fun format(amount: Long): String = "$amount ${name(amount)}"
}

internal object PolishPlural {
    /** The form of a noun that follows [count]: [one] for 1, [few] for 2–4 outside 12–14, [many] otherwise. */
    fun pick(count: Long, one: String, few: String, many: String): String {
        val n = abs(count % 100)
        val last = n % 10
        return when {
            count == 1L || count == -1L -> one
            last in 2..4 && n !in 12..14 -> few
            else -> many
        }
    }
}
