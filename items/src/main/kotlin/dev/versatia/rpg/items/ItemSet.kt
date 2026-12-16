package dev.versatia.rpg.items

/**
 * A set of items.yml: types given together by `/items give`, such as the four parts of an armor. The set takes the
 * parameters of its types: one a type requires is required of the set, and a name several types share is one parameter
 * whose value goes to each of them.
 */
internal data class ItemSet(val id: String, val types: List<ItemType>) {
    /** The parameters some type of the set requires. */
    val requiredParameters = types.flatMap { it.requiredParameters }.distinct()

    /** The parameters some type of the set may have, none of which any type requires. */
    val optionalParameters = types.flatMap { it.optionalParameters }.distinct().filter { it !in requiredParameters }

    /** The names of all values the items of the set may be made with, the required ones first. */
    val parameters get() = requiredParameters + optionalParameters

    /** What is wrong with [parameters] for the set, with the parameters plugins [added] and the values they take, null when nothing. */
    fun problemOf(parameters: Map<String, String>, added: Map<String, List<String>> = emptyMap()) = problemOf(requiredParameters, this.parameters, parameters, added)

    /** The part of the [parameters] of the set that [type] takes, with those plugins [added] to it. */
    fun parametersFor(type: ItemType, parameters: Map<String, String>, added: Set<String> = emptySet()) = parameters.filterKeys { it in type.parameters || it in added }
}
