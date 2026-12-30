package dev.versatia.rpg.skills.bar

import dev.versatia.di.LocalBean
import java.time.Instant
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.toJavaDuration
import kotlin.time.toKotlinDuration
import org.bukkit.entity.Player

/** How long the bar of each loading skill has to fill, whoever set its cooldown: from the moment it showed first. Server thread only. */
@LocalBean
internal class Loadings {
    private val loadings = HashMap<UUID, MutableMap<String, Loading>>()

    /** The share of its loading the skill [id] of [player] has behind it, with [left] to go. */
    fun passed(player: Player, id: String, left: Duration): Double {
        val now = Instant.now()
        val ofPlayer = loadings.getOrPut(player.uniqueId, ::HashMap)
        return Loading.of(ofPlayer[id], now, left).also { ofPlayer[id] = it }.passed(now)
    }

    fun forget(player: Player, id: String) {
        loadings[player.uniqueId]?.remove(id)
    }

    fun forget(player: Player) {
        loadings.remove(player.uniqueId)
    }

    /** Forgets the loadings of [player] but those of the skills [ids], which still load. */
    fun keep(player: Player, ids: Set<String>) {
        loadings[player.uniqueId]?.keys?.retainAll(ids)
    }
}

/** A loading that ends at [end], with a bar that fills in [whole]. */
internal data class Loading(val end: Instant, val whole: Duration) {
    /** The share of it passed at [now], from 0 to 1. */
    fun passed(now: Instant) = (1 - java.time.Duration.between(now, end).toKotlinDuration() / whole).coerceIn(0.0, 1.0)

    companion object {
        /** By how much the end may move later, as clocks drift, and still be the same. */
        private val DRIFT = 100.milliseconds

        /** The loading with [left] to go at [now]: [known] going on, its bar never falling back, or a new one when it ends later. */
        fun of(known: Loading?, now: Instant, left: Duration): Loading {
            val end = now.plus(left.toJavaDuration())
            return if (known == null || end.isAfter(known.end.plus(DRIFT.toJavaDuration()))) Loading(end, left)
            else known.copy(end = minOf(known.end, end))
        }
    }
}
