package dev.versatia.rpg.skills.registry

import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getBooleanOrThrow
import dev.versatia.util.config.getStringOrNull
import dev.versatia.util.config.getStringOrThrow
import dev.versatia.util.config.loadYamlOrThrow
import dev.versatia.util.config.pathOf
import java.io.File
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.InvalidConfigurationException
import org.bukkit.plugin.Plugin

/**
 * Icons as config files write them: a `material` and an optional `model` of the server's resource pack. A skill's icon
 * is at the top of its own file, `skills/<id>.yml` of its plugin's data folder, when the plugin keeps a file per
 * skill, and under `skills.<id>` of its config.yml otherwise; next to it, `use-underwater` and `use-in-air` may say
 * where that skill may be used, instead of the server's config.yml.
 */
internal object Icons {
    /** The folder of a plugin's data folder holding a file per skill, for a plugin that keeps them so. */
    private const val FOLDER = "skills"

    /** The icon a section names with `material` and `model`. */
    fun read(section: ConfigurationSection) = Icon(materialOf(section), modelOf(section, "model"))

    /** The icons of the skills [ids] of [plugin], each from the skill's own file or, without one, from config.yml. */
    fun looksOf(plugin: Plugin, ids: List<String>) = looksOf(plugin.dataFolder, ids)

    /** The icons of the skills [ids] of a plugin whose data folder is [dataFolder]; config.yml is read only when needed. */
    fun looksOf(dataFolder: File, ids: List<String>): Map<String, SkillLook> {
        val config by lazy { configOf(dataFolder, ids) }
        return ids.associateWith { id ->
            val own = dataFolder.resolve("$FOLDER/$id.yml")
            if (own.isFile) ownLookOf(load(own, dataFolder, "$FOLDER/$id.yml"), id) else lookOf(config, id)
        }
    }

    /** The icon of the skill [id] under `skills.<id>` of [config]. */
    fun lookOf(config: ConfigurationSection, id: String): SkillLook {
        val section = config.getConfigurationSection("skills.$id") ?: throw ConfigurationValueException(
            "config.yml has no section \"skills.$id\" for the icon of the skill, nor is there a file $FOLDER/$id.yml; add one such as " +
                "skills: { $id: { material: blaze_powder } }, or ship $FOLDER/$id.yml with material: blaze_powder",
        )
        return lookIn(section)
    }

    /** The icon at the top of [file], the skill [id]'s own file; a mistake names the file. */
    fun ownLookOf(file: ConfigurationSection, id: String): SkillLook = try {
        lookIn(file)
    } catch (e: ConfigurationValueException) {
        throw ConfigurationValueException("The skill \"$id\" could not be read from $FOLDER/$id.yml: ${e.message}")
    }

    private fun lookIn(section: ConfigurationSection) = SkillLook(
        read(section),
        modelOf(section, "cooldown-model"),
        Places(flagOf(section, "use-underwater"), flagOf(section, "use-in-air")),
        modelOf(section, "unusable-model"),
        modelOf(section, "active-model"),
        modelOf(section, "unaffordable-model"),
    )

    private fun flagOf(section: ConfigurationSection, key: String) = if (section.contains(key)) section.getBooleanOrThrow(key) else null

    private fun configOf(dataFolder: File, ids: List<String>): ConfigurationSection {
        val file = dataFolder.resolve("config.yml")
        if (!file.isFile) throw ConfigurationValueException(
            "There is no \"${file.path}\" to hold the icons of the skills, nor a file $FOLDER/${ids.first()}.yml; " +
                "ship $FOLDER/${ids.first()}.yml with material: blaze_powder, or a config.yml with skills: { ${ids.first()}: { material: blaze_powder } }",
        )
        return load(file, dataFolder, "config.yml")
    }

    private fun load(file: File, dataFolder: File, shown: String) = try {
        loadYamlOrThrow(file, dataFolder)
    } catch (e: InvalidConfigurationException) {
        throw ConfigurationValueException("$shown cannot be read for the icons of the skills: ${e.message}")
    }

    private fun materialOf(section: ConfigurationSection): Material {
        val name = section.getStringOrThrow("material")
        val material = Material.matchMaterial(name)
        if (material == null || material.isAir || !material.isItem)
            throw ConfigurationValueException("Value at \"${section.pathOf("material")}\" is \"$name\", which is no item; write the id of a Minecraft item, such as blaze_powder")
        return material
    }

    private fun modelOf(section: ConfigurationSection, key: String) = section.getStringOrNull(key)?.let { model ->
        NamespacedKey.fromString(model)
            ?: throw ConfigurationValueException("Value at \"${section.pathOf(key)}\" is \"$model\", which is not a model id; a model id is namespace:path, such as rpg:skills/whirlwind")
    }
}
