package dev.versatia.rpg.stealth

import dev.versatia.rpg.stealth.config.StealthSettings
import dev.versatia.task.BackgroundTask
import dev.versatia.task.every

/** Every `check-interval`, who is in stealth and from whom they are hidden; a reload starts it again with the new interval. */
internal class StealthCheckTask(private val concealments: Concealments, private val settings: StealthSettings) : BackgroundTask {
    override suspend fun run() = every(settings.checkInterval) { concealments.check() }
}
