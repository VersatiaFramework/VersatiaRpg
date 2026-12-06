package dev.versatia.rpg.monsters

import dev.versatia.util.config.ConfigurationValueException

/**
 * A value of a file of VersatiaRpg-Monsters, at [place], its path in the file (`levels.3.health`). Every getter, and
 * [fail], throws an error naming the place.
 */
class MonsterValue internal constructor(private val value: Any?, val place: String) {
    /** True when the file has nothing here. */
    val isAbsent get() = value == null
    val isMap get() = value is Map<*, *>

    /** Text, a number or a boolean as text. */
    fun string(): String = when (value) {
        is String -> value
        is Number, is Boolean -> value.toString()
        null -> fail("is missing")
        else -> fail("is not text")
    }

    fun int(): Int = value as? Int ?: fail("is not a whole number")

    /** A number, whole or not. */
    fun double(): Double = (value as? Number)?.toDouble() ?: fail("is not a number")

    fun boolean(): Boolean = value as? Boolean ?: fail("is not true or false")

    fun list(): List<MonsterValue> = (value as? List<*> ?: fail("is not a list")).mapIndexed { index, item -> MonsterValue(item, "$place[${index + 1}]") }

    /** The keys of a map, in the order of the file. */
    val keys: Set<String> get() = map().keys

    /** The value under [key] of a map; [isAbsent] when the map has none. */
    operator fun get(key: String) = MonsterValue(map()[key], if (place.isEmpty()) key else "$place.$key")

    /** Fails unless every key of the map is one of [allowed], naming the first other one and what may be written. */
    fun only(allowed: Collection<String>) {
        val unknown = keys.firstOrNull { it !in allowed } ?: return
        get(unknown).fail("is not a key of ${place.ifEmpty { "the file" }}; the keys are: ${allowed.joinToString()}")
    }

    fun fail(reason: String): Nothing = throw ConfigurationValueException(if (place.isEmpty()) "The file $reason" else "Value at \"$place\" $reason")

    private fun map(): Map<String, Any?> =
        (value as? Map<*, *> ?: fail(if (value == null) "is missing" else "is not a map")).entries.associate { (key, item) -> key.toString() to item }
}
