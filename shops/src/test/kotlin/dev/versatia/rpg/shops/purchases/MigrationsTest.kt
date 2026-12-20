package dev.versatia.rpg.shops.purchases

import java.io.File
import java.sql.DriverManager
import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertFailsWith

/** The migration against a real SQLite database, the tokens written out as SQLite takes them. */
class MigrationsTest {
    private val tokens = mapOf("{prefix}" to "shops_", "{uuid}" to "BLOB", "{timestamp}" to "TIMESTAMP", "{table_options}" to "")

    @Test
    fun `the table holds one row per character, shop and entry`() {
        val sql = File("src/main/resources/database/migrations/V1__create_purchases.sql")
            .readLines().filterNot { it.trimStart().startsWith("--") }.joinToString("\n")
        val expanded = tokens.entries.fold(sql) { text, (token, value) -> text.replace(token, value) }
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            connection.createStatement().use { statement ->
                expanded.split(";").map(String::trim).filter(String::isNotEmpty).forEach(statement::execute)
                fun insert(shop: String) = statement.execute(
                    "INSERT INTO shops_purchases (character_id, shop_id, entry_key, bought_at) VALUES (x'01', '$shop', 'iron_helmet', '2026-12-20T10:00:00Z')",
                )
                insert("pancerze-t1")
                insert("bronie-t1")
                assertFailsWith<SQLException> { insert("pancerze-t1") }
            }
        }
    }
}
