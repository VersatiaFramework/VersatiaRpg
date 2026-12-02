package dev.versatia.rpg.stealth.effect

import dev.versatia.config.ValueMapper
import dev.versatia.util.config.ConfigurationValueException
import dev.versatia.util.config.getDoubleOrThrow
import dev.versatia.util.config.getIntOrThrow
import dev.versatia.util.config.getStringOrThrow
import dev.versatia.util.config.pathOf
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import org.bukkit.Color
import org.bukkit.Location
import org.bukkit.NamespacedKey
import org.bukkit.Particle
import org.bukkit.Registry
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.MemoryConfiguration
import org.bukkit.entity.Player
import org.bukkit.util.Vector

/**
 * Particles one viewer sees around a player who vanished from their sight or appeared in it: [count] of them [lift]
 * blocks above the feet, scattered by [spread] at [speed], or, with a [ring] radius, [count] on a circle of that radius
 * drawn in towards the body at [speed].
 */
internal class SightParticle(
    val particle: Particle,
    val data: Any?,
    val count: Int,
    val lift: Double,
    val spread: Vector,
    val speed: Double,
    val ring: Double,
) {
    fun show(viewer: Player, feet: Location) {
        if (ring <= 0.0) return spawn(viewer, feet.clone().add(0.0, lift, 0.0), count, spread)
        for (i in 0 until count) {
            val angle = 2 * PI * i / count
            val inward = Vector(-cos(angle) * ring, 0.0, -sin(angle) * ring)
            // A count of 0 makes the offset the particle's direction
            spawn(viewer, feet.clone().add(-inward.x, lift, -inward.z), 0, inward)
        }
    }

    private fun spawn(viewer: Player, at: Location, count: Int, offset: Vector) {
        particle.builder().location(at).count(count).offset(offset.x, offset.y, offset.z).speed(speed).data(data).receivers(viewer)
            .force(true).spawn()
    }
}

/**
 * A list of [SightParticle]s: `- {particle: cloud, count: 20, lift: 1.0, spread: {x: 0.3, y: 0.5, z: 0.3}, speed: 0.04}`,
 * `- {particle: white_smoke, ring: 1.3, count: 14, lift: 1.0, speed: 0.12}`, `- {particle: dust, color: '#7fd4ff', size: 1.5}`.
 * A mistake names its place, the first particle of a list being `[1]`.
 */
internal object SightParticlesMapper : ValueMapper<List<SightParticle>> {
    override fun map(section: ConfigurationSection, key: String): List<SightParticle> {
        val path = section.pathOf(key)
        val list = section.getList(key) ?: throw ConfigurationValueException("Value at \"$path\" is not a list of particles; an empty one is []")
        return list.mapIndexed { index, entry ->
            val at = "$path[${index + 1}]"
            val fields = entry as? Map<*, *>
                ?: throw ConfigurationValueException("Value at \"$at\" is not a particle; one is written {particle: cloud, count: 20, lift: 1.0}")
            particleOf(MemoryConfiguration().createSection(at, fields))
        }
    }

    private fun particleOf(entry: ConfigurationSection): SightParticle {
        val name = entry.getStringOrThrow("particle")
        val particle = NamespacedKey.fromString(name.lowercase())?.let(Registry.PARTICLE_TYPE::get)
            ?: throw ConfigurationValueException("Value at \"${entry.pathOf("particle")}\" is \"$name\", which names no particle; /particle lists them")
        return SightParticle(
            particle,
            dataOf(entry, particle, name),
            count = if (entry.contains("count")) atLeast(entry, "count", 1) else 1,
            lift = if (entry.contains("lift")) entry.getDoubleOrThrow("lift") else 1.0,
            spread = if (entry.contains("spread")) vectorOf(entry, "spread") else Vector(),
            speed = if (entry.contains("speed")) atLeastZero(entry, "speed") else 0.0,
            ring = if (entry.contains("ring")) atLeastZero(entry, "ring") else 0.0,
        )
    }

    private fun dataOf(entry: ConfigurationSection, particle: Particle, name: String): Any? = when (particle.dataType) {
        Void::class.java -> null
        Color::class.java -> colorOf(entry)
        Particle.DustOptions::class.java -> Particle.DustOptions(colorOf(entry), if (entry.contains("size")) atLeastZero(entry, "size").toFloat() else 1f)
        else -> throw ConfigurationValueException(
            "Value at \"${entry.pathOf("particle")}\" is \"$name\", a particle that needs more than a colour; take one that needs nothing or a colour",
        )
    }

    private fun colorOf(entry: ConfigurationSection): Color {
        if (!entry.contains("color")) return Color.WHITE
        val text = entry.getStringOrThrow("color")
        val rgb = text.removePrefix("#").takeIf { text.startsWith("#") && it.length == 6 }?.toIntOrNull(16)
            ?: throw ConfigurationValueException("Value at \"${entry.pathOf("color")}\" is \"$text\"; a colour is written '#rrggbb', such as '#7fd4ff'")
        return Color.fromRGB(rgb)
    }

    private fun vectorOf(entry: ConfigurationSection, key: String): Vector {
        val section = entry.getConfigurationSection(key)
            ?: throw ConfigurationValueException("Value at \"${entry.pathOf(key)}\" is not a spread; one is written {x: 0.3, y: 0.5, z: 0.3}")
        return Vector(section.getDoubleOrThrow("x"), section.getDoubleOrThrow("y"), section.getDoubleOrThrow("z"))
    }

    private fun atLeast(entry: ConfigurationSection, key: String, least: Int) = entry.getIntOrThrow(key).also {
        if (it < least) throw ConfigurationValueException("Value at \"${entry.pathOf(key)}\" must be at least $least, got $it")
    }

    private fun atLeastZero(entry: ConfigurationSection, key: String) = entry.getDoubleOrThrow(key).also {
        if (it < 0) throw ConfigurationValueException("Value at \"${entry.pathOf(key)}\" must not be below 0, got $it")
    }
}
