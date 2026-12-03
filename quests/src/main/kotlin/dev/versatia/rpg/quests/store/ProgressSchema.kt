package dev.versatia.rpg.quests.store

import dev.versatia.database.SqlScope
import dev.versatia.database.store.StoreSchema
import dev.versatia.rpg.quests.QuestRun
import dev.versatia.rpg.quests.QuestStatus
import java.util.UUID

/**
 * The quests of an account as one value: all its rows of `quest_progress`, read at once, so a player's quests are there
 * before they join. A save writes the rows that changed and deletes the ones that are gone. See database/migrations.
 */
internal object ProgressSchema : StoreSchema<UUID, Progress> {
    private const val TABLE = "quest_progress"

    override val name = TABLE

    override fun load(sql: SqlScope, key: UUID): Progress? {
        val runs = sql.sql("SELECT owner, quest, objective, status, started_at, changed_at, counts FROM {prefix}$TABLE WHERE account = :account", "account" to key)
            .list {
                QuestKey(it.uuid("owner"), it.string("quest")) to
                    QuestRun(
                        it.string("objective"), QuestStatus.valueOf(it.string("status")), it.instant("started_at"), it.instant("changed_at"),
                        countsOf(it.string("counts")),
                    )
            }
        return if (runs.isEmpty()) null else Progress(key, runs.toMap())
    }

    override fun create(key: UUID) = Progress(key)

    override fun save(sql: SqlScope, key: UUID, value: Progress, previous: Progress?) {
        val before = previous?.runs.orEmpty()
        value.runs.filter { (quest, run) -> before[quest] != run }.forEach { (quest, run) ->
            sql.upsert(
                TABLE,
                mapOf(
                    "account" to key, "owner" to quest.owner, "quest" to quest.quest, "objective" to run.objective,
                    "status" to run.status.name, "started_at" to run.startedAt, "changed_at" to run.changedAt, "counts" to textOf(run.counts),
                ),
                "account", "owner", "quest",
            )
        }
        (before.keys - value.runs.keys).forEach { quest ->
            sql.sql(
                "DELETE FROM {prefix}$TABLE WHERE account = :account AND owner = :owner AND quest = :quest",
                "account" to key, "owner" to quest.owner, "quest" to quest.quest,
            ).update()
        }
    }

    /** The counts of a run as a column holds them, `0=3,2=5`; empty without any. */
    fun textOf(counts: Map<Int, Int>) = counts.filterValues { it > 0 }.toSortedMap().entries.joinToString(",") { "${it.key}=${it.value}" }

    fun countsOf(text: String) =
        text.split(',').filter { '=' in it }.associate { it.substringBefore('=').toInt() to it.substringAfter('=').toInt() }

    override fun delete(sql: SqlScope, key: UUID) {
        sql.sql("DELETE FROM {prefix}$TABLE WHERE account = :account", "account" to key).update()
    }
}
