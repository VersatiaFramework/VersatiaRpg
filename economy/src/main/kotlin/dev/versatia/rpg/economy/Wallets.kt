package dev.versatia.rpg.economy

import dev.versatia.database.Database
import dev.versatia.database.store
import dev.versatia.database.store.KeyedStore
import dev.versatia.di.LocalBean
import java.util.UUID

/**
 * The wallets of the characters being played, by character ID. A wallet is loaded when its character is selected and
 * saved and forgotten when the character is left, so reading and changing a loaded wallet touches memory only; a save
 * runs in the background.
 */
@LocalBean
internal class Wallets(database: Database) : KeyedStore<UUID, Wallet> by database.store("wallets", Wallet::characterId, { Wallet(it) })
