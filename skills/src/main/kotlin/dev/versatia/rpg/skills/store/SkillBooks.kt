package dev.versatia.rpg.skills.store

import dev.versatia.database.Database
import dev.versatia.database.store.PlayerStore
import dev.versatia.di.LocalBean
import dev.versatia.rpg.skills.characters.CharactersLink
import dev.versatia.rpg.skills.characters.NoCharacters
import java.util.UUID
import org.bukkit.entity.Player

/** The skills of every player, loaded before they join and saved when they quit, by autosave and when the plugin stops. */
@LocalBean
internal class SkillBooks(database: Database) : PlayerStore<SkillBook> by database.playerStore(SkillBookSchema)

/**
 * The skills each player online uses now: those of the character they play with VersatiaRpg-Characters, else their
 * own; none while they play no character.
 */
@LocalBean
internal class SkillSets(private val books: SkillBooks, private val characters: CharactersLink = NoCharacters) {
    /** Whose skills [player] uses now: the character they play, or themselves without Characters; null while they play none. */
    fun ownerOf(player: Player): UUID? = characters.ownerOf(player)

    /** The skills [player] uses now, null while they play no character, and for a player the store never loaded, such as an NPC. */
    fun of(player: Player) = ownerOf(player)?.let { owner -> books[player.uniqueId]?.get(owner) }

    /** Changes the skills of [owner], whose skills [player] uses, returning the new set. */
    fun update(player: Player, owner: UUID, change: (SkillSet) -> SkillSet) = books.update(player) { it.with(owner, change(it[owner])) }[owner]

    /** Forgets the skills of [owner], a character of [account] that was deleted, whether its player is online or not. */
    fun forget(account: UUID, owner: UUID) = books.transaction(account) { update(account) { it.without(owner) } }
}
