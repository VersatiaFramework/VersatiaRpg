package dev.versatia.rpg.stealth

import dev.versatia.rpg.stealth.config.StealthSettings
import dev.versatia.task.BackgroundTask
import dev.versatia.task.every

/** Every `check-interval`, who is in stealth, from whom they are hidden and which creatures lose them; a reload starts it again with the new interval. */
internal class StealthCheckTask(
    private val concealments: Concealments,
    private val creatures: CreatureSight,
    private val settings: StealthSettings,
) : BackgroundTask {
    override suspend fun run() = every(settings.checkInterval) {
        concealments.check()
        creatures.check()
    }
}
