package dev.versatia.rpg.combat.bow

import dev.versatia.VersatiaEngine
import dev.versatia.di.LocalBean
import dev.versatia.onlinePlayers
import dev.versatia.rpg.combat.config.CombatSettings
import dev.versatia.task.BackgroundTask
import dev.versatia.task.every
import java.time.Duration
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.ShadowColor
import net.kyori.adventure.title.Title
import org.bukkit.GameMode
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerQuitEvent

/**
 * The glyphs of the full draw mark: the font of the resource pack has at U+E000 + n the four dashes around the aim with
 * their inner ends n pixels from it, a pixel being one of the client's interface.
 */
internal object BowMarks {
    private const val FIRST_CHAR = 0xE000

    /**
     * How far from the aim the dashes of a player with [spread] degrees start, in pixels of the interface: [gapSpread]
     * times the spread, [pixelsPerDegree] pixels to a degree, no farther than [maxOffset], the last glyph of the font.
     */
    fun offset(spread: Double, gapSpread: Double, pixelsPerDegree: Double, maxOffset: Int) =
        (spread * gapSpread * pixelsPerDegree).roundToInt().coerceIn(0, maxOffset)

    fun glyph(offset: Int) = (FIRST_CHAR + offset).toChar().toString()
}

/**
 * With `bow.full-draw-mark.enabled`, a player whose bow is fully drawn sees four small white dashes around their aim,
 * a glyph of the resource pack shown as a subtitle, which the client puts in the middle of the screen. It is sent again
 * every tick, and cleared once the draw ends. It takes the place of any other title while the bow stays drawn.
 */
@LocalBean
internal class BowMark(private val bows: Bows, private val settings: CombatSettings) : BackgroundTask, Listener {
    /** The players shown the mark, whose title is to be cleared once their draw ends. */
    private val shown = HashSet<UUID>()

    override suspend fun run() {
        every(50.milliseconds) {
            for (player in VersatiaEngine.onlinePlayers) {
                val font = NamespacedKey.fromString(settings.bowMarkFont)
                if (font != null && settings.bowMark && isFullyDrawn(player)) {
                    show(player, font)
                    shown.add(player.uniqueId)
                } else if (shown.remove(player.uniqueId)) {
                    player.clearTitle()
                }
            }
        }
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        shown.remove(event.player.uniqueId)
    }

    private fun isFullyDrawn(player: Player) = player.hasActiveItem() && player.activeItem.type == Material.BOW &&
        player.activeItemUsedTime >= BowDraws.fullTicks(bows.aimOf(player).drawTime)

    private fun show(player: Player, font: NamespacedKey) {
        // The dashes start where the arrow may stray to; a player in creative mode shoots straight
        val spread = if (player.gameMode == GameMode.CREATIVE) 0.0 else bows.aimOf(player).spread
        val offset = BowMarks.offset(spread, settings.bowMarkGapSpread, settings.bowMarkPixelsPerDegree, settings.bowMarkMaxOffset)
        val glyph = Component.text(BowMarks.glyph(offset), NamedTextColor.WHITE).font(font).shadowColor(ShadowColor.none())
        player.showTitle(Title.title(Component.empty(), glyph, TIMES))
    }

    private companion object {
        /** No fading, and long enough for a late packet of the next tick not to make the mark flicker. */
        val TIMES = Title.Times.times(Duration.ZERO, Duration.ofMillis(250), Duration.ZERO)
    }
}
