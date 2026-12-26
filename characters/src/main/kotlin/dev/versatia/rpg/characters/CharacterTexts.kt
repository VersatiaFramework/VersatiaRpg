package dev.versatia.rpg.characters

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.rpg.characters.config.CharacterSettings
import dev.versatia.text.Argument
import dev.versatia.text.arg
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.time.Duration
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component

/** The messages of the plugin, in one place; every text comes from `messages/characters.yml`. */
@LocalBean
internal class CharacterTexts(private val messages: Messages, private val settings: CharacterSettings) {
    fun send(audience: Audience, key: String, vararg arguments: Argument) = messages[key].send(audience, *arguments)

    fun get(key: String, vararg arguments: Argument): Component = messages[key].get(*arguments)

    /** The name of a class as `class.<id>` gives it, or the bare id for a class config.yml no longer lists; `class.unassigned` for null, a character without a class. */
    fun className(classId: String?): Component =
        if (classId == null) messages[UNASSIGNED].get() else messages.getOrNull("class.$classId")?.get() ?: Component.text(classId)

    fun classArgument(classId: String?) = arg("class", className(classId))

    /** `{class}` and `{slot}` of a character's slot. */
    fun slotArguments(slot: Int, classId: String?) = arrayOf(classArgument(classId), arg("slot", slot))

    /** `{hours}` and `{minutes}` of a play time. */
    fun playTime(time: Duration) = arrayOf(arg("hours", time.inWholeHours), arg("minutes", time.inWholeMinutes % 60))

    fun date(instant: Instant) = arg("created", DATE.format(instant.atZone(ZoneId.systemDefault())))

    /** `{seconds}` of a time left, rounded up and at least 1, so that a player never reads that something ends in 0 s. */
    fun secondsLeft(left: Duration) = arg("seconds", ((left.inWholeMilliseconds + 999) / 1000).coerceAtLeast(1))

    /** Every class of config.yml needs its name, so a missing one fails the start or the reload instead of a message. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun checkClassNames() {
        val missing = (settings.classes + UNASSIGNED.removePrefix("class.")).filter { "class.$it" !in messages }
        check(missing.isEmpty()) {
            "messages/characters.yml names no class ${missing.joinToString { "\"$it\"" }} that config.yml lists: add its name " +
                "under class:, such as ${missing.first()}: \"...\""
        }
    }

    private companion object {
        const val UNASSIGNED = "class.unassigned"
        val DATE: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    }
}
