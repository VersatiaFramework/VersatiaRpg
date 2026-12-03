package dev.versatia.rpg.quests

import dev.versatia.rpg.quests.objective.KillTarget
import dev.versatia.rpg.quests.objective.Kills
import dev.versatia.util.config.ConfigurationValueException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.bukkit.entity.EntityType

/** Quest files read into their state machine, and every mistake named at its place. */
class QuestReaderTest {
    private data class Wanted(val item: String, val amount: Int, val consume: Boolean)

    private val kinds = mapOf(
        "item" to ConditionKind(listOf("amount", "consume"), { value ->
            Wanted(
                value["item"].string().also { if (it == "nothing") value["item"].fail("names no item") },
                value["amount"].takeUnless { it.isAbsent }?.int() ?: 1,
                value["consume"].takeUnless { it.isAbsent }?.boolean() ?: false,
            )
        }),
        "region" to ConditionKind(emptyList(), { value -> value["region"].string() }),
    )
    private val reader = QuestReader(kinds) { require("<nope>" !in it) { "<nope> is no tag" } }

    private fun read(yaml: String) = QuestFiles.parse("landfall", yaml.trimIndent(), reader)

    private fun failure(yaml: String) = assertFailsWith<ConfigurationValueException> { read(yaml) }.message.orEmpty()

    private val landfall = """
        title: "Lądowanie"
        objectives:
          start:
            type: start
            text: "Wreszcie, na suchym gruncie."
            next: seek-adventure
            branches: [seek-wealth, captain-pissed-off]
            checklist:
              - text: "Porozmawiaj z kapitanem"
          seek-adventure:
            text: "Przygody czekają w okolicy."
            checklist:
              - text: "Porozmawiaj z kapitanem"
                done: true
              - "Odszukaj Gildię Poszukiwaczy"
          seek-wealth:
            text: "Strażnicy dobrze płacą."
            npc: 6
            near-distance: 100
            completion: npc
            next: guard-leader-found
            conditions:
              - item: friend_sword
                amount: 2
                consume: true
              - region: harbour
          guard-leader-found:
            type: finish
            text: "Znaleziono: <npc:6>"
          captain-pissed-off:
            type: fail
            text: "Rozmowa nie przyniosła niczego dobrego."
          other-ending:
            type: finish
            text: "Inny koniec."
    """

    private fun objective(next: String = "", extra: String = "") = """
        title: T
        objectives:
          start:
            type: start
            text: A
            $next
            $extra
          finish: {type: finish, text: F}
          fail: {type: fail, text: X}
          other: B
    """

    @Test
    fun `a quest is read with its objectives, conditions and checklists`() {
        val quest = read(landfall)
        assertEquals("Lądowanie", quest.title)
        assertEquals(listOf("start", "seek-adventure", "seek-wealth", "guard-leader-found", "captain-pissed-off", "other-ending"), quest.objectives.keys.toList())
        val start = quest.objectives.getValue("start")
        assertEquals(ObjectiveType.START, start.type)
        assertEquals(listOf("seek-adventure", "seek-wealth", "captain-pissed-off"), start.successors)
        assertEquals(listOf(ChecklistLine("Porozmawiaj z kapitanem", false)), start.checklist)
        assertEquals(listOf(ChecklistLine("Porozmawiaj z kapitanem", true), ChecklistLine("Odszukaj Gildię Poszukiwaczy", false)), quest.objectives.getValue("seek-adventure").checklist)

        val wealth = quest.objectives.getValue("seek-wealth")
        assertEquals(6, wealth.npc)
        assertEquals(100, wealth.nearDistance)
        assertEquals(Completion.NPC, wealth.completion)
        assertEquals(listOf("item", "region"), wealth.conditions.map(ObjectiveConditionValue::name))
        assertEquals(Wanted("friend_sword", 2, true), wealth.conditions[0].value)
        assertEquals("harbour", wealth.conditions[1].value)
    }

    @Test
    fun `a stage without next leads to the first finish, and an ending to nothing`() {
        val quest = read(landfall)
        assertEquals("guard-leader-found", quest.objectives.getValue("seek-adventure").next)
        assertNull(quest.objectives.getValue("other-ending").next)
        assertEquals(Completion.DIALOGUE, quest.objectives.getValue("seek-adventure").completion)
    }

    @Test
    fun `an objective written as text alone is a stage`() {
        val other = read(objective()).objectives.getValue("other")
        assertEquals(ObjectiveType.STATE, other.type)
        assertEquals("B", other.text)
        assertEquals("finish", other.next)
    }

    @Test
    fun `a quest moves forward along next and branches, to any ending, and never to a start`() {
        val quest = read(landfall)
        assertTrue(quest.allowsMove("start", "seek-wealth"))
        assertFalse(quest.allowsMove("seek-adventure", "seek-wealth"))
        assertTrue(quest.allowsMove("seek-adventure", "other-ending"))
        assertTrue(quest.allowsMove("seek-adventure", "captain-pissed-off"))
        assertFalse(quest.allowsMove("seek-adventure", "start"))
        assertFalse(quest.allowsMove("start", "nowhere"))
    }

