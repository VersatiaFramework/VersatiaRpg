package dev.versatia.rpg.characters.store

import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** The migrations against a real SQLite database, the tokens written out as SQLite takes them. */
class MigrationsTest {
    private val tokens = mapOf(
        "{prefix}" to "characters_", "{uuid}" to "BLOB", "{timestamp}" to "TIMESTAMP", "{bytes}" to "BLOB", "{text}" to "TEXT", "{table_options}" to "",
    )

    private fun migrate(connection: Connection, vararg files: String) {
        for (file in files) {
            val sql = File("src/main/resources/database/migrations/$file").readLines().filterNot { it.trimStart().startsWith("--") }.joinToString("\n")
            val expanded = tokens.entries.fold(sql) { text, (token, value) -> text.replace(token, value) }
            for (statement in expanded.split(";").map(String::trim).filter(String::isNotEmpty)) connection.createStatement().use { it.execute(statement) }
        }
    }

    private fun insert(connection: Connection, account: UUID, classId: String, created: String, playing: Boolean = false) {
        connection.prepareStatement(
            "INSERT INTO characters_characters (id, account, class_id, created_at, play_time, playing, location, inventory) VALUES (?, ?, ?, ?, 7, ?, 'world', x'00')",
        ).use { statement ->
            statement.setBytes(1, UUID.randomUUID().toString().toByteArray())
            statement.setBytes(2, account.toString().toByteArray())
            statement.setString(3, classId)
            statement.setString(4, created)
            statement.setBoolean(5, playing)
            statement.executeUpdate()
        }
    }

    private fun rows(connection: Connection) = connection.createStatement().use { statement ->
        statement.executeQuery("SELECT account, slot, class_id, playing, location FROM characters_characters ORDER BY account, slot").use { result ->
            buildList { while (result.next()) add(listOf(String(result.getBytes(1)), result.getInt(2), result.getString(3), result.getBoolean(4), result.getString(5))) }
        }
    }

    @Test
    fun `existing characters keep their class and state and get the slots of their order of creation`() {
        val first = UUID.randomUUID()
        val second = UUID.randomUUID()
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            migrate(connection, "V1__create_characters.sql", "V2__playing.sql")
            insert(connection, first, "mage", "2026-01-02T10:00:00Z", playing = true)
            insert(connection, first, "warrior", "2026-01-01T10:00:00Z")
            insert(connection, first, "archer", "2026-01-03T10:00:00Z")
            insert(connection, second, "mage", "2026-02-01T10:00:00Z")
            migrate(connection, "V3__character_slots.sql")
            assertEquals(
                listOf(
                    listOf(first.toString(), 1, "warrior", false, "world"), listOf(first.toString(), 2, "mage", true, "world"),
                    listOf(first.toString(), 3, "archer", false, "world"), listOf(second.toString(), 1, "mage", false, "world"),
                ).sortedWith(compareBy({ it[0] as String }, { it[1] as Int })),
                rows(connection),
            )
        }
    }

    @Test
    fun `afterwards a slot holds one character, and a character may have no class`() {
        val account = UUID.randomUUID()
        DriverManager.getConnection("jdbc:sqlite::memory:").use { connection ->
            migrate(connection, "V1__create_characters.sql", "V2__playing.sql", "V3__character_slots.sql")
            fun add(slot: Int, classId: String?) = connection.prepareStatement(
                "INSERT INTO characters_characters (id, account, slot, class_id, created_at) VALUES (?, ?, ?, ?, '2026-03-01T10:00:00Z')",
            ).use {
                it.setBytes(1, UUID.randomUUID().toString().toByteArray())
                it.setBytes(2, account.toString().toByteArray())
                it.setInt(3, slot)
                it.setString(4, classId)
                it.executeUpdate()
            }
            add(1, null)
            add(2, null)
            assertFailsWith<java.sql.SQLException> { add(1, "mage") }
            assertTrue(rows(connection).all { it[2] == null })
        }
    }
}
