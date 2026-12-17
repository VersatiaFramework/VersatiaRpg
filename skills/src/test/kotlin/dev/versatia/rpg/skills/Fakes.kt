package dev.versatia.rpg.skills

import dev.versatia.database.Database
import dev.versatia.database.store.PlayerStore
import dev.versatia.messages.Message
import dev.versatia.messages.Messages
import dev.versatia.rpg.skills.registry.Icon
import dev.versatia.rpg.skills.registry.RegisteredSkill
import dev.versatia.rpg.skills.registry.SkillLook
import dev.versatia.rpg.skills.store.SkillBook
import dev.versatia.rpg.skills.store.SkillBooks
import dev.versatia.rpg.skills.store.SkillSet
import dev.versatia.rpg.skills.store.SkillSets
import dev.versatia.text.Argument
import dev.versatia.text.Text
import java.lang.reflect.Proxy
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player

/** Messages holding plain texts, rendered as they are written. */
internal class FakeMessages(private val texts: Map<String, String>) : Messages {
    override val keys get() = texts.keys

    override fun contains(key: String) = key in texts

    override fun get(key: String): Message = getOrNull(key) ?: error("no message $key")

    override fun getOrNull(key: String): Message? = texts[key]?.let { FakeMessage(key, it) }
}

private class FakeMessage(override val key: String, override val raw: String) : Message {
    override val file = "messages/test.yml"

    override fun get(): Component = Component.text(raw)

    override fun get(vararg arguments: Argument) = get()

    override fun lines(vararg arguments: Argument) = raw.split('\n').map(Component::text)

    override fun broadcast(vararg arguments: Argument) = Unit
}

/** A skill that counts its uses. */
internal class CountingSkill(override val cooldown: Duration = 5.seconds) : SkillAction {
    var uses = 0
    var holdsWhatItNeeds = true

    override fun equipped(player: Player) = holdsWhatItNeeds

    var hasWhatItCosts = true

    override fun affordable(player: Player) = hasWhatItCosts

    var switchedOn = false

    override fun active(player: Player) = switchedOn

    var offered = true

    override fun available(player: Player) = offered

    var lastsFor: Duration? = null

    override fun lasting(player: Player) = lastsFor

    override fun use(use: SkillUse) {
        uses++
    }
}

/** A registered skill named after its id, with no lore. */
internal fun registeredSkill(
    id: String,
    material: Material = Material.BLAZE_POWDER,
    cooldownModel: NamespacedKey? = null,
    unusableModel: NamespacedKey? = null,
    activeModel: NamespacedKey? = null,
    unaffordableModel: NamespacedKey? = null,
) = RegisteredSkill(
    id,
    "TestPlugin",
    CountingSkill(),
    FakeMessages(mapOf("skill.$id.name" to id.replaceFirstChar(Char::uppercaseChar))),
    Proxy.newProxyInstance(Text::class.java.classLoader, arrayOf(Text::class.java)) { _, method, _ -> error("unexpected Text.${method.name}") } as Text,
    SkillLook(Icon(material, null), cooldownModel, unusableModel = unusableModel, activeModel = activeModel, unaffordableModel = unaffordableModel),
)

/** A Text that knows the style `skillLore` alone, gray and upright as Skills ships it, and renders it as a tag holding its text. */
internal val loreText = Proxy.newProxyInstance(Text::class.java.classLoader, arrayOf(Text::class.java)) { _, method, args ->
    check(method.name == "parse") { "unexpected Text.${method.name}" }
    val inner = (args[0] as String).removePrefix("<skillLore>").removeSuffix("</skillLore>")
    Component.text().append(Component.text(inner, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)).build()
} as Text

/** The skills of players without VersatiaRpg-Characters, each player the owner of their own, held in memory. */
internal class MemorySkills {
    private val books = HashMap<UUID, SkillBook>()

    operator fun set(player: Player, set: SkillSet) {
        books[player.uniqueId] = SkillBook(player.uniqueId).with(player.uniqueId, set)
    }

    operator fun get(player: Player) = books[player.uniqueId]?.get(player.uniqueId)

    @Suppress("UNCHECKED_CAST")
    private val store = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(PlayerStore::class.java)) { _, method, args ->
        val key = when (val first = args?.firstOrNull()) {
            is Player -> first.uniqueId
            is UUID -> first
            else -> error("unexpected PlayerStore.${method.name}")
        }
        when (method.name) {
            "get" -> books[key]
            "update" -> (args[1] as (SkillBook) -> SkillBook)(books[key] ?: SkillBook(key)).also { books[key] = it }
            else -> error("unexpected PlayerStore.${method.name}")
        }
    } as PlayerStore<SkillBook>

    private val database = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(Database::class.java)) { _, method, _ ->
        if (method.name == "playerStore") store else error("unexpected Database.${method.name}")
    } as Database

    val sets = SkillSets(SkillBooks(database))
}
