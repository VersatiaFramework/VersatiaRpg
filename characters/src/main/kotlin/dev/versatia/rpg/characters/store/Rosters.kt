package dev.versatia.rpg.characters.store

import dev.versatia.database.Database
import dev.versatia.database.store.PlayerStore
import dev.versatia.di.LocalBean
import dev.versatia.rpg.characters.session.LiveStates
import dev.versatia.rpg.characters.session.PlayClock

/**
 * The characters of every player, loaded before they join and saved when they quit, by autosave and when the plugin
 * stops. Leaving the server ends the session of the character played, adding to its play time, and puts the state the
 * player leaves with into that character's row.
 */
@LocalBean
internal class Rosters(database: Database, clock: PlayClock, live: LiveStates) : PlayerStore<Roster> by database.playerStore(
    RosterSchema,
    onLeave = { player, roster -> live.into(clock.stop(player)?.let(roster::played) ?: roster, player) },
)
