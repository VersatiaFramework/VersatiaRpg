package dev.versatia.rpg.characters.store

import dev.versatia.database.SqlScope
import dev.versatia.database.Statement
import dev.versatia.rpg.characters.Character
import java.io.File
import java.lang.reflect.Proxy
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration

/** What a save writes, against a scope that records the statements instead of running them. */
class RosterSchemaTest {
    private val account = UUID.randomUUID()
    private val statements = mutableListOf<String>()
    private val upserted = mutableListOf<Map<*, *>>()

    private val scope = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(SqlScope::class.java)) { _, method, args ->
        when (method.name) {
            "upsert" -> 1.also { upserted += args[1] as Map<*, *> }
            "sql" -> statement(args[0] as String)
            else -> error("unexpected ${method.name}")
        }
    } as SqlScope

    private fun statement(sql: String) = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(Statement::class.java)) { _, method, _ ->
        if (method.name == "update") 1.also { statements += sql } else error("unexpected ${method.name}")
    } as Statement

    private var next = 0

    private fun slot(classId: String?, stash: Stash? = null) =
        Slot(Character(UUID.randomUUID(), account, ++next, classId, Instant.parse("2026-11-24T10:00:00Z"), null, Duration.ZERO), stash)

    private fun stash() = Stash("0.5;64.0;0.5;0.0;0.0;world", null, ByteArray(1), ByteArray(1), 20.0, 20, 5f, 0f, 3, 0.5f, 30, "")

    @Test
    fun `a first save writes every character`() {
        RosterSchema.save(scope, account, Roster(account, listOf(slot("warrior"), slot("mage"))), null)
        assertEquals(2, upserted.size)
        assertEquals(emptyList(), statements)
    }

    @Test
    fun `only the characters that changed are written, and those gone deleted`() {
        val warrior = slot("warrior")
        val mage = slot("mage")
        val previous = Roster(account, listOf(warrior, mage))
        RosterSchema.save(scope, account, previous.with(warrior.copy(stash = stash())).without(mage.character.id), previous)
        assertEquals(listOf(warrior.character.id), upserted.map { it["id"] })
        assertEquals(listOf("DELETE FROM {prefix}characters WHERE id = :id"), statements)
    }

    @Test
    fun `a change of the character played writes both rows with their mark`() {
        val warrior = slot("warrior")
        val mage = slot("mage")
        val previous = Roster(account, listOf(warrior, mage), active = warrior.character.id)
        RosterSchema.save(scope, account, previous.copy(active = mage.character.id), previous)
        assertEquals<Map<*, *>>(mapOf(warrior.character.id to false, mage.character.id to true), upserted.associate { it["id"] to it["playing"] })
    }

    @Test
    fun `a save writes exactly the columns of the migrations`() {
        RosterSchema.save(scope, account, Roster(account, listOf(slot("warrior", stash()))), null)
        val migration = File("src/main/resources/database/migrations").listFiles().orEmpty().sorted().joinToString("\n") { it.readText() }
        val created = Regex("^\\s+([a-z_]+)\\s+[{A-Z]", RegexOption.MULTILINE).findAll(migration).map { it.groupValues[1] }
        val added = Regex("ADD COLUMN ([a-z_]+)").findAll(migration).map { it.groupValues[1] }
        assertEquals((created + added).toSet(), upserted.single().keys)
    }
}