    @Test
    fun `a quest begins at its first start, or at the start asked for`() {
        val quest = read(landfall)
        assertEquals("start", quest.entry())
        assertEquals("start", quest.entry("start"))
        assertNull(quest.entry("seek-wealth"))
        assertEquals(listOf("start"), quest.predecessorsOf("seek-wealth"))
        assertEquals(listOf("guard-leader-found", "other-ending"), quest.all(ObjectiveType.FINISH))
        assertTrue(quest.isReachedByMove("other-ending"))
        assertFalse(quest.isReachedByMove("start"))
    }

    @Test
    fun `a quest without an objective of each type but state fails naming what is missing`() =
        assertContains(failure("title: T\nobjectives:\n  start: {type: start, text: A}\n  done: {type: finish, text: F}"), "none is fail")

    @Test
    fun `a next naming no objective fails listing the objectives`() =
        assertContains(failure(objective("next: away")), "Value at \"objectives.start.next\" is \"away\", which names no objective; the objectives are: start, finish, fail, other")

    @Test
    fun `an objective leading to itself or to a start fails`() {
        assertContains(failure(objective("next: start")), "names the objective itself")
        assertContains(
            failure("title: T\nobjectives:\n  a: {type: start, text: A, branches: [b]}\n  b: {type: start, text: B}\n  f: {type: finish, text: F}\n  x: {type: fail, text: X}"),
            "Value at \"objectives.a.branches[1]\" is \"b\", a start",
        )
    }

    @Test
    fun `a loop fails naming its objectives`() =
        assertContains(
            failure("title: T\nobjectives:\n  s: {type: start, text: S, next: a}\n  a: {text: A, next: b}\n  b: {text: B, next: a}\n  f: {type: finish, text: F}\n  x: {type: fail, text: X}"),
            "loop through a → b → a",
        )

    @Test
    fun `an ending with next or branches fails`() =
        assertContains(failure("title: T\nobjectives:\n  s: {type: start, text: S}\n  f: {type: finish, text: F, branches: [x]}\n  x: {type: fail, text: X}"), "objectives.f.branches\" follows an ending")

    @Test
    fun `completion and near-distance fail without what they need`() {
        assertContains(failure(objective(extra = "completion: npc")), "objectives.start.completion\" is npc, which needs npc")
        assertContains(failure(objective(extra = "completion: auto")), "is auto, which needs conditions")
        assertContains(failure(objective(extra = "near-distance: 5")), "objectives.start.near-distance\" needs npc")
        assertContains(failure(objective(extra = "completion: sometimes")), "the completions are: auto, npc, dialogue")
    }

    @Test
    fun `a kill condition names a creature and how many`() {
        val killing = QuestReader(mapOf(Kills.NAME to Kills.KIND)) {}
        fun read(entry: String) = QuestFiles.parse("hunt", objective(extra = "conditions: [$entry]").trimIndent(), killing)
        val target = read("{kill: minecraft:zombie, amount: 3}").objectives.getValue("start").conditions.single().value
        assertEquals(KillTarget(EntityType.ZOMBIE, 3), target)
        assertEquals(KillTarget(EntityType.SKELETON, 1), read("{kill: skeleton}").objectives.getValue("start").conditions.single().value)
        assertContains(assertFailsWith<ConfigurationValueException> { read("{kill: player}") }.message.orEmpty(), "names no creature")
        assertContains(assertFailsWith<ConfigurationValueException> { read("{kill: zombie, amount: 0}") }.message.orEmpty(), "is not a number above 0")
    }

    @Test
    fun `a condition names exactly one kind and only its keys`() {
        assertContains(failure(objective(extra = "conditions: [{kill: zombie}]")), "conditions[1]\" names no kind of condition; the kinds are: item, region")
        assertContains(failure(objective(extra = "conditions: [{item: a, region: b}]")), "names the kinds item and region")
        assertContains(failure(objective(extra = "conditions: [{region: b, amount: 2}]")), "conditions[1].amount\" is a key a condition region does not have")
        assertContains(failure(objective(extra = "conditions: [{item: nothing}]")), "conditions[1].item\" names no item")
    }

    @Test
    fun `an unknown key fails listing the keys`() {
        assertContains(failure("id: landfall\n" + landfall.trimIndent()), "Value at \"id\" is a key a quest does not have; a quest has: title, objectives")
        assertContains(failure(objective(extra = "rewards: 5")), "an objective has: type, text, npc")
    }

    @Test
    fun `an objective id that cannot be one fails naming it`() =
        assertContains(failure("title: T\nobjectives:\n  _a: {type: start, text: A}\n  f: {type: finish, text: F}\n  x: {type: fail, text: X}"), "objectives._a\" is under a key")

    @Test
    fun `a text that cannot be shown fails naming its place`() =
        assertContains(failure(objective(extra = "checklist: ['<nope>']")), "Value at \"objectives.start.checklist[1]\" cannot be shown: <nope> is no tag")

    @Test
    fun `a type that is none fails listing the types`() =
        assertContains(failure(objective().replace("type: start", "type: begin")), "is \"begin\"; the types are: start, state, finish, fail")
}
