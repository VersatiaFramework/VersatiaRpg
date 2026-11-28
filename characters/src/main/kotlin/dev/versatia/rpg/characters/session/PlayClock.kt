package dev.versatia.rpg.characters.session

import dev.versatia.di.LocalBean
import dev.versatia.rpg.characters.store.Session
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.bukkit.entity.Player

/** Which character each online player plays, and since when, for its play time. */
@LocalBean
internal class PlayClock {
    private val sessions = ConcurrentHashMap<UUID, Session>()

    fun start(player: Player, characterId: UUID, since: Instant = Instant.now()) {
        sessions[player.uniqueId] = Session(characterId, since)
    }

    fun restore(player: Player, session: Session) {
        sessions[player.uniqueId] = session
    }

    operator fun get(player: Player) = sessions[player.uniqueId]

    /** Ends the session of [player] and returns it; null while they play no character. */
    fun stop(player: Player): Session? = sessions.remove(player.uniqueId)
}
