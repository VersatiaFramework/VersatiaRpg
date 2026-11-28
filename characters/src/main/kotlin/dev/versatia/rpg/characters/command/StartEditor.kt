package dev.versatia.rpg.characters.command

import dev.versatia.di.LocalBean
import dev.versatia.rpg.characters.CharacterTexts
import dev.versatia.rpg.characters.config.CharacterSettings
import dev.versatia.rpg.characters.config.StartPart
import dev.versatia.rpg.characters.config.StartSettings
import dev.versatia.text.arg
import java.io.IOException
import java.util.logging.Logger
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

/**
 * `/characters start`: shows what new characters start with, and sets or clears a part of it for every class or for
 * one class. A part is set from the admin: where they stand, what they carry, the effects they have.
 */
@LocalBean
internal class StartEditor(
    private val settings: CharacterSettings,
    private val starts: StartSettings,
    private val texts: CharacterTexts,
    private val logger: Logger,
) {
    fun show(sender: CommandSender) {
        val every = starts.of(null)
        texts.send(sender, "start.heading")
        texts.send(sender, "start.every-class", arg("location", every.location), arg("items", every.inventory.size), arg("effects", every.effects.size))
        for (classId in settings.classes) {
            val own = starts[classId]
            val parts = listOfNotNull(
                own.location?.let { texts.get("start.own.location", arg("location", it)) },
                own.inventory?.let { texts.get("start.own.inventory", arg("count", it.size)) },
                own.effects?.let { texts.get("start.own.effects", arg("count", it.size)) },
            ).ifEmpty { listOf(texts.get("start.own.none")) }
            texts.send(sender, "start.class", texts.classArgument(classId), arg("parts", parts))
        }
    }

    /** Sets [part] of the start of [classId] (every class for null) from what [player] has now. */
    fun set(player: Player, part: StartPart, classId: String?) {
        if (!knows(player, classId)) return
        val saved = save(player) {
            starts.update(classId) { start ->
                when (part) {
                    StartPart.LOCATION -> start.copy(location = player.location.clone())
                    StartPart.INVENTORY -> start.copy(inventory = carried(player))
                    StartPart.EFFECTS -> start.copy(effects = player.activePotionEffects.toList())
                }
            }
        }
        if (saved) texts.send(player, "start.set.${part.id}", target(classId), result(classId, part))
    }

    /** Removes [part] from the start of [classId] (every class for null), so that the next level gives it. */
    fun clear(sender: CommandSender, part: StartPart, classId: String?) {
        if (!knows(sender, classId)) return
        if (save(sender) { starts.update(classId) { it.without(part) } }) texts.send(sender, "start.cleared.${part.id}", target(classId), result(classId, part))
    }

    private fun knows(sender: CommandSender, classId: String?): Boolean {
        if (classId == null || classId in settings.classes) return true
        texts.send(sender, "play.unknown-class", arg("id", classId), arg("classes", settings.classes.joinToString()))
        return false
    }

    private fun save(sender: CommandSender, change: () -> Unit) = try {
        change()
        true
    } catch (error: IOException) {
        logger.warning("Writing ${StartSettings.FILE} failed: ${error.message}")
        texts.send(sender, "start.failed", arg("error", error.message ?: error.javaClass.simpleName))
        false
    }

    private fun target(classId: String?) =
        arg("target", if (classId == null) texts.get("start.target.every-class") else texts.get("start.target.class", texts.classArgument(classId)))

    /** `{location}` or `{count}` of the message after a change of [part]: the part of the start that now applies. */
    private fun result(classId: String?, part: StartPart) = starts.of(classId).let {
        when (part) {
            StartPart.LOCATION -> arg("location", it.location)
            StartPart.INVENTORY -> arg("count", it.inventory.size)
            StartPart.EFFECTS -> arg("count", it.effects.size)
        }
    }

    private fun carried(player: Player) = player.inventory.contents.withIndex()
        .mapNotNull { (slot, item) -> item?.takeUnless { it.isEmpty }?.let { slot to it.clone() } }
        .toMap()
}
