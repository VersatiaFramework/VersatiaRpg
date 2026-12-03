package dev.versatia.rpg.quests

import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.text.Text
import dev.versatia.util.config.ConfigurationValueException
import java.util.logging.Logger
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.server.ServerLoadEvent

/**
 * The quests of the quests folder, read once the server has started, when every plugin has added its server tags,
 * again at every reload, which a mistake fails, and whenever a file changed before a quest is used ([refresh]); a
 * failed read keeps the quests read before, and at the server's start leaves none. Their texts may use the argument
 * `player` and the server's tags. Server thread only.
 */
@LocalBean
internal class QuestBook(plugin: QuestsPlugin, private val text: Text, private val logger: Logger) : Listener {
    private val folder = plugin.dataFolder.resolve(QuestFiles.FOLDER)
    private var quests = emptyMap<String, Quest>()
    private var started = false
    private var stamp = emptyList<QuestFiles.Stamp>()
    private var checked = 0L

    /** Why the files failed the last time they were read, while they still do. */
    var failure: String? = null
        private set

    /** The kinds of conditions objectives may name. */
    var kinds = emptyMap<String, ConditionKind>()

    val ids get() = quests.keys

    operator fun get(id: String) = quests[id]

    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun reload() {
        if (started) readOrFail()
    }

    @EventHandler
    fun onServerLoad(event: ServerLoadEvent) = readFirst()

    /** Reads the quests unless they were read since the server started: dialogues, read at that time too, check what they name. */
    fun readFirst() {
        if (started) return
        started = true
        readAgain()
    }

    /** Reads the quests again once the server has started; a mistake is logged. */
    fun readAgain() {
        if (!started) return
        try {
            readOrFail()
        } catch (e: ConfigurationValueException) {
            logger.severe(e.message)
        }
    }

    /** Reads the quests again when a file of the folder changed since they were read, checking at most once a second. */
    fun refresh() {
        val now = System.currentTimeMillis()
        if (!started || now - checked < REFRESH_MS) return
        checked = now
        if (QuestFiles.stamp(folder) == stamp) return
        try {
            readOrFail()
            logger.info("Read the quests again, as their files changed")
        } catch (e: ConfigurationValueException) {
            logger.severe(e.message)
        }
    }

    private fun readOrFail() = try {
        // A file that fails is read again once it changes, not at every use
        stamp = QuestFiles.stamp(folder)
        quests = QuestFiles.read(folder, QuestReader(kinds, ::checkText))
        failure = null
    } catch (e: ConfigurationValueException) {
        failure = e.message
        throw e
    }

    private fun checkText(input: String) {
        val unknown = text.argumentNames(input) - ARGUMENTS
        require(unknown.isEmpty()) { "{${unknown.first()}} is no argument of a quest; the arguments are: ${ARGUMENTS.joinToString()}" }
        text.check(input)
    }

    companion object {
        val ARGUMENTS = listOf("player")
        const val REFRESH_MS = 1000L
    }
}
