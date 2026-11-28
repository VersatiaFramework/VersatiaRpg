package dev.versatia.rpg.characters.session

import dev.versatia.VersatiaEngine
import dev.versatia.onlinePlayers
import dev.versatia.rpg.characters.store.Rosters
import dev.versatia.task.BackgroundTask
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.delay

/** Every minute, the state of the character each player plays goes into their roster, which the database's next autosave writes. */
internal class StateCaptureTask(private val rosters: Rosters, private val live: LiveStates) : BackgroundTask {
    override suspend fun run() {
        while (true) {
            delay(1.minutes)
            for (player in VersatiaEngine.onlinePlayers) rosters.tryUpdate(player) { live.into(it, player) }
        }
    }
}
