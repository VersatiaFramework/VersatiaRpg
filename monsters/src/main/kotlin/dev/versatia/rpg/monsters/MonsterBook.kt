package dev.versatia.rpg.monsters

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.monsters.definition.DefinitionFiles
import dev.versatia.rpg.monsters.definition.DefinitionReader
import dev.versatia.rpg.monsters.definition.Definitions
import dev.versatia.rpg.monsters.definition.Kind
import dev.versatia.rpg.monsters.link.ItemsLink
import dev.versatia.rpg.monsters.link.NoItems
import dev.versatia.rpg.monsters.link.NoRegions
import dev.versatia.rpg.monsters.link.RegionsLink
import dev.versatia.text.Text
import dev.versatia.util.config.ConfigurationValueException
import java.util.logging.Logger
import net.kyori.adventure.text.Component
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.server.ServerLoadEvent

/**
 * The files of `attacks/`, `traits/`, `monsters/` and `packs/`, read once the server has started, when every plugin has
 * added its kinds of attacks and traits and its items and regions exist, and again at every reload, which a mistake fails; a failed read
 * keeps what was read before, and at the server's start leaves nothing. Every successful read raises [version]. Server thread only.
 */
@LocalBean
internal class MonsterBook(
    plugin: MonstersPlugin,
    private val text: Text,
    private val logger: Logger,
    private val items: ItemsLink = NoItems,
    private val regions: RegionsLink = NoRegions,
) : Listener {
    private val folder = plugin.dataFolder
    private var started = false

    var definitions = Definitions.EMPTY
        private set

    /** How many times the files were read with success. */
    var version = 0
        private set

    /** Why the files failed the last time they were read, while they still do. */
    var failure: String? = null
        private set

    /** The kinds of special attacks and of traits files may name. */
    var kinds = emptyMap<String, Kind>()
    var traitKinds = emptyMap<String, Kind>()

    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun reload() {
        if (started) readOrFail()
    }

    @EventHandler
    fun onServerLoad(event: ServerLoadEvent) {
        if (started) return
        started = true
        readAgain()
    }

    /** Reads the files again once the server has started; a mistake is logged. */
    fun readAgain() {
        if (!started) return
        try {
            readOrFail()
        } catch (e: ConfigurationValueException) {
            logger.severe(e.message)
        }
    }

    private fun readOrFail() {
        try {
            definitions = DefinitionFiles.read(folder, DefinitionReader(kinds, items::exists, if (regions.isPresent) regions::exists else null, ::name, traitKinds = traitKinds))
        } catch (e: ConfigurationValueException) {
            failure = e.message
            throw e
        }
        failure = null
        version++
        if (!regions.isPresent && definitions.packs.isNotEmpty()) logger.warning("Packs live in the regions of VersatiaRegions, which is not on the server: no pack appears")
    }

    private fun name(input: String): Component {
        text.argumentNames(input).firstOrNull()?.let { throw IllegalArgumentException("{$it} is no argument: a monster's name takes none") }
        return text.parse(input)
    }
}
