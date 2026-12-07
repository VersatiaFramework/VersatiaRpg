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
import dev.versatia.rpg.monsters.live.moveTo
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

    /** Whether the region has no ground for its pack: it does not appear again until the files are read again or `/monsters respawn`. */
    var blocked = false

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
    private val blockedSaid = HashSet<String>()
    private val cappedSaid = HashSet<String>()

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
                if (slot.members.isEmpty() && !slot.retired && !slot.blocked && now >= slot.dueAt) appear(slot, areas.getOrPut(region) { regions.areaOrNull(region) }, now)
            }
        }
        strays(areas, now)
    }

    /** Fills at once every empty place of [region]; how many there were. */
    fun respawn(region: String) = slots[region].orEmpty().count { it.members.isEmpty() && !it.retired }.also {
        slots[region]?.forEach { slot ->
            slot.dueAt = 0
            slot.blocked = false
        }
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
        blockedSaid.clear()
        cappedSaid.clear()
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
            repeat(limit - open.size) {
                // A pack at its max-per-region has no more places here; with every pack at it, the region holds fewer
                val free = packs.filter { pack -> pack.maxPerRegion == null || list.count { !it.retired && it.type === pack } < pack.maxPerRegion }
                if (free.isEmpty()) {
                    if (cappedSaid.add(region)) logger.warning("Region $region holds fewer packs than $limit: every pack living there is at its max-per-region")
                    return
                }
                list += PackSlot(region, pick(free)).also { it.dueAt = now }
            }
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

    /**
     * Fills [slot] with its pack. Where no column of a loaded chunk is to be had it waits for players to load some and
     * looks again at the next check; where the loaded columns have no ground, or the region's points have none, there is
     * none, and the slot is blocked, said once.
     */
    private fun appear(slot: PackSlot, area: PackArea?, now: Long) {
        val place = slot.type.places[slot.region] ?: return
        if (area == null) {
            slot.dueAt = now + settings.retrySeconds * MILLIS
            return
        }
        val points = pointsOf(slot.region, area)
        val center: Location
        val heights: IntRange?
        if (points.isEmpty()) {
            val search = SpawnPlaces.find(area, place.y, settings.spawnTries, settings.minHeadroom, random)
            center = search.place ?: return block(slot, search.sampled >= minOf(MIN_SAMPLES, settings.spawnTries), place.y?.let { "between y=${it.first} and y=${it.last}" } ?: "on the surface")
            heights = place.y
        } else {
            // A region's own points win over the heights a pack names: the pack stands around the point's block
            val search = pointFor(slot, area, points)
            center = search.place ?: return block(slot, search.sampled == points.size, "at its spawn points")
            heights = center.blockY - SpawnPlaces.CLIMB..center.blockY + SpawnPlaces.CLIMB
        }
        slot.kills = 0
        slot.home = center
        for (member in slot.type.members) {
            val type = book.definitions.monsters[member.monster] ?: continue
            repeat(member.count.random(random)) {
                val at = SpawnPlaces.near(area, center, heights, settings.spread, settings.minHeadroom, random)
                spawner.spawn(type, member.level.random(random), at, slot)?.let { slot.members += it.uniqueId }
            }
        }
        if (slot.members.isEmpty()) slot.dueAt = now + settings.retrySeconds * MILLIS
    }

    /** Gives up [slot] when [certain] that its region has no ground [where]; else the next check looks again. */
    private fun block(slot: PackSlot, certain: Boolean, where: String) {
        if (!certain) return
        slot.blocked = true
        if (blockedSaid.add("${slot.type.id} ${slot.region}")) {
            logger.warning("Region ${slot.region} has no ground $where with ${settings.minHeadroom} free blocks above it: pack ${slot.type.id} does not appear there. Change its file and read the files again, or /monsters respawn ${slot.region}")
        }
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
    private fun pointFor(slot: PackSlot, area: PackArea, points: List<SpawnPoint>): SpawnPlaces.Search {
        val loaded = points.filter { area.world.isChunkLoaded(it.x shr 4, it.z shr 4) }
        val taken = slots[slot.region].orEmpty().filter { it !== slot && it.members.isNotEmpty() }.mapNotNull { it.home }
        val free = loaded.filter { point -> taken.none { it.blockX == point.x && it.blockZ == point.z } }
        // A point with no ground within reach, or no room above it, is no place to appear; said once
        val usable = free.ifEmpty { loaded }.mapNotNull { point ->
            SpawnPlaces.adjust(area.world, point.x, point.y, point.z, settings.minHeadroom, random).also {
                if (it == null && badPoints.add("room ${slot.region} $point")) logger.warning("The spawn point $point of region ${slot.region} has no ground with ${settings.minHeadroom} free blocks above it: no pack appears there")
            }
        }
        return SpawnPlaces.Search(usable.randomOrNull(random), loaded.size)
    }

    /**
     * Marks the monsters of packs that stand outside their pack's region, and those that are back in it, and leaves the
     * points of their way back: the block where each last stood inside, then one every `packs.breadcrumb-distance`
     * blocks while it has a target, until it would leave the `packs.give-up-breadcrumb`th: it lets the one it chases go then. Each walks home along them once it has no one to fight, see MonsterBrain; one that
     * has walked back for `packs.crumb-seconds` without reaching a point of its trail, the first when it began, is teleported to where it last stood inside.
     */
    private fun strays(areas: MutableMap<String, PackArea?>, now: Long) {
        for (monster in live.all.toList()) {
            val slot = monster.pack ?: continue
            val mob = monster.entity
            if (!mob.isValid || mob.isDead) continue
            val area = areas.getOrPut(slot.region) { regions.areaOrNull(slot.region) }
            val at = mob.location
            val outside = area != null && slot.home?.world == at.world && at.world == area.world && !area.contains(at.blockX, at.blockZ)
            if (!outside) {
                monster.strayed = false
                monster.gaveUpOn = null
                monster.outsideSince = 0
                monster.trail.clear()
                monster.lastInside = Crumb.of(at)
                continue
            }
            if (!monster.strayed) {
                monster.strayed = true
                monster.trail.begin(monster.lastInside ?: Crumb.of(at))
            } else if (mob.target != null) {
                val crumb = Crumb.of(at)
                // The point it would leave next is the last it may: it lets the one it chased go and walks home
                if (monster.trail.size + 1 >= settings.giveUpBreadcrumb && monster.trail.due(crumb, settings.breadcrumbDistance)) {
                    monster.gaveUpOn = mob.target?.uniqueId
                    mob.target = null
                } else {
                    monster.trail.offer(crumb, settings.breadcrumbDistance)
                }
            }
            if (mob.target != null) {
                monster.outsideSince = 0
            } else if (monster.outsideSince == 0L) {
                monster.outsideSince = now
            } else if (now - monster.outsideSince >= settings.crumbSeconds * MILLIS) {
                bringBack(monster, slot)
            }
        }
    }

    /** Teleports [monster] to where it last stood inside its region, or to where its pack appeared; it forgets its way and its target. */
    private fun bringBack(monster: LiveMonster, slot: PackSlot) {
        val back = monster.lastInside?.toLocation() ?: slot.home ?: return
        val mob = monster.entity
        mob.target = null
        mob.pathfinder.stopPathfinding()
        mob.moveTo(back)
        monster.strayed = false
        monster.gaveUpOn = null
        monster.outsideSince = 0
        monster.trail.clear()
    }

    private companion object {
        const val MILLIS = 1000L

        /** How many loaded columns a search must have tried, at most, before it says the region has no ground. */
        const val MIN_SAMPLES = 8
    }
}

/** Every `packs.check-interval`, fills the places of packs due to appear and marks the monsters that strayed out of their region. */
internal class PackTask(private val packs: PackSlots, private val settings: MonsterSettings) : BackgroundTask {
    override suspend fun run() = every(settings.checkInterval) { packs.check() }
}
