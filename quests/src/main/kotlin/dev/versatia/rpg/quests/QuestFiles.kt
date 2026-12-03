package dev.versatia.rpg.quests

import dev.versatia.util.config.ConfigurationValueException
import java.io.File
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import org.yaml.snakeyaml.error.YAMLException

/**
 * The `quests` folder of the data folder: every `.yml` file in it, to any depth, is a quest whose id is its path
 * without `.yml` (`town/landfall`). All of them are read or none: the error names every file that fails and its place.
 */
internal object QuestFiles {
    const val FOLDER = "quests"

    /** The longest id a quest may have, as the database keeps it. */
    const val MAX_ID = 100

    fun read(folder: File, reader: QuestReader): Map<String, Quest> {
        val errors = mutableListOf<String>()
        val quests = files(folder).mapNotNull { file ->
            val path = file.relativeTo(folder).invariantSeparatorsPath
            try {
                val id = path.removeSuffix(".yml")
                if (id.split('/').any { !QuestReader.NAME.matches(it) }) {
                    throw ConfigurationValueException("Its folders and its name, the quest's id, are each ${QuestReader.NAMING}")
                }
                if (id.length > MAX_ID) throw ConfigurationValueException("Its path, the quest's id, is longer than $MAX_ID characters")
                id to parse(id, file.readText(), reader)
            } catch (e: ConfigurationValueException) {
                errors += "$FOLDER/$path: ${e.message}"
                null
            }
        }.toMap()
        if (errors.isNotEmpty()) throw ConfigurationValueException("Quests cannot be read:\n" + errors.joinToString("\n"))
        return quests
    }

    /** What tells that a file changed: its path, when it was last written and its size. */
    data class Stamp(val path: String, val modified: Long, val size: Long)

    fun stamp(folder: File) = files(folder).map { Stamp(it.path, it.lastModified(), it.length()) }.toList()

    fun parse(id: String, yaml: String, reader: QuestReader): Quest {
        val root = try {
            Yaml(SafeConstructor(LoaderOptions().apply { isAllowDuplicateKeys = false })).load<Any?>(yaml)
        } catch (e: YAMLException) {
            throw ConfigurationValueException("Not YAML: ${e.message}")
        }
        return reader.read(id, QuestValue(root, ""))
    }

    private fun files(folder: File) =
        if (folder.isDirectory) folder.walkTopDown().filter { it.isFile && it.extension == "yml" }.sortedBy { it.invariantSeparatorsPath } else emptySequence()
}
