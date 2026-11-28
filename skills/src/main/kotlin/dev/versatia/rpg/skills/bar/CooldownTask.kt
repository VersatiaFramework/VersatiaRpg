package dev.versatia.rpg.skills.bar

import dev.versatia.task.BackgroundTask
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/** Four times a second, the icons show the cooldowns as they are: the seconds left, or ready. */
internal class CooldownTask(private val bar: SkillBar) : BackgroundTask {
    override suspend fun run() {
        while (true) {
            delay(250.milliseconds)
            bar.tick()
        }
    }
}
