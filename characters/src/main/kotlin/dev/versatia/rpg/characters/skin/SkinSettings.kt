package dev.versatia.rpg.characters.skin

import dev.versatia.Phase
import dev.versatia.config.SectionMapper
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.characters.CharactersPlugin
import dev.versatia.rpg.characters.config.ClassIds
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getConfigurationSectionOrThrow
import dev.versatia.util.config.getStringOrThrow
import dev.versatia.util.config.pathOf
import java.io.File
import java.util.Base64
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration

/** A skin as mineskin.org gives it: the texture [value] and Mojang's [signature] of it, both Base64. */
data class Skin(val value: String, val signature: String)

/** A rank a skin may depend on, [id] as the skins name it, held by the players given [permission]. */
internal data class Rank(val id: String, val permission: String)

/** The skin a look has for [rank], null when it has none for it nor for the default rank. */
internal data class Pick(val rank: String, val skin: Skin?)

/**
 * Every skin of the skins folder, read at once: the ranks, each look's skin per rank, the skin per rank of a look's
 * free slot on the selection screen, and the skins of the folder's own groups by path. Immutable, so a reader on another
 * thread (the skin API) sees one whole reading.
 */
internal data class SkinCatalog(
    val ranks: List<Rank>,
    val looks: Map<String, Map<String, Skin>>,
    val freeSlots: Map<String, Map<String, Skin>>,
    /** The skins of the own groups, each under its path such as `village/guards/captain`, in the order of the files. */
    val groups: Map<String, Skin> = emptyMap(),
    /** Each file giving a skin, by its name without `.yml`, with the paths of its skins as [skinAt] reads them. */
    val files: Map<String, List<String>> = emptyMap(),
) {
    /**
     * The skin [look] has for the first rank whose permission is [given], else for the default rank: of a character, or
     * of a free slot when [freeSlot].
     */
    fun pick(look: String, freeSlot: Boolean = false, given: (permission: String) -> Boolean): Pick {
        val rank = ranks.firstOrNull { given(it.permission) }?.id ?: SkinSettings.DEFAULT_RANK
        val skins = (if (freeSlot) freeSlots else looks)[look].orEmpty()
        return skins[rank]?.let { Pick(rank, it) } ?: Pick(SkinSettings.DEFAULT_RANK, skins[SkinSettings.DEFAULT_RANK])
    }

    /** The skin of [look] for [rank]; the look's default one when it has none for [rank]; null when it has no skin at all. */
    fun skin(look: String, rank: String): Skin? = looks[look]?.let { it[rank] ?: it[SkinSettings.DEFAULT_RANK] }

    /**
     * The skin at [path]: `looks/<look>/<rank>` or `free-slots/<look>/<rank>`, of exactly that rank, else a skin of the
     * own groups; null when no file gives one there.
     */
    fun skinAt(path: String): Skin? {
        val parts = path.split('/')
        val section = when (parts.first()) {
            "looks" -> looks
            "free-slots" -> freeSlots
            else -> return groups[path]
        }
        return if (parts.size == 3) section[parts[1]]?.get(parts[2]) else null
    }

    /** Each look with the ranks it has a skin for. */
    fun skinIds(): Map<String, Set<String>> = looks.mapValues { it.value.keys }

    /** The skins of [group] and of the groups within it, by their full path; every skin of the own groups for "". */
    fun groupSkins(group: String = ""): Map<String, Skin> = if (group.isEmpty()) groups else groups.filterKeys { it.startsWith("$group/") }

    companion object {
        val EMPTY = SkinCatalog(emptyList(), emptyMap(), emptyMap())

        /**
         * Reads the skins of [files], each a file name and its YAML. A rank, a look, a free slot or a skin of a group
         * named twice in two files fails, naming both, while the groups of the same name add up. Every file is read whole
         * before any of them is used, so a failure keeps the old skins.
         */
        fun read(files: List<Pair<String, YamlConfiguration>>): SkinCatalog {
            val ranks = LinkedHashMap<String, Pair<String, Rank>>()
            val looks = HashMap<String, Pair<String, Map<String, Skin>>>()
            val freeSlots = HashMap<String, Pair<String, Map<String, Skin>>>()
            val groups = HashMap<String, String>()
            val groupSkins = LinkedHashMap<String, Pair<String, Skin>>()
            val filePaths = LinkedHashMap<String, List<String>>()
            for ((name, yaml) in files) {
                try {
                    for (rank in yaml.getConfigurationSection("ranks")?.let(RanksMapper::map).orEmpty()) {
                        ranks.putIfAbsent(rank.id, name to rank)?.let { (other, _) ->
                            throw ConfigurationValueException("The rank ${rank.id} is given in $other and in $name; give it once")
                        }
                    }
                    val fileLooks = yaml.getConfigurationSection("looks")?.let(LooksMapper::map).orEmpty()
                    val fileFreeSlots = yaml.getConfigurationSection("free-slots")?.let(LooksMapper::map).orEmpty()
                    val own = GroupsReader.read(yaml)
                    giveOnce(looks, fileLooks, name, "look")
                    giveOnce(freeSlots, fileFreeSlots, name, "free slot")
                    addGroups(groups, groupSkins, own, name)
                    val paths = pathsOf("looks", fileLooks) + pathsOf("free-slots", fileFreeSlots) + own.skins.keys
                    if (paths.isNotEmpty()) filePaths[name.removeSuffix(".yml")] = paths
                } catch (e: ConfigurationValueException) {
                    throw IllegalStateException("skins/$name: ${e.message}", e)
                }
            }
            val lookFiles = looks.mapValues { it.value.first }
            val freeSlotFiles = freeSlots.mapValues { it.value.first }
            val catalog = SkinCatalog(
                ranks.values.map { it.second },
                looks.mapValues { it.value.second },
                freeSlots.mapValues { it.value.second },
                groupSkins.entries.associate { it.key to it.value.second },
                filePaths,
            )
            val known = catalog.ranks.map { it.id }.toSet() + SkinSettings.DEFAULT_RANK
            verifyRanks("look", catalog.looks, lookFiles, known)
            verifyRanks("free slot", catalog.freeSlots, freeSlotFiles, known)
            return catalog
        }

        /** Each look of [read] in [into] under [name], a look given in two files failing, naming both. */
        private fun giveOnce(into: MutableMap<String, Pair<String, Map<String, Skin>>>, read: Map<String, Map<String, Skin>>, name: String, kind: String) {
            for ((look, skins) in read) {
                into.putIfAbsent(look, name to skins)?.let { (other, _) ->
                    throw IllegalStateException("The $kind $look is given in skins/$other and in skins/$name; give it once")
                }
            }
        }

        private fun pathsOf(section: String, looks: Map<String, Map<String, Skin>>) =
            looks.flatMap { (look, skins) -> skins.keys.map { rank -> "$section/$look/$rank" } }

        /** Adds the groups and skins [read] of the file [name]: a path is one group over all files, or one skin of one. */
        private fun addGroups(groups: MutableMap<String, String>, skins: MutableMap<String, Pair<String, Skin>>, read: FileGroups, name: String) {
            for (group in read.groups) {
                skins[group]?.let { (other, _) -> throw IllegalStateException("$group is a skin in skins/$other and a group in skins/$name; rename one") }
                groups.putIfAbsent(group, name)
            }
            for ((path, skin) in read.skins) {
                groups[path]?.let { other -> throw IllegalStateException("$path is a group in skins/$other and a skin in skins/$name; rename one") }
                skins.putIfAbsent(path, name to skin)?.let { (other, _) ->
                    throw IllegalStateException("The skin $path is given in skins/$other and in skins/$name; give it once")
                }
            }
        }

        /** A skin for a rank the ranks do not list is a mistake, most likely a typo: it fails the start or the reload. */
        private fun verifyRanks(kind: String, skins: Map<String, Map<String, Skin>>, files: Map<String, String>, known: Set<String>) {
            for ((look, bySkin) in skins) {
                val unknown = bySkin.keys - known
                check(unknown.isEmpty()) {
                    "skins/${files[look]} has skins of the $kind $look for the ranks $unknown, which ranks do not list (ranks: ${known.joinToString()}); add them to ranks or rename them"
                }
            }
        }
    }
}

