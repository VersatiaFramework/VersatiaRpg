package dev.versatia.rpg.stats

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.messages.Messages
import dev.versatia.rpg.stats.config.StatSettings
import net.kyori.adventure.text.Component

/**
 * The names of stats as players read them, from `messages/stats.yml`: a stat of stats.yml always, a vanilla attribute
 * where the server names it there, else from each player's game language.
 */
@LocalBean
internal class StatNames(private val settings: StatSettings, private val messages: Messages) {
    fun of(stat: Stat): Component = messages.getOrNull(keyOf(stat))?.get() ?: stat.attribute?.let { Component.translatable(it) } ?: messages[keyOf(stat)].get()

    /** Every stat of stats.yml needs its name, so a missing one fails the start or the reload instead of `/stats`. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun checkStatNames() {
        val missing = settings.definitions.keys.filter { keyOf(it) !in messages }
        check(missing.isEmpty()) { "messages/stats.yml has no name for the stats $missing of stats.yml; add ${keyOf(missing.first())}: \"...\"" }
    }

    private fun keyOf(stat: Stat) = "stat.${stat.key.namespace}.${stat.key.key}"
}
