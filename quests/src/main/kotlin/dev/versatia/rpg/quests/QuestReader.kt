package dev.versatia.rpg.quests

import dev.versatia.util.config.ConfigurationValueException

/**
 * Reads a quest file into a [Quest], failing at its first mistake with an error naming the place. A quest has at least
 * one objective of each type but `state`; a stage names objectives in `next` and `branches`, never itself nor a start,
 * and every way through them ends at a finish or a fail. The conditions of an objective are entries of the [kinds];
 * [checkText] throws for a text that cannot be shown.
 */
internal class QuestReader(private val kinds: Map<String, ConditionKind>, private val checkText: (String) -> Unit = {}) {
    fun read(id: String, root: QuestValue): Quest {
        root.only(ROOT_KEYS, "a quest")
        val title = text(root[TITLE])
        val list = root[OBJECTIVES]
        if (list.keys.isEmpty()) list.fail("holds no objective")
        val types = list.keys.associateWith { type(list[it].also { value -> key(value, it) }) }
        val missing = REQUIRED.filter { it !in types.values }
        if (missing.isNotEmpty()) list.fail("needs an objective of each type start, finish and fail; none is ${missing.joinToString(" or ") { it.key }}")
        val firstFinish = types.entries.first { it.value == ObjectiveType.FINISH }.key
        val objectives = types.mapValues { (objective, type) -> objective(list[objective], objective, type, types, firstFinish) }
        loops(objectives)?.let { list.fail("loop through ${it.joinToString(" → ")}; every way from a start ends at a finish or a fail") }
        return Quest(id, title, objectives)
    }

    private fun type(value: QuestValue): ObjectiveType {
        if (!value.isMap) return ObjectiveType.STATE
        val type = value[TYPE].takeUnless { it.isAbsent } ?: return ObjectiveType.STATE
        val name = type.string()
        return ObjectiveType.entries.firstOrNull { it.key == name } ?: type.fail("is \"$name\"; the types are: ${ObjectiveType.entries.joinToString { it.key }}")
    }

    private fun objective(value: QuestValue, id: String, type: ObjectiveType, types: Map<String, ObjectiveType>, firstFinish: String): Objective {
        if (!value.isMap) return Objective(id, text(value), type, null, 0, Completion.DIALOGUE, firstFinish, emptyList(), emptyList(), emptyList())
        value.only(OBJECTIVE_KEYS, "an objective")
        val npc = value[NPC].takeUnless { it.isAbsent }?.let { npc -> npc.int().also { if (it < 0) npc.fail("is no NPC's number") } }
        val near = value[NEAR_DISTANCE].takeUnless { it.isAbsent }?.let { near -> near.int().also { if (it < 1) near.fail("is not a number of blocks above 0") } } ?: 0
        if (near > 0 && npc == null) value[NEAR_DISTANCE].fail("needs npc, the NPC it measures the distance to")
        val completionValue = value[COMPLETION]
        val completion = completionValue.takeUnless { it.isAbsent }?.let { completion ->
            val name = completion.string()
            Completion.entries.firstOrNull { it.key == name } ?: completion.fail("is \"$name\"; the completions are: ${Completion.entries.joinToString { it.key }}")
        } ?: Completion.DIALOGUE
        val conditions = value[CONDITIONS].takeUnless { it.isAbsent }?.list().orEmpty().map(::condition)
        if (completion == Completion.NPC && npc == null) completionValue.fail("is npc, which needs npc, the NPC whose right click completes the objective")
        if (completion == Completion.AUTO && conditions.isEmpty()) completionValue.fail("is auto, which needs conditions, whose meeting completes the objective")
        val checklist = value[CHECKLIST].takeUnless { it.isAbsent }?.list().orEmpty().map(::line)
        val nextValue = value[NEXT]
        val branchesValue = value[BRANCHES]
        if (type.isEnding) {
            listOf(nextValue, branchesValue).firstOrNull { !it.isAbsent }?.fail("follows an ending, which ends the quest")
            return Objective(id, text(value[TEXT]), type, npc, near, completion, null, emptyList(), conditions, checklist)
        }
        val next = nextValue.takeUnless { it.isAbsent }?.let { successor(it, id, types) } ?: firstFinish
        val branches = branchesValue.takeUnless { it.isAbsent }?.list().orEmpty().map { successor(it, id, types) }
        return Objective(id, text(value[TEXT]), type, npc, near, completion, next, branches, conditions, checklist)
    }

