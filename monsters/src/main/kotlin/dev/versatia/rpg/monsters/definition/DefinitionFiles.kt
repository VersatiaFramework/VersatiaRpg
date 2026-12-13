package dev.versatia.rpg.monsters.definition

import dev.versatia.rpg.monsters.MonsterValue
import dev.versatia.util.config.ConfigurationValueException
import java.io.File
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import org.yaml.snakeyaml.error.YAMLException

/**
 * The folders `attacks`, `traits`, `monsters` and `packs` of the data folder: every `.yml` file in them, to any depth, defines one
 * thing whose id is its path without `.yml` (`forest/wolf`). All of them are read or none: the error names every file
 * that fails and its place.
 */
internal object DefinitionFiles {
    const val ATTACKS = "attacks"
    const val TRAITS = "traits"
    const val MONSTERS = "monsters"
    const val PACKS = "packs"

    /** What each part of an id may be. */
    val NAME = Regex("[a-z0-9_-]{1,64}")

    fun read(dataFolder: File, reader: DefinitionReader): Definitions {
        val errors = mutableListOf<String>()
        val attacks = read(dataFolder, ATTACKS, errors, reader::readAttack)
        val traits = read(dataFolder, TRAITS, errors, reader::readTrait)
        val monsters = read(dataFolder, MONSTERS, errors) { id, value -> reader.readMonster(id, value, attacks, traits) }
        val packs = read(dataFolder, PACKS, errors) { id, value -> reader.readPack(id, value, monsters) }
        if (errors.isNotEmpty()) throw ConfigurationValueException("The monster files cannot be read:\n" + errors.joinToString("\n"))
        return Definitions(monsters, attacks, packs, traits)
    }

    /** What tells that a file changed: its path, when it was last written and its size. */
    data class Stamp(val path: String, val modified: Long, val size: Long)

    fun stamp(dataFolder: File) = listOf(ATTACKS, TRAITS, MONSTERS, PACKS).flatMap { folder ->
        files(dataFolder.resolve(folder)).map { Stamp(it.path, it.lastModified(), it.length()) }.toList()
    }

    private fun <T> read(dataFolder: File, name: String, errors: MutableList<String>, read: (String, MonsterValue) -> T): Map<String, T> {
        val folder = dataFolder.resolve(name)
        return files(folder).mapNotNull { file ->
            val path = file.relativeTo(folder).invariantSeparatorsPath
            try {
                val id = path.removeSuffix(".yml")
                if (id.split('/').any { !NAME.matches(it) }) {
                    throw ConfigurationValueException("Its folders and its name, its id, are each 1 to 64 lower-case letters, digits, '_' or '-'")
                }
                id to read(id, MonsterValue(parse(file.readText()), ""))
            } catch (e: ConfigurationValueException) {
                errors += "$name/$path: ${e.message}"
                null
            }
        }.toMap()
    }

    fun parse(yaml: String): Any? = try {
        Yaml(SafeConstructor(LoaderOptions().apply { isAllowDuplicateKeys = false })).load<Any?>(yaml)
    } catch (e: YAMLException) {
        throw ConfigurationValueException("Not YAML: ${e.message}")
    }

    private fun files(folder: File) =
        if (folder.isDirectory) folder.walkTopDown().filter { it.isFile && it.extension == "yml" }.sortedBy { it.invariantSeparatorsPath } else emptySequence()
}
