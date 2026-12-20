package dev.versatia.rpg.combat.bow

import dev.versatia.Phase
import dev.versatia.VersatiaEngine
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.onlinePlayers
import dev.versatia.playerOrNull
import dev.versatia.rpg.combat.CombatPlugin
import dev.versatia.rpg.combat.config.CombatSettings
import dev.versatia.rpg.combat.event.BowAimEvent
import dev.versatia.util.scheduler.runTask
import io.papermc.paper.datacomponent.DataComponentTypes
import io.papermc.paper.datacomponent.item.CustomModelData
import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent
import io.papermc.paper.event.player.PlayerStopUsingItemEvent
import java.util.UUID
import java.util.concurrent.ThreadLocalRandom
import org.bukkit.GameMode
import org.bukkit.Material
import org.bukkit.entity.AbstractArrow
import org.bukkit.entity.Arrow
import org.bukkit.entity.Player
import org.bukkit.entity.SpectralArrow
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.entity.ProjectileLaunchEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerItemHeldEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerLevelChangeEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack

/**
 * The bows of players, as `bow` of config.yml says and [BowAimEvent] changes it for each: a full draw takes its time, the
 * arrow's power following vanilla's curve over it and critical only at full power, and an arrow strays from the aim. At
 * vanilla's one second and no spread nothing is touched. The client pulls a bow in another time only with a resource pack:
 * a held bow carries the time as the string `<bow.draw-tag><hundredths>` of its custom model data, for the pack's
 * `items/bow.json` to pick a pull speed by. Crossbows, monsters and arrows plugins launch keep vanilla's ways.
 */
@LocalBean
internal class Bows(private val plugin: CombatPlugin, private val settings: CombatSettings) : Listener {
    private val pending = HashSet<UUID>()

    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun updateOnline() = VersatiaEngine.onlinePlayers.forEach(::schedule)

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun onInteract(event: PlayerInteractEvent) {
        if (event.action == Action.RIGHT_CLICK_AIR || event.action == Action.RIGHT_CLICK_BLOCK) update(event.player)
    }

    @EventHandler
    fun onHeld(event: PlayerItemHeldEvent) = schedule(event.player)

    @EventHandler
    fun onSwap(event: PlayerSwapHandItemsEvent) = schedule(event.player)

    @EventHandler
    fun onSlotChange(event: PlayerInventorySlotChangeEvent) = schedule(event.player)

    @EventHandler
    fun onJoin(event: PlayerJoinEvent) = schedule(event.player)

    @EventHandler
    fun onLevel(event: PlayerLevelChangeEvent) = schedule(event.player)

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        pending.remove(event.player.uniqueId)
    }

    /**
     * With `bow.require-full-draw`, a bow let go too early is put down as if the draw never was. Paper goes on to release
     * the item the player is using after this event, so clearing it leaves nothing to shoot: cancelling the shot itself
     * would be too late, the arrow being taken from the inventory by then.
     */
    @EventHandler(priority = EventPriority.LOW)
    fun onStopUsing(event: PlayerStopUsingItemEvent) {
        if (!settings.bowRequireFullDraw || event.item.type != Material.BOW) return
        if (event.ticksHeldFor < BowDraws.fullTicks(aimOf(event.player).drawTime)) event.player.clearActiveItem()
    }

    /** With `bow.arrow-pickup` off, what a player shoots stays where it lands until it despawns. Tridents are no arrows. */
    @EventHandler(ignoreCancelled = true)
    fun onLaunch(event: ProjectileLaunchEvent) {
        if (settings.bowArrowPickup) return
        val arrow = event.entity
        if ((arrow is Arrow || arrow is SpectralArrow) && arrow.shooter is Player) {
            (arrow as AbstractArrow).pickupStatus = AbstractArrow.PickupStatus.DISALLOWED
        }
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    fun onShoot(event: EntityShootBowEvent) {
        val player = event.entity as? Player ?: return
        if (event.bow?.type != Material.BOW || event.force <= 0f) return
        val aim = aimOf(player)
        val arrow = event.projectile
        val hundredths = BowDraws.variantOf(aim.drawTime)
        if (hundredths != BowDraws.VANILLA_HUNDREDTHS) {
            val power = BowDraws.power(player.activeItemUsedTime, hundredths / 100.0)
            arrow.velocity = arrow.velocity.multiply(power / event.force)
            if (arrow is AbstractArrow) arrow.isCritical = power >= 1.0
        }
        if (aim.spread > 0.0 && player.gameMode != GameMode.CREATIVE) {
            arrow.velocity = BowSpreads.spread(arrow.velocity, aim.spread, ThreadLocalRandom.current())
        }
    }

    /** Marks the bows [player] holds with their draw time, a tick from now. */
    fun schedule(player: Player) {
        if (!pending.add(player.uniqueId)) return
        val id = player.uniqueId
        plugin.runTask {
            pending.remove(id)
            VersatiaEngine.playerOrNull(id)?.let(::update)
        }
    }

    /** How [player] aims now: config.yml as [BowAimEvent] changes it for them. */
    fun aimOf(player: Player) = BowAimEvent(player, settings.bowDrawTime, settings.bowSpread).also { it.callEvent() }

    private fun update(player: Player) {
        val bows = HANDS.map { it to player.inventory.getItem(it) }.filter { it.second.type == Material.BOW }
        if (bows.isEmpty()) return
        val hundredths = BowDraws.variantOf(aimOf(player).drawTime)
        for ((slot, item) in bows) mark(item, hundredths)?.let { player.inventory.setItem(slot, it) }
    }

    /**
     * [item] carrying its draw time, or null when it already does, carries model data of another kind, or is a plain
     * bow drawn in vanilla's time.
     */
    private fun mark(item: ItemStack, hundredths: Int): ItemStack? {
        val data = item.getData(DataComponentTypes.CUSTOM_MODEL_DATA)
        val current = data?.strings()?.firstOrNull()?.takeIf { it.startsWith(settings.bowDrawTag) }
        val variant = settings.bowDrawTag + hundredths
        if (current == variant || data != null && current == null) return null
        if (data == null && hundredths == BowDraws.VANILLA_HUNDREDTHS) return null
        return item.clone().apply { setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addString(variant).build()) }
    }

    private companion object {
        val HANDS = listOf(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND)
    }
}