    private fun successor(value: QuestValue, id: String, types: Map<String, ObjectiveType>) = value.string().also {
        when {
            it !in types -> value.fail("is \"$it\", which names no objective; the objectives are: ${types.keys.joinToString()}")
            it == id -> value.fail("names the objective itself")
            types[it] == ObjectiveType.START -> value.fail("is \"$it\", a start, which nothing moves to; a quest goes from a start through stages to an ending")
        }
    }

    private fun condition(value: QuestValue): ObjectiveConditionValue {
        if (!value.isMap) value.fail("is not a condition: a map of a kind (${kinds.keys.joinToString()}) and its keys")
        val named = value.keys.filter { it in kinds }
        val kind = named.singleOrNull() ?: value.fail(
            if (named.isEmpty()) "names no kind of condition; the kinds are: ${kinds.keys.joinToString()}" else "names the kinds ${named.joinToString(" and ")}; a condition is one",
        )
        val allowed = listOf(kind) + kinds.getValue(kind).keys
        value.only(allowed, "a condition $kind")
        return ObjectiveConditionValue(kind, reading(value, kind) { kinds.getValue(kind).read(value) }, kinds.getValue(kind))
    }

    // What a kind's read throws besides an error naming the place is still a mistake of the file, named here
    private fun <T> reading(value: QuestValue, kind: String, read: () -> T) = try {
        read()
    } catch (e: ConfigurationValueException) {
        throw e
    } catch (e: RuntimeException) {
        value.fail("cannot be read as a condition $kind: ${e.message}")
    }

    private fun line(value: QuestValue): ChecklistLine {
        if (!value.isMap) return ChecklistLine(text(value), false)
        value.only(LINE_KEYS, "a checklist line")
        return ChecklistLine(text(value[TEXT]), value[DONE].takeUnless { it.isAbsent }?.boolean() ?: false)
    }

    /** The objectives of a loop, the first one again at the end, or null when every way ends. */
    private fun loops(objectives: Map<String, Objective>): List<String>? {
        val done = HashSet<String>()
        val path = ArrayList<String>()
        fun visit(id: String): List<String>? {
            if (id in done) return null
            if (id in path) return path.subList(path.indexOf(id), path.size) + id
            path += id
            objectives.getValue(id).successors.firstNotNullOfOrNull(::visit)?.let { return it }
            path.removeLast()
            done += id
            return null
        }
        return objectives.keys.firstNotNullOfOrNull(::visit)
    }

    private fun text(value: QuestValue) = value.string().also {
        if (it.isBlank()) value.fail("is empty")
        try {
            checkText(it)
        } catch (e: RuntimeException) {
            value.fail("cannot be shown: ${e.message}")
        }
    }

    private fun key(value: QuestValue, key: String) {
        if (!NAME.matches(key)) value.fail("is under a key that cannot name an objective: $NAMING")
    }

    private fun QuestValue.only(allowed: List<String>, what: String) {
        if (!isMap) fail("is not $what: a map of ${allowed.joinToString()}")
        (keys - allowed.toSet()).firstOrNull()?.let { this[it].fail("is a key $what does not have; $what has: ${allowed.joinToString()}") }
    }

    companion object {
        val NAME = Regex("[a-z0-9][a-z0-9_-]{0,63}")
        const val NAMING = "1 to 64 lower-case letters, digits, _ or -, the first a letter or a digit"

        private const val TITLE = "title"
        private const val OBJECTIVES = "objectives"
        private const val TYPE = "type"
        private const val TEXT = "text"
        private const val NPC = "npc"
        private const val NEAR_DISTANCE = "near-distance"
        private const val COMPLETION = "completion"
        private const val NEXT = "next"
        private const val BRANCHES = "branches"
        private const val CONDITIONS = "conditions"
        private const val CHECKLIST = "checklist"
        private const val DONE = "done"

        private val ROOT_KEYS = listOf(TITLE, OBJECTIVES)
        private val OBJECTIVE_KEYS = listOf(TYPE, TEXT, NPC, NEAR_DISTANCE, COMPLETION, NEXT, BRANCHES, CONDITIONS, CHECKLIST)
        private val LINE_KEYS = listOf(TEXT, DONE)
        private val REQUIRED = listOf(ObjectiveType.START, ObjectiveType.FINISH, ObjectiveType.FAIL)
    }
}
