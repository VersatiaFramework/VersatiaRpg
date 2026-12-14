package dev.versatia.rpg.monsters.link

import dev.versatia.ConditionalOnPlugin
import dev.versatia.di.LocalBean
import dev.versatia.regions.RegionArea
import dev.versatia.regions.Regions
import dev.versatia.regions.value
import dev.versatia.rpg.combat.Combat
import dev.versatia.rpg.economy.Economy
import dev.versatia.rpg.economy.EconomyResult
import dev.versatia.rpg.economy.Money
import dev.versatia.rpg.items.Items
import kotlin.random.Random
import org.bukkit.World
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

/** What monsters need of VersatiaRpg-Economy: a bean with that plugin on the server, [NoEconomy] without it. */
internal interface EconomyLink {
    /** Adds [amount] to the money of [player]; whether it was added. */
    fun deposit(player: Player, amount: Long): Boolean

    /** [amount] as a message shows money. */
    fun money(amount: Long): Any
}

/** Without VersatiaRpg-Economy on the server: kills give no money. */
internal object NoEconomy : EconomyLink {
    override fun deposit(player: Player, amount: Long) = false

    override fun money(amount: Long): Any = amount
}

@ConditionalOnPlugin("VersatiaRpg-Economy")
@LocalBean
internal class EconomyBridge(private val economy: Economy) : EconomyLink {
    override fun deposit(player: Player, amount: Long) = economy.deposit(player, amount) == EconomyResult.DONE

    override fun money(amount: Long): Any = Money(amount)
}

/** What drops need of VersatiaRpg-Items: a bean with that plugin on the server, [NoItems] without it. */
internal interface ItemsLink {
    fun exists(typeId: String): Boolean

    /** [amount] items of [typeId], a type that [exists]. */
    fun create(typeId: String, amount: Int): ItemStack
}

/** Without VersatiaRpg-Items on the server: plain items alone. */
internal object NoItems : ItemsLink {
    override fun exists(typeId: String) = false

    override fun create(typeId: String, amount: Int) = throw IllegalArgumentException("No type of items is called \"$typeId\": VersatiaRpg-Items is not on the server")
}

@ConditionalOnPlugin("VersatiaRpg-Items")
@LocalBean
internal class ItemsBridge(private val items: Items) : ItemsLink {
    override fun exists(typeId: String) = typeId in items.types

    override fun create(typeId: String, amount: Int) = items.create(typeId, amount)
}

/** What packs need of VersatiaRegions: a bean with that plugin on the server, [NoRegions] without it. */
internal interface RegionsLink {
    /** Whether the server has VersatiaRegions, without which packs have nowhere to live. */
    val isPresent: Boolean

    fun exists(id: String): Boolean

    /** How many packs region [id] holds at most, its own value [PACK_LIMIT]; null when it sets none. Fails naming a value that is no whole number. */
    fun packLimit(id: String): Int?

    /** The columns region [id] covers now; null when there is no such region or it has none. */
    fun areaOrNull(id: String): PackArea?

    /** What region [id] sets as its value [SPAWN_POINTS], as regions.yml holds it; null when it sets none. */
    fun spawnPoints(id: String): Any?

    companion object {
        /** The value of regions.yml giving a region's most packs. */
        const val PACK_LIMIT = "monster-packs"

        /** The value of regions.yml naming the blocks where packs of a region appear, `x y z` or a list of them. */
        const val SPAWN_POINTS = "monster-spawns"
    }
}

/** Without VersatiaRegions on the server: no region, so no pack. */
internal object NoRegions : RegionsLink {
    override val isPresent = false

    override fun exists(id: String) = false

    override fun packLimit(id: String): Int? = null

    override fun areaOrNull(id: String): PackArea? = null

    override fun spawnPoints(id: String): Any? = null
}

@ConditionalOnPlugin("VersatiaRegions")
@LocalBean
internal class RegionsBridge(private val regions: Regions) : RegionsLink {
    override val isPresent = true

    override fun exists(id: String) = regions.regionOrNull(id) != null

    override fun packLimit(id: String) = regions.regionOrNull(id)?.value<Long>(RegionsLink.PACK_LIMIT)?.coerceIn(0, Int.MAX_VALUE.toLong())?.toInt()

    override fun areaOrNull(id: String) = regions.areaOrNull(id)?.let(::RegionPackArea)

    override fun spawnPoints(id: String) = regions.regionOrNull(id)?.value<Any>(RegionsLink.SPAWN_POINTS)
}

/** The columns of a region, as VersatiaRegions gave them when asked, in terms of no other plugin. */
internal interface PackArea {
    val world: World

    fun contains(x: Int, z: Int): Boolean

    /** A random column, as (x, z). */
    fun randomColumn(random: Random): Pair<Int, Int>
}

/** Made only by [RegionsBridge], so loaded only with VersatiaRegions on the server. */
internal class RegionPackArea(private val area: RegionArea) : PackArea {
    override val world: World get() = area.world

    override fun contains(x: Int, z: Int) = area.contains(x, z)

    override fun randomColumn(random: Random) = area.randomColumn(random).let { it.x to it.z }
}

/** What monsters need of VersatiaRpg-Combat: a bean with that plugin on the server, [NoCombat] without it. */
internal interface CombatLink {
    /** How fast a monster that targets [target] regains health, as a multiple of its usual pace: 1.0 when [target] is null or out of combat mode. */
    fun regenerationPace(target: Player?): Double
}

/** Without VersatiaRpg-Combat on the server: monsters regenerate at one pace. */
internal object NoCombat : CombatLink {
    override fun regenerationPace(target: Player?) = 1.0
}

@ConditionalOnPlugin("VersatiaRpg-Combat")
@LocalBean
internal class CombatBridge(private val combat: Combat) : CombatLink {
    override fun regenerationPace(target: Player?) = if (target == null) 1.0 else combat.healthRegeneration(target)
}
