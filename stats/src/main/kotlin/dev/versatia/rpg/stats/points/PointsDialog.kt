package dev.versatia.rpg.stats.points

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.rpg.characters.Characters
import dev.versatia.rpg.stats.Stats
import dev.versatia.rpg.stats.config.PointSettings
import dev.versatia.text.arg
import io.papermc.paper.dialog.Dialog
import io.papermc.paper.registry.data.dialog.ActionButton
import io.papermc.paper.registry.data.dialog.DialogBase
import io.papermc.paper.registry.data.dialog.action.DialogAction
import io.papermc.paper.registry.data.dialog.body.DialogBody
import io.papermc.paper.registry.data.dialog.type.DialogType
import java.util.UUID
import java.util.logging.Level
import java.util.logging.Logger
import net.kyori.adventure.audience.Audience
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.JoinConfiguration
import net.kyori.adventure.text.event.ClickCallback
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.entity.Player

/**
 * The window a click on the stats icon opens: the points of the five stats, each with a minus that takes a staged
 * point back and a plus that stages one, and a confirm button that saves the staged points for good. A click changes
 * the window only; the window then opens again with the new staged points. Registered only while
 * VersatiaRpg-Characters is on the server.
 */
@ConditionalOnPlugin("VersatiaRpg-Characters", "VersatiaModule-Database")
@LocalBean
internal class PointsDialog(
    private val points: StatPoints,
    private val characters: Characters,
    private val stats: Stats,
    private val settings: PointSettings,
    private val messages: Messages,
    private val logger: Logger,
) {
    fun open(player: Player) {
        val character = characters[player] ?: return messages["points.no-character"].send(player)
        val base = points[player] ?: return messages["points.not-loaded"].send(player)
        safely(player) { show(player, character.id, base, base, saved = false) }
    }

    private fun show(player: Player, characterId: UUID, base: CharacterPoints, staged: CharacterPoints, saved: Boolean) {
        if (!player.isOnline || characters[player]?.id != characterId) return
        val level = player.level
        val pool = Allocation.available(level, staged, settings.starting, settings.perLevel)
        val lines = buildList {
            add(messages["points.pool"].get(arg("points", pool)))
            if (pool < 0) add(messages["points.deficit"].get(arg("points", -pool)))
            if (saved) add(messages["points.saved"].get())
            add(messages["points.hint"].get())
            add(Component.newline())
            addAll(statLines(player, characterId, base, staged, level))
        }
        val text = Component.join(JoinConfiguration.separator(Component.newline()), lines)
        val width = (lines.maxOf { PLAIN.serialize(it).length } * CHAR_WIDTH).coerceIn(WIDTH, MAX_WIDTH)
        val confirm = ActionButton.builder(messages["points.confirm"].get())
            .width(BUTTON_WIDTH)
            .action(
                DialogAction.customClick(
                    { _, audience ->
                        val clicker = audience as? Player ?: return@customClick
                        if (clicker.uniqueId != player.uniqueId) return@customClick
                        safely(clicker) { confirm(clicker, characterId, base, staged) }
                    },
                    ClickCallback.Options.builder().uses(1).build(),
                ),
            )
            .build()
        val dialog = Dialog.create { builder ->
            builder.empty()
                .base(DialogBase.builder(messages["points.title"].get()).body(listOf(DialogBody.plainMessage(text, width))).build())
                .type(DialogType.multiAction(listOf(confirm)).build())
        }
        player.showDialog(dialog)
    }

    /** The five stats as one list whose names all start at the same x, each changeable by its minus and plus. */
    private fun statLines(
        player: Player,
        characterId: UUID,
        base: CharacterPoints,
        staged: CharacterPoints,
        level: Int,
    ): List<Component> {
        val names = PointStat.entries.associateWith { stat ->
            val key = settings.statOf(stat)
            if (key in stats) stats.nameOf(key) else Component.text(stat.id)
        }
        val nameWidth = names.values.maxOf { PLAIN.serialize(it).length }
        return PointStat.entries.map { stat ->
            val name = names.getValue(stat)
            val padding = " ".repeat(nameWidth - PLAIN.serialize(name).length)
            Component.empty()
                .append(minus(player, characterId, base, staged, stat, level))
                .append(Component.text(" "))
                .append(name)
                .append(Component.text(padding))
                .append(Component.text(": "))
                .append(Component.text(staged[stat]))
                .append(Component.text(" "))
                .append(plus(player, characterId, base, staged, stat, level))
        }
    }

    private fun minus(
        player: Player,
        characterId: UUID,
        base: CharacterPoints,
        staged: CharacterPoints,
        stat: PointStat,
        level: Int,
    ): Component {
        if (!Allocation.canMinus(base, staged, stat, level, settings.starting, settings.perLevel)) {
            return messages["points.minus-off"].get()
        }
        return messages["points.minus"].get()
            .clickEvent(callback(player, characterId, base, staged, stat, -1))
    }

    private fun plus(
        player: Player,
        characterId: UUID,
        base: CharacterPoints,
        staged: CharacterPoints,
        stat: PointStat,
        level: Int,
    ): Component {
        if (!Allocation.canPlus(level, staged, settings.starting, settings.perLevel)) {
            return messages["points.plus-off"].get()
        }
        return messages["points.plus"].get()
            .clickEvent(callback(player, characterId, base, staged, stat, 1))
    }

    private fun confirm(clicker: Player, characterId: UUID, base: CharacterPoints, staged: CharacterPoints) {
        if (characters[clicker]?.id != characterId) {
            messages[if (characters[clicker] == null) "points.no-character" else "points.stale"].send(clicker)
            return
        }
        val fresh = points[clicker]
        if (fresh == null) {
            messages["points.not-loaded"].send(clicker)
            return
        }
        // Changed elsewhere since drawn: restart from the saved points instead of overwriting them.
        if (fresh != base) {
            show(clicker, characterId, fresh, fresh, saved = false)
            return
        }
        if (points.save(clicker, staged)) {
            show(clicker, characterId, staged, staged, saved = true)
        } else if (Allocation.canConfirm(clicker.level, staged.clamped(), settings.starting, settings.perLevel)) {
            messages["points.not-loaded"].send(clicker)
        } else {
            // Below what the level earned: reopen with the deficit spelled out, nothing saved.
            show(clicker, characterId, base, staged, saved = false)
        }
    }

    /**
     * A staged change's click: [delta] of [stat] on [staged], the points the window was drawn with, rechecked at the
     * click against the saved points, the current level and the pool rules — a window left open long can be stale in
     * all three. Every click is single-use and redraws the window.
     */
    private fun callback(
        player: Player,
        characterId: UUID,
        base: CharacterPoints,
        staged: CharacterPoints,
        stat: PointStat,
        delta: Int,
    ) =
        ClickEvent.callback(
            ClickCallback<Audience> { audience ->
                val clicker = audience as? Player ?: return@ClickCallback
                if (clicker.uniqueId != player.uniqueId) return@ClickCallback
                safely(clicker) {
                    if (characters[clicker]?.id != characterId) {
                        messages[if (characters[clicker] == null) "points.no-character" else "points.stale"].send(clicker)
                        return@safely
                    }
                    val fresh = points[clicker]
                    if (fresh == null) {
                        messages["points.not-loaded"].send(clicker)
                        return@safely
                    }
                    // Changed elsewhere since drawn: restart staging from the saved points, drop the click.
                    if (fresh != base) {
                        show(player, characterId, fresh, fresh, saved = false)
                        return@safely
                    }
                    val level = clicker.level
                    val allowed = if (delta > 0) {
                        Allocation.canPlus(level, staged, settings.starting, settings.perLevel)
                    } else {
                        Allocation.canMinus(base, staged, stat, level, settings.starting, settings.perLevel)
                    }
                    if (!allowed) {
                        show(player, characterId, base, staged, saved = false)
                        return@safely
                    }
                    show(player, characterId, base, staged.with(stat, staged[stat] + delta), saved = false)
                }
            },
            ClickCallback.Options.builder().uses(1).build(),
        )

    private fun safely(player: Player, block: () -> Unit) {
        try {
            block()
        } catch (exception: Exception) {
            logger.log(Level.SEVERE, "Could not show the distribution window to player ${player.uniqueId}.", exception)
        }
    }

    private companion object {
        val PLAIN = PlainTextComponentSerializer.plainText()

        /** Same width as a dialogue choice; stat lines widen the window only as far as their longest line needs. */
        const val WIDTH = 250
        const val MAX_WIDTH = 1024
        const val CHAR_WIDTH = 7
        const val BUTTON_WIDTH = 200
    }
}
