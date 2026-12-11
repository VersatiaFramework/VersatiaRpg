package dev.versatia.rpg.skills.registry

import dev.versatia.di.LocalBean

/** The skills registered now, in the order their plugins started. Server thread only. */
@LocalBean
internal class SkillRegistry {
    private val skills = LinkedHashMap<String, RegisteredSkill>()

    operator fun get(id: String) = skills[id]

    operator fun contains(id: String) = id in skills

    val ids get() = skills.keys.toList()

    /** The skill [id], else a failure naming the registered ones. */
    fun require(id: String) = skills[id]
        ?: throw IllegalArgumentException("No skill \"$id\" is registered; registered: ${skills.keys.joinToString { "\"$it\"" }.ifEmpty { "none" }}")

    /** Registers every skill of one plugin, or none of them when an id is taken already. */
    fun register(added: List<RegisteredSkill>) {
        added.groupBy { it.id }.filterValues { it.size > 1 }.keys.firstOrNull()?.let {
            throw IllegalArgumentException("Two @Skill classes register the skill \"$it\"; give each of them an id of its own")
        }
        added.firstNotNullOfOrNull { skill -> skills[skill.id]?.let { skill to it } }?.let { (skill, taken) ->
            throw IllegalArgumentException("The skill \"${skill.id}\" is registered by ${taken.owner} already; give this one another id")
        }
        added.forEach { skills[it.id] = it }
    }

    /** Removes the skills of [owner], returning them. */
    fun withdraw(owner: String) = skills.values.filter { it.owner == owner }.onEach { skills.remove(it.id) }
}
