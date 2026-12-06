package dev.versatia.rpg.monsters.pack

import dev.versatia.di.LocalBean
import dev.versatia.rpg.monsters.MonsterBook
import dev.versatia.rpg.monsters.MonsterSettings
import dev.versatia.rpg.monsters.definition.PackType
import dev.versatia.rpg.monsters.event.PackWipedEvent
import dev.versatia.rpg.monsters.link.NoRegions
import dev.versatia.rpg.monsters.link.PackArea
import dev.versatia.rpg.monsters.link.RegionsLink
import dev.versatia.rpg.monsters.live.Crumb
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

    /** Where the pack appeared, to which its monsters walk back when they stray out of the region. */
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
    private val badPoints = HashSet<String>()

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
        strays(areas)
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
        badPoints.clear()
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
        val points = if (area == null) emptyList() else pointsOf(slot.region, area)
        // A region's own points win over the heights a pack names: the pack stands around the point's block
        val center = if (area == null) null else if (points.isEmpty()) SpawnPlaces.find(area, place.y, settings.spawnTries, random) else pointFor(slot, area, points)
        val heights = if (points.isEmpty()) place.y else center?.let { it.blockY - SpawnPlaces.CLIMB..it.blockY + SpawnPlaces.CLIMB }
        if (area == null || center == null) {
            slot.dueAt = now + settings.retrySeconds * MILLIS
            return
        }
        slot.kills = 0
        slot.home = center
        for (member in slot.type.members) {
            val type = book.definitions.monsters[member.monster] ?: continue
            repeat(member.count.random(random)) {
                val at = SpawnPlaces.near(area, center, heights, settings.spread, random)
                spawner.spawn(type, member.level.random(random), at, slot)?.let { slot.members += it.uniqueId }
            }
        }
        if (slot.members.isEmpty()) slot.dueAt = now + settings.retrySeconds * MILLIS
    }

    /** The points of [region] that lie in its [area], those the value `monster-spawns` names; none when it sets none or a mistake spoils it, said once. */
    private fun pointsOf(region: String, area: PackArea): List<SpawnPoint> {
        val raw = regions.spawnPoints(region) ?: return emptyList()
        val points = try {
            SpawnPoints.parse(raw)
        } catch (e: IllegalArgumentException) {
            if (badPoints.add(region)) logger.warning("Value \"${RegionsLink.SPAWN_POINTS}\" of region $region ${e.message}: its packs appear on random columns")
            return emptyList()
        }
        val inside = points.filter { area.contains(it.x, it.z) }
        for (point in points - inside.toSet()) {
            if (badPoints.add("$region $point")) logger.warning("The spawn point $point of region $region lies outside it: no pack appears there")
        }
        return inside
    }

    /** Where [slot] appears: a random point of [points] in a loaded chunk, one no other pack of its region stands at when there is one. */
    private fun pointFor(slot: PackSlot, area: PackArea, points: List<SpawnPoint>): Location? {
        val loaded = points.filter { area.world.isChunkLoaded(it.x shr 4, it.z shr 4) }
        val taken = slots[slot.region].orEmpty().filter { it !== slot && it.members.isNotEmpty() }.mapNotNull { it.home }
        val free = loaded.filter { point -> taken.none { it.blockX == point.x && it.blockY == point.y && it.blockZ == point.z } }
        val point = free.ifEmpty { loaded }.randomOrNull(random) ?: return null
        return Location(area.world, point.x + 0.5, point.y.toDouble(), point.z + 0.5, random.nextFloat() * 360f, 0f)
    }

    /**
     * Marks the monsters of packs that stand outside their pack's region, and those that are back in it, and leaves the
     * points of their way back: the block where each last stood inside, then one every `packs.breadcrumb-distance`
     * blocks while it has a target. They are not brought back: each walks home along them once it has no one to fight,
     * see MonsterBrain.
     */
    private fun strays(areas: MutableMap<String, PackArea?>) {
        for (monster in live.all) {
            val slot = monster.pack ?: continue
            val mob = monster.entity
            if (!mob.isValid || mob.isDead) continue
            val area = areas.getOrPut(slot.region) { regions.areaOrNull(slot.region) }
            val at = mob.location
            val outside = area != null && slot.home?.world == at.world && at.world == area.world && !area.contains(at.blockX, at.blockZ)
            if (!outside) {
                monster.strayed = false
                monster.trail.clear()
                monster.lastInside = Crumb.of(at)
                continue
            }
            if (!monster.strayed) {
                monster.strayed = true
                monster.trail.begin(monster.lastInside ?: Crumb.of(at))
            } else if (mob.target != null) {
                monster.trail.offer(Crumb.of(at), settings.breadcrumbDistance)
            }
        }
    }

    private companion object {
        const val MILLIS = 1000L
    }
}

/** Every `packs.check-interval`, fills the places of packs due to appear and marks the monsters that strayed out of their region. */
internal class PackTask(private val packs: PackSlots, private val settings: MonsterSettings) : BackgroundTask {
    override suspend fun run() = every(settings.checkInterval) { packs.check() }
}
