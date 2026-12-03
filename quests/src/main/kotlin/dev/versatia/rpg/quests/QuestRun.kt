package dev.versatia.rpg.quests

import java.time.Instant

/**
 * A quest an owner started: the [objective] it is at, or the ending it reached, its [status], when it began and last
 * changed, and what it [counts] for the conditions of its objective, by their position (kills), forgotten at every move.
 */
internal data class QuestRun(
    val objective: String,
    val status: QuestStatus,
    val startedAt: Instant,
    val changedAt: Instant,
    val counts: Map<Int, Int> = emptyMap(),
) {
    fun counted(condition: Int) = counts[condition] ?: 0
}

/** What a change of a run comes to: the run [To] which it goes, or why it is [Refused]. */
internal sealed interface Step {
    class To(val run: QuestRun) : Step

    class Refused(val result: QuestResult) : Step
}

/** The run starting at [entry], the first start without one; a quest already [run] starts only [anew]. */
internal fun Quest.start(run: QuestRun?, entry: String?, anew: Boolean, now: Instant): Step {
    if (run != null && !anew) return Step.Refused(QuestResult.ALREADY_STARTED)
    val at = entry(entry) ?: return Step.Refused(QuestResult.UNKNOWN_OBJECTIVE)
    return Step.To(QuestRun(at, QuestStatus.ACTIVE, now, now))
}

/** The active [run] moved to [target], a stage its objective leads to or any ending, which ends the quest. */
internal fun Quest.move(run: QuestRun?, target: String, now: Instant): Step {
    if (run?.status != QuestStatus.ACTIVE) return Step.Refused(QuestResult.NOT_ACTIVE)
    val type = objectives[target]?.type ?: return Step.Refused(QuestResult.UNKNOWN_OBJECTIVE)
    if (!allowsMove(run.objective, target)) return Step.Refused(QuestResult.NOT_ALLOWED)
    val status = when (type) {
        ObjectiveType.FINISH -> QuestStatus.COMPLETED
        ObjectiveType.FAIL -> QuestStatus.FAILED
        else -> QuestStatus.ACTIVE
    }
    return Step.To(run.copy(objective = target, status = status, changedAt = now, counts = emptyMap()))
}

/** The active [run] back at [target], an objective leading to the one it is at: the one move the file does not name. */
internal fun Quest.back(run: QuestRun?, target: String, now: Instant): Step {
    if (run?.status != QuestStatus.ACTIVE) return Step.Refused(QuestResult.NOT_ACTIVE)
    if (target !in objectives) return Step.Refused(QuestResult.UNKNOWN_OBJECTIVE)
    if (target !in predecessorsOf(run.objective)) return Step.Refused(QuestResult.NOT_ALLOWED)
    return Step.To(run.copy(objective = target, changedAt = now, counts = emptyMap()))
}
