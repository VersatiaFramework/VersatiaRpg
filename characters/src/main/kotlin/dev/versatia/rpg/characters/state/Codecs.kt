package dev.versatia.rpg.characters.state

import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.NamespacedKey
import org.bukkit.Registry
import org.bukkit.potion.PotionEffect

/** A location as `x;y;z;yaw;pitch;world`, the world's name last, since a name may hold anything. */
internal object Locations {
    fun encode(location: Location) = with(location) { "$x;$y;$z;$yaw;$pitch;${world.name}" }

    /** The location, or null when its world is not loaded under that name. */
    fun decode(text: String): Location? {
        val parts = text.split(';', limit = 6)
        require(parts.size == 6) { "\"$text\" is not a location written as x;y;z;yaw;pitch;world" }
        val world = Bukkit.getWorld(parts[5]) ?: return null
        return Location(world, parts[0].toDouble(), parts[1].toDouble(), parts[2].toDouble(), parts[3].toFloat(), parts[4].toFloat())
    }
}

/** Potion effects as `key,duration,amplifier,ambient,particles,icon`, separated by `;`. */
internal object Effects {
    fun encode(effects: Collection<PotionEffect>) = effects.joinToString(";") {
        listOf(it.type.key.asString(), it.duration, it.amplifier, it.isAmbient, it.hasParticles(), it.hasIcon()).joinToString(",")
    }

    /** The effects; one whose type the server no longer knows is left out. */
    fun decode(text: String) = text.split(';').filter(String::isNotEmpty).mapNotNull { effect ->
        val parts = effect.split(',')
        require(parts.size == 6) { "\"$effect\" is not an effect written as key,duration,amplifier,ambient,particles,icon" }
        val type = NamespacedKey.fromString(parts[0])?.let(Registry.MOB_EFFECT::get) ?: return@mapNotNull null
        PotionEffect(type, parts[1].toInt(), parts[2].toInt(), parts[3].toBoolean(), parts[4].toBoolean(), parts[5].toBoolean())
    }
}
