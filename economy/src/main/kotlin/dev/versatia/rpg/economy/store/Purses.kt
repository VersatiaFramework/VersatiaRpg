package dev.versatia.rpg.economy.store

import dev.versatia.database.Database
import dev.versatia.database.store.PlayerStore
import dev.versatia.di.LocalBean

/** The money of every player, loaded before they join and saved after every change, when they quit and when the plugin stops. */
@LocalBean
internal class Purses(database: Database) : PlayerStore<Purse> by database.playerStore(PurseSchema)
