package dev.versatia.rpg.skills.store

import dev.versatia.database.SqlScope
import dev.versatia.database.Statement
import java.lang.reflect.Proxy
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a save writes, against a scope that records the statements instead of running them. */
class SkillBookSchemaTest {
    private val account = UUID.randomUUID()
    private val warrior = UUID.randomUUID()
    private val mage = UUID.randomUUID()
    private val now = Instant.parse("2026-11-26T10:00:00Z")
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

    private fun set(vararg ids: String) = ids.fold(SkillSet()) { set, id -> set.learn(id, now, 6) }

    @Test
    fun `a first save writes every skill of every owner`() {
        SkillBookSchema.save(scope, account, SkillBook(account).with(warrior, set("strike", "roar")).with(mage, set("bolt")), null)
        assertEquals(setOf(warrior to "strike", warrior to "roar", mage to "bolt"), upserted.map { it["owner"] to it["skill"] }.toSet())
        assertEquals(emptyList(), statements)
    }

    @Test
    fun `only the skills that changed are written, and those forgotten deleted`() {
        val previous = SkillBook(account).with(warrior, set("strike", "roar"))
        val next = previous.with(warrior, previous[warrior].cooled("strike", now.plusSeconds(10)).forget("roar"))
        SkillBookSchema.save(scope, account, next, previous)
        assertEquals(listOf<Any?>("strike"), upserted.map { it["skill"] })
        assertEquals(now.plusSeconds(10), upserted.single()["ready_at"])
        assertEquals(listOf("DELETE FROM {prefix}known WHERE account = :account AND owner = :owner AND skill = :skill"), statements)
    }

    @Test
    fun `the skills of a deleted character are deleted with it`() {
        val previous = SkillBook(account).with(warrior, set("strike")).with(mage, set("bolt"))
        SkillBookSchema.save(scope, account, previous.without(mage), previous)
        assertEquals(emptyList(), upserted)
        assertEquals(1, statements.size)
    }
}
