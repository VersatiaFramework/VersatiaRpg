package dev.versatia.rpg.stats.points

import dev.versatia.database.store.KeyedStore
import java.util.UUID

/** Why a player's points are not there, or [LOADED] when they are. */
internal enum class PointsState { NO_CHARACTER, LOADING, FAILED, LOADED }

/**
 * The points of the characters played now, by the character's id, held from the end of their load until their player
 * leaves them. [store] alone does not do: it forgets a value nobody reads for `stores.idle-expiry` (10 minutes), and
 * only a load brings it back. Server thread only.
 */
internal class LoadedPoints(private val store: KeyedStore<UUID, CharacterPoints>) {
    private val held = HashMap<UUID, CharacterPoints>()
    private val failed = HashSet<UUID>()

    operator fun get(id: UUID) = held[id]

    fun stateOf(id: UUID) = when (id) {
        in held -> PointsState.LOADED
        in failed -> PointsState.FAILED
        else -> PointsState.LOADING
    }

    fun loading(id: UUID) {
        failed -= id
    }

    /** Holds what the store has of [id] now, which may be newer than the [loaded] value on its way here. */
    fun loaded(id: UUID, loaded: CharacterPoints) {
        failed -= id
        held[id] = store[id] ?: loaded
    }

    /** Points held already, from before a reload, stay. */
    fun failed(id: UUID) {
        if (id !in held) failed += id
    }

    /** Changes and saves the points of [id], also when the store has forgotten them; false when they are not loaded. */
    fun change(id: UUID, change: (CharacterPoints) -> CharacterPoints): Boolean {
        val next = change(held[id] ?: return false)
        held[id] = next
        store[id] = next
        store.save(id)
        return true
    }

    fun drop(id: UUID) {
        held -= id
        failed -= id
    }
}
