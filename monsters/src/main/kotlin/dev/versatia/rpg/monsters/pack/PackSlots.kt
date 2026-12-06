package dev.versatia.rpg.monsters.pack

import dev.versatia.di.LocalBean
import dev.versatia.rpg.monsters.MonsterBook
import dev.versatia.rpg.monsters.MonsterSettings
import dev.versatia.rpg.monsters.definition.PackType
import dev.versatia.rpg.monsters.event.PackWipedEvent
import dev.versatia.rpg.monsters.link.NoRegions
import dev.versatia.rpg.monsters.link.PackArea
import dev.versatia.rpg.monsters.link.RegionsLink
import dev.versatia.rpg.monsters.live.LiveMonster
import dev.versatia.rpg.monsters.live.LiveMonsters
import dev.versatia.rpg.monsters.live.MonsterSpawner
import dev.versatia.task.BackgroundTask
import dev.versatia.task.every
import java.util.UUID
import java.util.logging.Logger
import kotlin.random.Random
import org.bukkit.Location

/** A place for one pack in [region], which holds a pack of [type] or waits until [dueAt], a time in milliseconds, to hold one again. */
internal class PackSlot(val region: String, val type: PackType) {
    /** The monsters of the pack living now. */
    val members = HashSet<UUID>()

    /** Where the pack appeared, to which its monsters are brought back. */
    var home: Location? = null

    /** How many of its monsters died since it appeared. */
    var kills = 0

    var dueAt = 0L

    /** Whether the region holds fewer packs now: its monsters live on, and it does not come back. */
    var retired = false
}

/**
 * The packs of every region some file of `packs/` names: as many as its value `monster-packs` of VersatiaRegions, or
 * `packs.default-region-packs`, each of a pack type picked by weight when the place opens. A place whose pack died
 * fills again after the pack's `respawn-seconds`, somewhere else in the region; after a reading of the files every
 * monster goes and the places open anew. Server thread only.
 */
@LocalBean
internal class PackSlots(
    private val book: MonsterBook,
    private val settings: MonsterSettings,
    private val live: LiveMonsters,
    private val spawner: MonsterSpawner,
    private val logger: Logger,
    private val regions: RegionsLink = NoRegions,
) {
    private val slots = LinkedHashMap<String, MutableList<PackSlot>>()
    private val random = Random.Default
    private var builtFor = -1
    private val badLimits = HashSet<String>()

    /** The places of every region, by region id. */
    val byRegion: Map<String, List<PackSlot>> get() = slots

    fun check(now: Long = System.currentTimeMillis()) {
        if (book.version != builtFor) rebuild()
        if (!regions.isPresent) return
        val areas = HashMap<String, PackArea?>()
        for ((region, packs) in book.definitions.regions) {
            val list = slots.getOrPut(region, ::mutableListOf)
            fit(region, list, packs, limitOf(region), now)
            for (slot in list) {
                if (slot.members.isEmpty() && !slot.retired && now >= slot.dueAt) appear(slot, areas.getOrPut(region) { regions.areaOrNull(region) }, now)
            }
        }
        leash(areas)
    }

    /** Fills at once every empty place of [region]; how many there were. */
    fun respawn(region: String) = slots[region].orEmpty().count { it.members.isEmpty() && !it.retired }.also {
        slots[region]?.forEach { slot -> slot.dueAt = 0 }
        check()
    }

    /** [monster] of the pack of [slot] left the world, killed or not. */
    fun left(slot: PackSlot, monster: LiveMonster) {
        if (!slot.members.remove(monster.entity.uniqueId)) return
        if (monster.died) slot.kills++
        if (slot.members.isNotEmpty() || slot.retired) return
        val now = System.currentTimeMillis()
        if (slot.kills == 0) {
            slot.dueAt = now + settings.retrySeconds * MILLIS
            return
        }
        val event = PackWipedEvent(slot.type.id, slot.region, slot.type.respawnSeconds ?: settings.respawnSeconds)
        event.callEvent()
        slot.dueAt = now + event.respawnSeconds * MILLIS
    }

    private fun rebuild() {
        live.removeAll()
        slots.clear()
        badLimits.clear()
        builtFor = book.version
    }

    private fun limitOf(region: String) = try {
        regions.packLimit(region) ?: settings.defaultRegionPacks
    } catch (e: IllegalStateException) {
        if (badLimits.add(region)) logger.warning("${e.message}: the region holds packs.default-region-packs packs")
        settings.defaultRegionPacks
    }.coerceAtLeast(0)

    private fun fit(region: String, list: MutableList<PackSlot>, packs: List<PackType>, limit: Int, now: Long) {
        list.removeIf { it.retired && it.members.isEmpty() }
        val open = list.filter { !it.retired }
        if (open.size < limit) {
            repeat(limit - open.size) { list += PackSlot(region, pick(packs)).also { it.dueAt = now } }
        } else if (open.size > limit) {
            for (slot in open.sortedBy { it.members.size }.take(open.size - limit)) {
                if (slot.members.isEmpty()) list.remove(slot) else slot.retired = true
            }
        }
    }

    private fun pick(packs: List<PackType>): PackType {
        var left = random.nextDouble() * packs.sumOf { it.weight }
        for (pack in packs) {
            left -= pack.weight
            if (left < 0) return pack
        }
        return packs.last()
    }

    private fun appear(slot: PackSlot, area: PackArea?, now: Long) {
        val place = slot.type.places[slot.region] ?: return
        val center = area?.let { SpawnPlaces.find(it, place.y, settings.spawnTries, random) }
        if (area == null || center == null) {
            slot.dueAt = now + settings.retrySeconds * MILLIS
            return
        }
        slot.kills = 0
        slot.home = center
        for (member in slot.type.members) {
            val type = book.definitions.monsters[member.monster] ?: continue
            repeat(member.count.random(random)) {
                val at = SpawnPlaces.near(area, center, place.y, settings.spread, random)
                spawner.spawn(type, member.level.random(random), at, slot)?.let { slot.members += it.uniqueId }
            }
        }
        if (slot.members.isEmpty()) slot.dueAt = now + settings.retrySeconds * MILLIS
    }

    /** Brings back every monster of a pack out of its region or too far from where the pack appeared; one whose pack's place is unloaded goes. */
    private fun leash(areas: MutableMap<String, PackArea?>) {
        val distance = settings.leashDistance * settings.leashDistance
        for (monster in live.all.toList()) {
            val slot = monster.pack ?: continue
            val home = slot.home ?: continue
            val mob = monster.entity
            if (!mob.isValid || mob.isDead) continue
            val at = mob.location
            val area = areas.getOrPut(slot.region) { regions.areaOrNull(slot.region) }
            val inside = at.world == home.world && (area == null || area.contains(at.blockX, at.blockZ)) && at.distanceSquared(home) <= distance
            if (inside) continue
            mob.target = null
            mob.pathfinder.stopPathfinding()
            if (home.world?.isChunkLoaded(home.blockX shr 4, home.blockZ shr 4) == true) mob.teleport(home) else mob.remove()
        }
    }

    private companion object {
        const val MILLIS = 1000L
    }
}

/** Every `packs.check-interval`, fills the places of packs due to appear and brings back monsters that strayed. */
internal class PackTask(private val packs: PackSlots, private val settings: MonsterSettings) : BackgroundTask {
    override suspend fun run() = every(settings.checkInterval) { packs.check() }
}
