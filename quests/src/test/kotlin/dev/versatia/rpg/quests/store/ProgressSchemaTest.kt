package dev.versatia.rpg.quests.store

import dev.versatia.database.SqlScope
import dev.versatia.database.Statement
import dev.versatia.rpg.quests.QuestRun
import dev.versatia.rpg.quests.QuestStatus
import java.lang.reflect.Proxy
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The quests of an account in memory, and what a save writes, against a scope that records the statements instead of running them. */
class ProgressSchemaTest {
    private val account = UUID.randomUUID()
    private val character = UUID.randomUUID()
    private val landfall = QuestKey(account, "landfall")
    private val sword = QuestKey(character, "town/sword")
    private val time = Instant.parse("2026-12-03T10:00:00Z")
    private val active = QuestRun("start", QuestStatus.ACTIVE, time, time)
    private val statements = mutableListOf<String>()
    private val upserted = mutableListOf<Pair<String, Map<*, *>>>()

    private val scope = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(SqlScope::class.java)) { _, method, args ->
        when (method.name) {
            "upsert" -> 1.also { upserted += args[0] as String to args[1] as Map<*, *> }
            "sql" -> statement(args[0] as String)
            else -> error("unexpected ${method.name}")
        }
    } as SqlScope

    private fun statement(sql: String) = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(Statement::class.java)) { _, method, _ ->
        if (method.name == "update") 1.also { statements += sql } else error("unexpected ${method.name}")
    } as Statement

    @Test
    fun `runs are kept per owner and quest`() {
        val progress = Progress(account).with(landfall, active).with(sword, active.copy(objective = "camp"))
        assertEquals(mapOf("landfall" to active), progress.of(account))
        assertEquals(setOf(landfall), progress.without(character).runs.keys)
        assertEquals(setOf(sword), progress.without(landfall).runs.keys)
    }

    @Test
    fun `counts are written in a word and read back, those at 0 left out`() {
        assertEquals("0=3,2=5", ProgressSchema.textOf(mapOf(2 to 5, 0 to 3, 1 to 0)))
        assertEquals(mapOf(0 to 3, 2 to 5), ProgressSchema.countsOf("0=3,2=5"))
        assertEquals(emptyMap(), ProgressSchema.countsOf(""))
    }

    @Test
    fun `a first save writes every run`() {
        ProgressSchema.save(scope, account, Progress(account).with(landfall, active), null)
        assertEquals(listOf("quest_progress"), upserted.map { it.first })
        assertEquals("ACTIVE", upserted[0].second["status"])
        assertEquals("start", upserted[0].second["objective"])
        assertEquals(emptyList(), statements)
    }

    @Test
    fun `only what changed is written, and what is gone deleted`() {
        val previous = Progress(account).with(landfall, active).with(sword, active)
        ProgressSchema.save(scope, account, previous.without(sword).with(landfall, active.copy(objective = "camp")), previous)
        assertEquals(listOf<Any?>("camp"), upserted.map { it.second["objective"] })
        assertEquals(1, statements.size)
        assertTrue(statements[0].startsWith("DELETE FROM {prefix}quest_progress"))
    }
}
