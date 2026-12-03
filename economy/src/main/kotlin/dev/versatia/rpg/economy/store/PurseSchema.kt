package dev.versatia.rpg.economy.store

import dev.versatia.database.SqlScope
import dev.versatia.database.store.StoreSchema
import java.util.UUID

/**
 * The money of an account as one value: all rows of `wallets` with that account, read at once, so a player's money is
 * there before they join. A save writes the rows that changed and deletes the ones that are gone. See
 * database/migrations.
 */
internal object PurseSchema : StoreSchema<UUID, Purse> {
    private const val TABLE = "wallets"

    override val name = TABLE

    override fun load(sql: SqlScope, key: UUID): Purse? {
        val rows = sql.sql("SELECT owner, balance FROM {prefix}wallets WHERE account = :account", "account" to key)
            .list { it.uuid("owner") to it.long("balance") }
        return if (rows.isEmpty()) null else Purse(key, rows.toMap())
    }

    override fun create(key: UUID) = Purse(key)

    override fun save(sql: SqlScope, key: UUID, value: Purse, previous: Purse?) {
        val before = previous?.balances.orEmpty()
        value.balances.filter { (owner, balance) -> before[owner] != balance }
            .forEach { (owner, balance) -> sql.upsert(TABLE, mapOf("account" to key, "owner" to owner, "balance" to balance), "account", "owner") }
        (before.keys - value.balances.keys).forEach { owner ->
            sql.sql("DELETE FROM {prefix}wallets WHERE account = :account AND owner = :owner", "account" to key, "owner" to owner).update()
        }
    }

    override fun delete(sql: SqlScope, key: UUID) {
        sql.sql("DELETE FROM {prefix}wallets WHERE account = :account", "account" to key).update()
    }
}
