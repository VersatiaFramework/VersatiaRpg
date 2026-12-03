package dev.versatia.rpg.quests.store

import dev.versatia.database.Database
import dev.versatia.database.store.PlayerStore
import dev.versatia.di.LocalBean

/** The quests of every player, loaded before they join and saved after every change, when they quit and when the plugin stops. */
@LocalBean
internal class Progresses(database: Database) : PlayerStore<Progress> by database.playerStore(ProgressSchema)
