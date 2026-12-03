package dev.versatia.rpg.quests

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** How a run of a quest starts and moves through its state machine, and why a change is refused. */
class QuestRunTest {
    private val quest = QuestFiles.parse(
        "landfall",
        """
        title: Landfall
        objectives:
          start: {type: start, text: S, next: harbour, branches: [camp]}
          other-start: {type: start, text: O}
          harbour: {text: H}
          camp: {text: C, next: guard-found}
          guard-found: {type: finish, text: G}
          gave-up: {type: fail, text: X}
        """.trimIndent(),
        QuestReader(emptyMap()),
    )
    private val then = Instant.parse("2026-12-01T10:00:00Z")
    private val now = Instant.parse("2026-12-03T10:00:00Z")

    private fun run(objective: String, status: QuestStatus = QuestStatus.ACTIVE) = QuestRun(objective, status, then, then)

    private fun to(step: Step) = assertIs<Step.To>(step).run

    private fun refused(step: Step) = assertIs<Step.Refused>(step).result

    @Test
    fun `a quest starts at its first start, or at the start asked for`() {
        assertEquals(QuestRun("start", QuestStatus.ACTIVE, now, now), to(quest.start(null, null, false, now)))
        assertEquals("other-start", to(quest.start(null, "other-start", false, now)).objective)
        assertEquals(QuestResult.UNKNOWN_OBJECTIVE, refused(quest.start(null, "harbour", false, now)))
    }

    @Test
    fun `a quest started before starts again only anew`() {
        assertEquals(QuestResult.ALREADY_STARTED, refused(quest.start(run("guard-found", QuestStatus.COMPLETED), null, false, now)))
        assertEquals(QuestRun("start", QuestStatus.ACTIVE, now, now), to(quest.start(run("camp"), null, true, now)))
    }

    @Test
    fun `a run moves to a stage its objective names, keeping when it started`() {
        assertEquals(QuestRun("camp", QuestStatus.ACTIVE, then, now), to(quest.move(run("start"), "camp", now)))
        assertEquals(QuestResult.NOT_ALLOWED, refused(quest.move(run("harbour"), "camp", now)))
        assertEquals(QuestResult.NOT_ALLOWED, refused(quest.move(run("harbour"), "other-start", now)))
        assertEquals(QuestResult.UNKNOWN_OBJECTIVE, refused(quest.move(run("start"), "nowhere", now)))
    }

    @Test
    fun `a move forgets what the objective before counted`() {
        val counted = run("start").copy(counts = mapOf(0 to 2))
        assertEquals(emptyMap(), to(quest.move(counted, "camp", now)).counts)
        assertEquals(2, counted.counted(0))
        assertEquals(0, counted.counted(1))
    }

    @Test
    fun `any ending ends the run, completed or failed`() {
        assertEquals(QuestStatus.COMPLETED, to(quest.move(run("harbour"), "guard-found", now)).status)
        assertEquals(QuestStatus.FAILED, to(quest.move(run("start"), "gave-up", now)).status)
    }

    @Test
    fun `only an active run moves`() {
        assertEquals(QuestResult.NOT_ACTIVE, refused(quest.move(null, "camp", now)))
        assertEquals(QuestResult.NOT_ACTIVE, refused(quest.move(run("guard-found", QuestStatus.COMPLETED), "gave-up", now)))
        assertEquals(QuestResult.NOT_ACTIVE, refused(quest.back(run("gave-up", QuestStatus.FAILED), "start", now)))
    }

    @Test
    fun `a run goes back only to an objective leading to the one it is at`() {
        assertEquals(QuestRun("start", QuestStatus.ACTIVE, then, now), to(quest.back(run("camp"), "start", now)))
        assertEquals(QuestResult.NOT_ALLOWED, refused(quest.back(run("camp"), "harbour", now)))
    }

    @Test
    fun `a run at an objective its file no longer has can still end`() {
        assertEquals(QuestResult.NOT_ALLOWED, refused(quest.move(run("removed"), "camp", now)))
        assertEquals(QuestStatus.COMPLETED, to(quest.move(run("removed"), "guard-found", now)).status)
    }
}
