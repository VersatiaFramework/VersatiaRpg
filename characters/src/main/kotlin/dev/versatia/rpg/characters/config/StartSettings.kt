package dev.versatia.rpg.characters.config

import dev.versatia.Phase
import dev.versatia.config.Value
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.rpg.characters.CharactersPlugin
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.configuration.file.YamlConfiguration

/**
 * starts.yml of the data folder, read at start and at every reload: the start of every class and the parts a class
 * has of its own, which win over those. `/characters start` changes it here and writes the file back.
 */
@LocalBean
internal class StartSettings(plugin: CharactersPlugin, private val settings: CharacterSettings) {
    @Value(EVERY_CLASS, file = FILE, mapper = StartMapper::class)
    var everyClass: Start? = null

    @Value(CLASSES, file = FILE, mapper = ClassStartsMapper::class)
    var classes: Map<String, Start>? = null

    private val file = plugin.dataFolder.resolve(FILE)

    /** The start of a new character of [classId]: each part the class's own, else every class's, else vanilla's; null for every class's. */
    fun of(classId: String?) = resolve(classId?.let { classes?.get(it) }, everyClass) { Bukkit.getWorlds().first().spawnLocation }

    /** The state of a player who plays no character any more: nothing, at [lobby], else at the place of every class. */
    fun blank(lobby: Location?) = ResolvedStart(lobby ?: everyClass?.location?.clone() ?: Bukkit.getWorlds().first().spawnLocation, emptyMap(), emptyList())

    /** The start [classId] has of its own, or that of every class for null. */
    operator fun get(classId: String?) = (if (classId == null) everyClass else classes?.get(classId)) ?: Start()

    /** Replaces the start of [classId] (every class for null) with [change] of it; nothing changes when starts.yml cannot be written. */
    fun update(classId: String?, change: (Start) -> Start) {
        val changed = change(this[classId])
        val newEveryClass = if (classId == null) changed else everyClass
        val newClasses = if (classId == null) classes.orEmpty()
        else classes.orEmpty().filterKeys { it != classId } + if (changed.isEmpty) emptyMap() else mapOf(classId to changed)
        save(newEveryClass ?: Start(), newClasses)
        everyClass = newEveryClass
        classes = newClasses
    }

    private fun save(every: Start, perClass: Map<String, Start>) {
        val yaml = if (file.exists()) YamlConfiguration.loadConfiguration(file) else YamlConfiguration()
        StartMapper.write(yaml.createSection(EVERY_CLASS), every)
        val classSections = yaml.createSection(CLASSES)
        perClass.forEach { (id, start) -> StartMapper.write(classSections.createSection(id), start) }
        yaml.save(file)
    }

    /** A start for a class config.yml does not list is a mistake, most likely a typo: it fails the start or the reload. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun checkClasses() {
        val unknown = classes.orEmpty().keys - settings.classes.toSet()
        check(unknown.isEmpty()) {
            "$FILE has a start for the classes $unknown, which config.yml does not list (classes: ${settings.classes.joinToString()}); remove them or add the classes"
        }
    }

    companion object {
        const val FILE = "starts.yml"
        private const val EVERY_CLASS = "every-class"
        private const val CLASSES = "classes"
    }
}
