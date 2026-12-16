package dev.versatia.rpg.items

import dev.versatia.messages.Message
import dev.versatia.messages.Messages
import dev.versatia.text.Argument
import dev.versatia.text.Text
import java.lang.reflect.Proxy
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer

/** Messages holding plain texts. */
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

/** The text a player reads of [component]. */
internal fun plain(component: Component) = PlainTextComponentSerializer.plainText().serialize(component)

/** A Text that fills in the arguments and leaves the tags as they are written, so that a test reads the styles of a line. */
internal val fakeText = Proxy.newProxyInstance(Text::class.java.classLoader, arrayOf(Text::class.java)) { _, method, arguments ->
    check(method.name == "parse") { "unexpected Text.${method.name}" }
    @Suppress("UNCHECKED_CAST")
    val values = arguments[1] as Array<out Argument>
    Component.text(values.fold(arguments[0] as String) { text, it -> text.replace("{${it.name}}", (it.value as? Component)?.let(::plain) ?: it.value.toString()) })
} as Text
