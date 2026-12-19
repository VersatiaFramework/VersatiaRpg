package dev.versatia.rpg.shops.config

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.shops.ShopsPlugin
import dev.versatia.util.config.ConfigurationValueException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.logging.Level
import java.util.logging.Logger
import org.bukkit.configuration.file.YamlConfiguration

/**
 * Named item sets of archetypes/, by file name: swords.yml is the `swords` archetype, a list of `entries` like a
 * shop's own. Files that do not parse are logged and skipped; a shop pulling a missing archetype does not open.
 * Read at every start and reload, after the shipped files are extracted.
 */
@LocalBean
internal class Archetypes(private val plugin: ShopsPlugin, private val logger: Logger) {
    private var byId = emptyMap<String, List<ShopEntry>>()

    fun entries(id: String): List<ShopEntry>? = byId[id]

    fun ids(): Set<String> = byId.keys.toSortedSet()

    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun load() {
        val directory = plugin.dataFolder.toPath().resolve(DIRECTORY)
        Files.createDirectories(directory)
        val loaded = mutableMapOf<String, List<ShopEntry>>()
        Files.list(directory).use { files ->
            files.filter { it.fileName.toString().endsWith(".yml") }.sorted().forEach { file ->
                val id = file.fileName.toString().removeSuffix(".yml")
                try {
                    val yaml = Files.readString(file, StandardCharsets.UTF_8)
                    val root = YamlConfiguration.loadConfiguration(yaml.reader())
                    val raw = root.getList("entries")
                        ?: throw ConfigurationValueException("Archetype $id has no entries; give it at least one entry")
                    loaded[id] = ShopEntries.parseList("archetypes/$id.entries", raw, ShopEntries.BukkitMaterials)
                } catch (exception: ConfigurationValueException) {
                    logger.log(Level.SEVERE, "Could not read archetype $id: ${exception.message}")
                } catch (exception: Exception) {
                    logger.log(Level.SEVERE, "Could not read archetype $id.", exception)
                }
            }
        }
        byId = loaded
    }

    companion object {
        const val DIRECTORY = "archetypes"
    }
}
