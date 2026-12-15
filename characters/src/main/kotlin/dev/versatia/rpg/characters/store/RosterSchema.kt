package dev.versatia.rpg.characters.store

import dev.versatia.database.Row
import dev.versatia.database.SqlScope
import dev.versatia.database.store.StoreSchema
import dev.versatia.rpg.characters.Character
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds

/**
 * The characters of an account as one value: all rows of `characters` with that account, read at once, so the
 * player's characters are there before they join; the row marked `playing` is the character they play. A save writes
 * the characters that changed, those whose mark changed included, and deletes the ones that are gone. See
 * database/migrations.
 */
internal object RosterSchema : StoreSchema<UUID, Roster> {
    private const val TABLE = "characters"

    override val name = TABLE

    override fun load(sql: SqlScope, key: UUID): Roster? {
        val rows = sql.sql("SELECT * FROM {prefix}characters WHERE account = :account", "account" to key).list { slotOf(it) to it.boolean("playing") }
        if (rows.isEmpty()) return null
        return Roster(key, rows.map { it.first }, rows.firstOrNull { it.second }?.first?.character?.id)
    }

    override fun create(key: UUID) = Roster(key, emptyList())

    override fun save(sql: SqlScope, key: UUID, value: Roster, previous: Roster?) {
        val before = previous?.slots.orEmpty().associateBy { it.character.id }
        val marked = setOfNotNull(previous?.active, value.active).takeIf { previous?.active != value.active }.orEmpty()
        value.slots.filter { before[it.character.id] != it || it.character.id in marked }
            .forEach { sql.upsert(TABLE, columnsOf(it, playing = it.character.id == value.active), "id") }
        val kept = value.slots.mapTo(HashSet()) { it.character.id }
        before.keys.filter { it !in kept }.forEach { sql.sql("DELETE FROM {prefix}characters WHERE id = :id", "id" to it).update() }
    }

    override fun delete(sql: SqlScope, key: UUID) {
        sql.sql("DELETE FROM {prefix}characters WHERE account = :account", "account" to key).update()
    }

    private fun slotOf(row: Row): Slot {
        val character = Character(
            id = row.uuid("id"),
            account = row.uuid("account"),
            slot = row.int("slot"),
            classId = row.stringOrNull("class_id"),
            createdAt = row.instant("created_at"),
            lastPlayed = row.instantOrNull("last_played"),
            playTime = row.long("play_time").milliseconds,
        )
        val location = row.stringOrNull("location") ?: return Slot(character, null)
        return Slot(character, Stash(
            location = location,
            respawn = row.stringOrNull("respawn"),
            inventory = row.bytes("inventory"),
            enderChest = row.bytes("ender_chest"),
            health = row.double("health"),
            food = row.int("food"),
            saturation = row.double("saturation").toFloat(),
            exhaustion = row.double("exhaustion").toFloat(),
            experienceLevel = row.int("experience_level"),
            experienceProgress = row.double("experience_progress").toFloat(),
            totalExperience = row.int("total_experience"),
            effects = row.string("effects"),
        ))
    }

    private fun columnsOf(slot: Slot, playing: Boolean): Map<String, Any?> {
        val character = slot.character
        val stash = slot.stash
        return mapOf(
            "id" to character.id,
            "account" to character.account,
            "slot" to character.slot,
            "class_id" to character.classId,
            "created_at" to character.createdAt,
            "last_played" to character.lastPlayed,
            "play_time" to character.playTime.inWholeMilliseconds,
            "location" to stash?.location,
            "respawn" to stash?.respawn,
            "inventory" to stash?.inventory,
            "ender_chest" to stash?.enderChest,
            "health" to stash?.health,
            "food" to stash?.food,
            "saturation" to stash?.saturation?.toDouble(),
            "exhaustion" to stash?.exhaustion?.toDouble(),
            "experience_level" to stash?.experienceLevel,
            "experience_progress" to stash?.experienceProgress?.toDouble(),
            "total_experience" to stash?.totalExperience,
            "effects" to stash?.effects,
            "playing" to playing,
        )
    }
}
