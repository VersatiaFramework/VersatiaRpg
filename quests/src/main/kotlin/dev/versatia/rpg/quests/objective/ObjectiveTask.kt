package dev.versatia.rpg.quests.objective

import dev.versatia.VersatiaEngine
import dev.versatia.onlinePlayers
import dev.versatia.rpg.quests.Completion
import dev.versatia.rpg.quests.QuestSettings
import dev.versatia.rpg.quests.QuestsImpl
import dev.versatia.task.BackgroundTask
import dev.versatia.task.everyTicks

/** Every `objectives.check-interval-ticks`, completes the objectives completed by meeting their conditions, such as holding items. */
internal class ObjectiveTask(private val quests: QuestsImpl, private val settings: QuestSettings) : BackgroundTask {
    override suspend fun run() = everyTicks(periodTicks = settings.checkIntervalTicks) {
        for (player in VersatiaEngine.onlinePlayers) quests.completeWhere(player, Completion.AUTO)
    }
}
