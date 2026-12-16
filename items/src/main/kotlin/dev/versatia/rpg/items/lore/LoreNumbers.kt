package dev.versatia.rpg.items.lore

import dev.versatia.rpg.items.config.LoreSettings
import java.math.BigDecimal
import java.math.RoundingMode
import org.bukkit.NamespacedKey

/** A [number] of [stat] as the lore writes it: rounded to the stat's `lore.decimals`, all of them shown, else up to two. */
internal fun LoreSettings.numberOf(stat: NamespacedKey, number: Double) = written(BigDecimal.valueOf(number), decimals[stat], RoundingMode.HALF_UP)

/** What a player misses of [stat], written as [numberOf] does but rounded up, so that it never reads 0 while something is missing. */
internal fun LoreSettings.missingOf(stat: NamespacedKey, missing: Double) =
    written(BigDecimal.valueOf(missing).setScale(6, RoundingMode.HALF_UP), decimals[stat], RoundingMode.CEILING)

private fun LoreSettings.written(number: BigDecimal, decimals: Int?, rounding: RoundingMode): String {
    val text = if (decimals == null) number.setScale(2, rounding).stripTrailingZeros() else number.setScale(decimals, rounding)
    return text.toPlainString().replace(".", decimalSeparator)
}
