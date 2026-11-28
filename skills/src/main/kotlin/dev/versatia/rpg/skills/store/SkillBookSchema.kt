package dev.versatia.rpg.skills.store

import dev.versatia.database.Row
import dev.versatia.database.SqlScope
import dev.versatia.database.store.StoreSchema
import java.util.UUID

/**
 * The skills of an account as one value: all rows of `known` with that account, read at once, so a player's skills
 * are there before they join. A save writes the rows that changed and deletes the ones that are gone. See
 * database/migrations.
 */
internal object SkillBookSchema : StoreSchema<UUID, SkillBook> {
    private const val TABLE = "known"

    private val byLearning = compareBy<KnownSkill>({ it.learned }, { it.id })

    override val name = TABLE

    override fun load(sql: SqlScope, key: UUID): SkillBook? {
        val rows = sql.sql("SELECT * FROM {prefix}known WHERE account = :account", "account" to key).list { it.uuid("owner") to knownOf(it) }
        if (rows.isEmpty()) return null
        return SkillBook(key, rows.groupBy({ it.first }, { it.second }).mapValues { (_, skills) -> SkillSet(skills.sortedWith(byLearning)) })
    }

    override fun create(key: UUID) = SkillBook(key)

    override fun save(sql: SqlScope, key: UUID, value: SkillBook, previous: SkillBook?) {
        val before = previous?.let(::rowsOf).orEmpty()
        val after = rowsOf(value)
        after.filter { (row, skill) -> before[row] != skill }.forEach { (row, skill) -> sql.upsert(TABLE, columnsOf(key, row.owner, skill), "account", "owner", "skill") }
        (before.keys - after.keys).forEach { row ->
            sql.sql("DELETE FROM {prefix}known WHERE account = :account AND owner = :owner AND skill = :skill", "account" to key, "owner" to row.owner, "skill" to row.skill).update()
        }
    }

    override fun delete(sql: SqlScope, key: UUID) {
        sql.sql("DELETE FROM {prefix}known WHERE account = :account", "account" to key).update()
    }

    private data class RowKey(val owner: UUID, val skill: String)

    private fun rowsOf(book: SkillBook) = book.sets.flatMap { (owner, set) -> set.skills.map { RowKey(owner, it.id) to it } }.toMap()

    private fun knownOf(row: Row) = KnownSkill(row.string("skill"), row.instant("learned"), row.intOrNull("place"), row.instantOrNull("ready_at"))

    private fun columnsOf(account: UUID, owner: UUID, skill: KnownSkill) = mapOf(
        "account" to account,
        "owner" to owner,
        "skill" to skill.id,
        "learned" to skill.learned,
        "place" to skill.place,
        "ready_at" to skill.readyAt,
    )
}
