package dev.versatia.rpg.stats.points

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.messages.Messages
import dev.versatia.rpg.characters.Characters
import dev.versatia.rpg.stats.Stats
import dev.versatia.rpg.stats.config.PointSettings
import dev.versatia.task.PluginScope
import dev.versatia.text.arg
import kotlinx.coroutines.launch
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
import org.bukkit.entity.Player

/**
 * The window a click on the stats icon opens: the points of the five stats, each with a minus that takes a staged
 * point back and a plus that stages one, a confirm button that saves the staged points for good and a close button
 * under it. A click changes the window only; the window stays open (`after_action: none`, the dialogue's way) while
 * the server swaps in the new staged points, so there is no close-and-reopen flicker. With nothing left to give out
 * the window is the saved points only, without buttons. Registered only while VersatiaRpg-Characters is on the
 * server.
 */
@ConditionalOnPlugin("VersatiaRpg-Characters", "VersatiaModule-Database")
@LocalBean
internal class PointsDialog(
    private val points: StatPointsImpl,
    private val characters: Characters,
    private val stats: Stats,
    private val settings: PointSettings,
    private val messages: Messages,
    private val scope: PluginScope,
    private val logger: Logger,
) {
    fun open(player: Player) {
        val character = characters[player] ?: return messages["points.no-character"].send(player)
        val base = points[player] ?: return sendMissing(player)
        safely(player) { show(player, character.id, base, base, saved = false) }
    }

    private fun sendMissing(player: Player) =
        messages[if (points.check(player) == PointsState.FAILED) "points.load-failed" else "points.not-loaded"].send(player)

    private fun show(player: Player, characterId: UUID, base: CharacterPoints, staged: CharacterPoints, saved: Boolean) {
        if (!player.isOnline || characters[player]?.id != characterId) return
        val level = player.level
        val pool = Allocation.available(level, staged, settings.starting, settings.perLevel)
        val head = buildList {
            add(messages["points.pool"].get(arg("points", pool)))
            if (pool < 0) add(messages["points.deficit"].get(arg("points", -pool)))
            if (saved) add(messages["points.saved"].get())
            add(messages["points.hint"].get())
            add(Component.newline())
        }
        // The stat rows form one block in fixed columns; it is centred in the text width the window ends up with,
        // which the widest line (often the hint, or the deficit spelled out) decides.
        val (statsAtEdge, blockWidth) = statLines(player, characterId, base, staged, level, centerPad = 0)
        val textTarget = maxOf(
            DialogTextAlignment.innerWidth(WIDTH),
            (head + statsAtEdge).maxOf(DialogTextAlignment::width) + DialogTextAlignment.MIN_PADDING,
        )
        val centerPad = ((textTarget - blockWidth) / 2).coerceAtLeast(0)
        val lines = head + if (centerPad > 0) statLines(player, characterId, base, staged, level, centerPad).first else statsAtEdge
        // Every line padded to one pixel width: the client centres each line, so equal widths align them all left.
        val (padded, textWidth) = DialogTextAlignment.pad(lines, DialogTextAlignment.innerWidth(WIDTH))
        val text = Component.join(JoinConfiguration.separator(Component.newline()), padded)
        val bodyWidth = textWidth + 2 * DialogTextAlignment.TEXT_INSET
        // Whether the window may close on a click: without buttons there is nothing to click, so it closes as
        // before; with buttons the window stays open while the server swaps its content (see showAgain).
        val locked = pool != 0 || staged != base
        val dialogBase = DialogBase.builder(messages["points.title"].get())
            .body(listOf(DialogBody.plainMessage(text, bodyWidth)))
            .pause(!locked)
            .afterAction(if (locked) DialogBase.DialogAfterAction.NONE else DialogBase.DialogAfterAction.CLOSE)
            .build()
        // Nothing left to give out and nothing staged: the saved points only, no button left to press.
        val type = if (!locked) {
            DialogType.notice()
        } else {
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
            // With after_action none the client never closes the window itself, so closing goes through the server:
            // the staged points live only in this window and go with it.
            val close = ActionButton.builder(messages["points.close"].get())
                .width(BUTTON_WIDTH)
                .action(
                    DialogAction.customClick(
                        { _, audience ->
                            val clicker = audience as? Player ?: return@customClick
                            if (clicker.uniqueId != player.uniqueId) return@customClick
                            safely(clicker) { clicker.closeDialog() }
                        },
                        ClickCallback.Options.builder().uses(1).build(),
                    ),
                )
                .build()
            DialogType.multiAction(listOf(confirm), close, 1)
        }
        val dialog = Dialog.create { builder ->
            builder.empty()
                .base(dialogBase)
                .type(type)
        }
        player.showDialog(dialog)
    }

    /**
     * Redraws the window after a click, on the server thread at once (the dialogue's way): the window stays open
     * (`after_action: none`), so showing the new content swaps it in place with no close-and-reopen flicker.
     */
    private fun showAgain(player: Player, characterId: UUID, base: CharacterPoints, staged: CharacterPoints, saved: Boolean) {
        scope.launch {
            safely(player) { show(player, characterId, base, staged, saved) }
        }
    }

    /**
     * The five stats and the pixel width of the block they form: every name ends at the same x, then the minus close
     * by, the number right-aligned in its three-digit slot right after it and the plus after the number. [centerPad]
     * is the leading room that centres the whole block in the window's text width.
     */
    private fun statLines(
        player: Player,
        characterId: UUID,
        base: CharacterPoints,
        staged: CharacterPoints,
        level: Int,
        centerPad: Int,
    ): Pair<List<Component>, Int> {
        val names = PointStat.entries.associateWith { stat ->
            val key = settings.statOf(stat)
            if (key in stats) stats.nameOf(key) else Component.text(stat.id)
        }
        val nameColumn = names.values.maxOf(DialogTextAlignment::width) + COLUMN_BUFFER
        val slotColumn = DialogTextAlignment.width(Component.text("999")) + SLOT_BUFFER
        val signWidth = { on: String, off: String ->
            maxOf(DialogTextAlignment.width(messages[on].get()), DialogTextAlignment.width(messages[off].get()))
        }
        val blockWidth = nameColumn + NAME_GAP + signWidth("points.minus", "points.minus-off") +
            slotColumn + GAP + signWidth("points.plus", "points.plus-off")
        val lines = PointStat.entries.map { stat ->
            val name = names.getValue(stat)
            val number = Component.text(staged[stat].toString())
            Component.empty()
                .append(DialogTextAlignment.padding(centerPad, leading = true))
                .append(DialogTextAlignment.padding(nameColumn - DialogTextAlignment.width(name)))
                .append(name)
                .append(DialogTextAlignment.padding(NAME_GAP))
                .append(minus(player, characterId, base, staged, stat, level))
                .append(DialogTextAlignment.padding((slotColumn - DialogTextAlignment.width(number)).coerceAtLeast(0)))
                .append(number)
                .append(DialogTextAlignment.padding(GAP))
                .append(plus(player, characterId, base, staged, stat, level))
        }
        return lines to blockWidth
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
            sendMissing(clicker)
            return
        }
        // Changed elsewhere since drawn: restart from the saved points instead of overwriting them.
        if (fresh != base) {
            showAgain(clicker, characterId, fresh, fresh, saved = false)
            return
        }
        if (points.save(clicker, staged)) {
            showAgain(clicker, characterId, staged, staged, saved = true)
        } else if (Allocation.canConfirm(clicker.level, staged.clamped(), settings.starting, settings.perLevel)) {
            sendMissing(clicker)
        } else {
            // Below what the level earned: reopen with the deficit spelled out, nothing saved.
            showAgain(clicker, characterId, base, staged, saved = false)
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
                        sendMissing(clicker)
                        return@safely
                    }
                    // Changed elsewhere since drawn: restart staging from the saved points, drop the click.
                    if (fresh != base) {
                        showAgain(player, characterId, fresh, fresh, saved = false)
                        return@safely
                    }
                    val level = clicker.level
                    val allowed = if (delta > 0) {
                        Allocation.canPlus(level, staged, settings.starting, settings.perLevel)
                    } else {
                        Allocation.canMinus(base, staged, stat, level, settings.starting, settings.perLevel)
                    }
                    if (!allowed) {
                        showAgain(player, characterId, base, staged, saved = false)
                        return@safely
                    }
                    showAgain(player, characterId, base, staged.with(stat, staged[stat] + delta), saved = false)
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
        /** The width the window is drawn at least at; a longer line (a deficit spelled out) widens it. */
        const val WIDTH = 250
        const val BUTTON_WIDTH = 200

        /** Room past the widest name so its leading padding can be made exactly (see DialogTextAlignment.padding). */
        const val COLUMN_BUFFER = 12

        /** The space between a name and its minus, in GUI pixels: three plain spaces, made exactly. */
        const val NAME_GAP = 12

        /** Room past the three-digit slot so its padding can be made exactly (see DialogTextAlignment.padding). */
        const val SLOT_BUFFER = 4

        /** The space between a number and its plus, in GUI pixels: one plain space, made exactly. */
        const val GAP = 4
    }
}
