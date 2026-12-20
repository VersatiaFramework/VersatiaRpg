package dev.versatia.rpg.shops.purchases

import dev.versatia.database.Database
import dev.versatia.di.LocalBean
import java.time.Instant
import java.util.UUID
import java.util.logging.Level
import java.util.logging.Logger

/**
 * What every character bought of the entries sold once, in the table `purchases`. The rows of a character are read when
 * the character is selected and kept while the plugin runs, so asking and recording touch memory only; a record is
 * written in the background. A record that cannot be written still counts until the plugin stops. Server thread only.
 */
@LocalBean
internal class Purchases(private val database: Database, private val logger: Logger) {
    private val book = PurchaseBook()

    /** Whether [character] bought [purchase]; null while their purchases are not read, see [load]. */
    fun has(character: UUID, purchase: Purchase): Boolean? = book.has(character, purchase)

    /** Whether the purchases of [character] were read. */
    fun isRead(character: UUID): Boolean = book.isRead(character)

    /** Reads the purchases of [character] in the background, unless they were read already. */
    fun load(character: UUID) {
        if (book.isRead(character)) return
        database.async {
            sql("SELECT shop_id, entry_key FROM {prefix}purchases WHERE character_id = :character", "character" to character)
                .list { row -> Purchase(row.string("shop_id"), row.string("entry_key")) }
        }.thenSync { rows ->
            book.read(character, rows)
        }.onFailureSync { failure ->
            logger.log(Level.SEVERE, "Could not read what character $character bought; what is sold once stays closed to them.", failure)
        }
    }

    /** Notes that [character], whose purchases are read, bought [purchase]. */
    fun record(character: UUID, purchase: Purchase) {
        book.add(character, purchase)
        val row = mapOf(
            "character_id" to character,
            "shop_id" to purchase.shop,
            "entry_key" to purchase.entry,
            "bought_at" to Instant.now(),
        )
        database.async { upsert("purchases", row, "character_id", "shop_id", "entry_key") }.onFailureSync { failure ->
            logger.log(Level.SEVERE, "Could not save that character $character bought ${purchase.entry} at shop ${purchase.shop}.", failure)
        }
    }

    /** Forgets everything [character] bought, as when the character is deleted. */
    fun delete(character: UUID) {
        book.forget(character)
        database.async {
            sql("DELETE FROM {prefix}purchases WHERE character_id = :character", "character" to character).update()
        }.onFailureSync { failure ->
            logger.log(Level.SEVERE, "Could not delete the purchases of the deleted character $character.", failure)
        }
    }
}