/**
 * The skins of the data folder's `skins/` folder, every `.yml` file of it read at start and at every reload: the ranks,
 * each look's skin per rank, the skin per rank of a look's free slot on the selection screen, and the skins of the own
 * groups of the files. See docs/characters.md.
 */
@LocalBean
internal class SkinSettings(private val plugin: CharactersPlugin) {
    /** The skins read last; replaced whole, so a reader on another thread sees one reading. */
    @Volatile
    var catalog = SkinCatalog.EMPTY
        private set

    /** The skin [look] has for the rank [given] picks, see [SkinCatalog.pick]. */
    fun pick(look: String, freeSlot: Boolean = false, given: (permission: String) -> Boolean) = catalog.pick(look, freeSlot, given)

    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun load() {
        val legacy = File(plugin.dataFolder, LEGACY_FILE)
        check(!legacy.exists()) {
            "$LEGACY_FILE is read no more: move it to $FOLDER/$PLAYERS_FILE, the skins of the players, and start again"
        }
        val files = File(plugin.dataFolder, FOLDER).listFiles { file -> file.isFile && file.extension == "yml" }.orEmpty()
            .sortedBy { it.name }
            .map { it.name to YamlConfiguration.loadConfiguration(it) }
        catalog = SkinCatalog.read(files)
    }

