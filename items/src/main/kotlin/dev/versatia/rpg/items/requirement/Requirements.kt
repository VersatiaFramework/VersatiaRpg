package dev.versatia.rpg.items.requirement

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.items.ItemType
import dev.versatia.rpg.items.LoreView
import dev.versatia.rpg.items.Requirement
import dev.versatia.rpg.items.characters.CharactersLink
import dev.versatia.rpg.items.characters.NoCharacters
import dev.versatia.rpg.items.config.Catalog
import dev.versatia.rpg.items.config.CatalogMapper
import dev.versatia.rpg.items.config.ItemSettings
import dev.versatia.rpg.items.stats.NoStats
import dev.versatia.rpg.items.stats.StatsLink
import java.util.logging.Logger
import net.kyori.adventure.text.Component
import org.bukkit.NamespacedKey
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.server.ServerLoadEvent
import org.bukkit.plugin.Plugin

/** A requirement of one type that its kind read: whether a player meets it, and its lines in the lore. */
internal class ReadRequirement(val isMet: (Player) -> Boolean, val lines: (LoreView) -> List<Component>)

/** A requirement of one type of a kind another plugin adds, [read] by that kind, null while no plugin adds it. */
internal class OtherRequirement(val kind: String, val read: ReadRequirement?)

/** What a player misses of the requirements of one type: how many [levels], its classes, the [stats] they lack, each with how much, and the other kinds. */
internal data class Unmet(
    val levels: Int = 0,
    val classes: Boolean = false,
    val stats: Map<NamespacedKey, Double> = emptyMap(),
    val kinds: Set<String> = emptySet(),
) {
    val isEmpty get() = levels == 0 && !classes && stats.isEmpty() && kinds.isEmpty()
}

/** A kind of requirement another plugin added, reading the value under a key of a type's `requires`. */
internal class AddedKind(val plugin: Plugin, val read: (ConfigurationSection, String) -> ReadRequirement)

/**
 * The requirements of the types of items.yml: level, classes and stats, which Items reads, and those of the kinds other
 * plugins add, which they read. A requirement of a kind no plugin added is met by nobody; once every plugin started,
 * such a kind fails the reload of items.yml.
 */
@LocalBean
internal class Requirements(
    private val settings: ItemSettings,
    private val logger: Logger,
    private val characters: CharactersLink = NoCharacters,
    private val stats: StatsLink = NoStats,
) : Listener {
    private val kinds = LinkedHashMap<String, AddedKind>()

    /** Per type id, its requirements of the kinds of other plugins in the file's order; read on any thread while lore is rendered. */
    @Volatile
    private var others = emptyMap<String, List<OtherRequirement>>()

    /** Whether the server finished starting, after which a kind no plugin added is a mistake in items.yml. */
    private var started = false

    fun meets(player: Player, type: ItemType) = unmet(player, type).isEmpty

    /** What [player] misses of the requirements of [type]; on the server thread. */
    fun unmet(player: Player, type: ItemType): Unmet {
        val required = type.requirements
        return Unmet(
            levels = ((required.level ?: 0) - player.level).coerceAtLeast(0),
            classes = required.classes.isNotEmpty() && characters.classOf(player) !in required.classes,
            stats = required.stats.mapValues { (stat, least) -> least - stats.withoutItems(player, stat) }.filterValues { it > 0 },
            kinds = others[type.id].orEmpty().filter { it.read?.isMet(player) != true }.map { it.kind }.toSet(),
        )
    }

    /** The lines of the requirements of [type] of the kinds of other plugins, by kind, in the file's order. */
    fun otherLines(type: ItemType, view: LoreView) = others[type.id].orEmpty().map { it.kind to it.read?.lines(view).orEmpty() }

    fun <T : Any> add(plugin: Plugin, kind: String, requirement: Requirement<T>) {
        require(CatalogMapper.ID.matches(kind)) { "\"$kind\" is not a kind of requirement; a kind is 1 to 64 lower-case letters, digits, _ or -, such as rank" }
        require(kind !in Catalog.BUILT_IN_KINDS) { "$kind is a kind of requirement of VersatiaRpg-Items itself; give yours another name" }
        kinds[kind]?.let { require(it.plugin == plugin) { "The kind of requirement $kind is already added by ${it.plugin.name}" } }
        val added = AddedKind(plugin) { section, key ->
            val value = requirement.read(section, key)
            ReadRequirement({ requirement.isMet(it, value) }, { requirement.lines(value, it) })
        }
        others = readAll(settings.catalog, kinds + (kind to added))
        kinds[kind] = added
    }

    /** Drops the kinds [plugin] added, whose requirements nobody meets from now on; true when it had added any. */
    fun removeKindsOf(plugin: Plugin): Boolean {
        if (!kinds.values.removeIf { it.plugin == plugin }) return false
        others = readAll(settings.catalog, kinds)
        return true
    }

    /** Classes and stats a type requires must exist, and each kind must read its values, so that a mistake fails the start or the reload. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun checkRequirements() {
        val catalog = settings.catalog
        for (type in catalog.types.values) {
            val required = type.requirements
            if (required.classes.isNotEmpty()) {
                check(characters.onServer) { "items.yml: ${type.id} requires classes, which needs VersatiaRpg-Characters on the server" }
                val unknown = required.classes - characters.classes.toSet()
                check(unknown.isEmpty()) {
                    "items.yml: ${type.id} requires the classes $unknown, which the config.yml of VersatiaRpg-Characters does not list (classes: ${characters.classes.joinToString()})"
                }
            }
            if (required.stats.isNotEmpty()) {
                check(stats.onServer) { "items.yml: ${type.id} requires stats, which needs VersatiaRpg-Stats on the server" }
                val wrong = required.stats.keys.filter { !stats.isOwn(it) }
                check(wrong.isEmpty()) {
                    "items.yml: ${type.id} requires $wrong, which are not stats of the stats.yml of VersatiaRpg-Stats; a requirement names a stat of that file, never a vanilla attribute"
                }
            }
        }
        others = readAll(catalog, kinds)
        if (started) unknownKinds(catalog).takeIf { it.isNotEmpty() }?.let { error(unknownMessage(it)) }
    }

    @EventHandler
    fun onServerLoad(event: ServerLoadEvent) {
        started = true
        unknownKinds(settings.catalog).takeIf { it.isNotEmpty() }?.let { logger.severe(unknownMessage(it)) }
    }

    private fun readAll(catalog: Catalog, kinds: Map<String, AddedKind>) = catalog.requires.mapValues { (_, section) ->
        section.getKeys(false).filter { it !in Catalog.BUILT_IN_KINDS }.map { kind -> OtherRequirement(kind, kinds[kind]?.read?.invoke(section, kind)) }
    }

    /** Per kind no plugin added, the types that require it. */
    private fun unknownKinds(catalog: Catalog) = catalog.types.values
        .flatMap { type -> catalog.otherKindsOf(type).filter { it !in kinds }.map { it to type.id } }
        .groupBy({ it.first }, { it.second })

    private fun unknownMessage(unknown: Map<String, List<String>>) =
        "items.yml: ${unknown.entries.joinToString("; ") { (kind, types) -> "${types.joinToString()} require $kind" }}, a kind of requirement no plugin adds, " +
            "so nobody can use such an item (kinds: ${(Catalog.BUILT_IN_KINDS + kinds.keys).joinToString()})"
}