    companion object {
        /** The folder of the data folder holding the skin files, each read; the definitions may be spread over them. */
        const val FOLDER = "skins"

        /** The file of the players' skins, the one the plugin ships. */
        const val PLAYERS_FILE = "players.yml"

        /** The file the skins were in before the folder; a start finding it fails, pointing at the folder. */
        const val LEGACY_FILE = "skins.yml"

        /** The look of a player who plays no character. */
        const val NO_CHARACTER = "none"

        /** The rank of a player given none of `ranks`. */
        const val DEFAULT_RANK = "default"

        /** The top-level keys of a skin file with a meaning of their own; every other one is a group of skins. */
        val SECTIONS = setOf("ranks", "looks", "free-slots")
    }
}

/** `ranks`: an id per rank, each with its permission, in the order they are tried. */
internal object RanksMapper : SectionMapper<List<Rank>>() {
    override fun map(section: ConfigurationSection) = section.getKeys(false).map { id ->
        val path = section.pathOf(id)
        if (!ClassIds.ID.matches(id)) throw ConfigurationValueException("Value at \"$path\" is under $id; a rank id is 1 to 64 lower-case letters, digits, _ or -")
        if (id == SkinSettings.DEFAULT_RANK) {
            throw ConfigurationValueException("Value at \"$path\" names the rank default, the rank of players given none of ranks; give the rank another id")
        }
        val permission = section.getStringOrThrow(id)
        if (permission.isBlank()) throw ConfigurationValueException("Value at \"$path\" is empty; give the permission players of the rank $id hold")
        Rank(id, permission)
    }
}

/** `looks`: per look, a skin per rank, each a `value` and a `signature`. */
internal object LooksMapper : SectionMapper<Map<String, Map<String, Skin>>>() {
    override fun map(section: ConfigurationSection) = section.getKeys(false).associateWith { look ->
        if (!ClassIds.ID.matches(look)) {
            throw ConfigurationValueException("Value at \"${section.pathOf(look)}\" is under $look; a look is named like a class, 1 to 64 lower-case letters, digits, _ or -")
        }
        val skins = section.getConfigurationSectionOrThrow(look)
        skins.getKeys(false).associateWith { rank -> skinOf(skins.getConfigurationSectionOrThrow(rank)) }
    }

}

/** The groups of one skin file by path, and the skins in them. */
internal data class FileGroups(val groups: List<String>, val skins: Map<String, Skin>)

/**
 * The own groups of a skin file: every top-level key but [SkinSettings.SECTIONS]. A group holds groups and skins to any
 * depth; an entry with a `value` or a `signature` is a skin, which needs both, sits in a group and holds none.
 */
internal object GroupsReader {
    fun read(file: ConfigurationSection): FileGroups {
        val groups = ArrayList<String>()
        val skins = LinkedHashMap<String, Skin>()

        fun entry(parent: ConfigurationSection, id: String, path: String) {
            val place = parent.pathOf(id)
            if (!ClassIds.ID.matches(id)) {
                throw ConfigurationValueException("Value at \"$place\" is under $id; a group or a skin is named like a class, 1 to 64 lower-case letters, digits, _ or -")
            }
            val section = parent.getConfigurationSection(id)
                ?: throw ConfigurationValueException("Value at \"$place\" is neither a group of skins nor a skin with a value and a signature")
            val keys = section.getKeys(false)
            if ("value" !in keys && "signature" !in keys) {
                groups += path
                for (child in keys) entry(section, child, "$path/$child")
                return
            }
            if (path == id) throw ConfigurationValueException("Value at \"$place\" is a skin outside a group; put it in a group")
            if (keys.any(section::isConfigurationSection)) {
                throw ConfigurationValueException("Value at \"$place\" is a skin and holds a group too; a skin holds only its value and signature")
            }
            skins[path] = skinOf(section)
        }

        for (id in file.getKeys(false)) {
            if (id !in SkinSettings.SECTIONS) entry(file, id, id)
        }
        return FileGroups(groups, skins)
    }
}

private fun skinOf(section: ConfigurationSection) = Skin(base64(section, "value"), base64(section, "signature"))

private fun base64(section: ConfigurationSection, key: String): String {
    val text = section.getStringOrThrow(key).trim()
    val bytes = runCatching { Base64.getDecoder().decode(text) }.getOrNull()
    if (bytes == null || bytes.isEmpty()) {
        throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" is not Base64; copy the texture $key of the skin from mineskin.org whole")
    }
    return text
}
