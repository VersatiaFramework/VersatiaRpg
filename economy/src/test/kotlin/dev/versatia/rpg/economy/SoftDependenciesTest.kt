package dev.versatia.rpg.economy

import dev.versatia.ConditionalOnPlugin
import dev.versatia.VersatiaInternalApi
import dev.versatia.engine.descriptor.MemberTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Economy with and without its soft dependencies, as the generated descriptor tells VersatiaCore: every element of a
 * class naming another plugin's classes carries that plugin's `@ConditionalOnPlugin`, so VersatiaCore skips it, and never
 * loads the class, on a server without the plugin.
 */
@OptIn(VersatiaInternalApi::class)
class SoftDependenciesTest {
    private fun conditionsOf(simpleName: String): Set<String> {
        val elements = VersatiaDescriptor.elements.filter { it.target.className.substringAfterLast('.') == simpleName }
        assertTrue(elements.isNotEmpty(), "$simpleName is not in the descriptor")
        return elements.flatMap { element ->
            val annotations = element.target.annotations + (element.target as? MemberTarget)?.classAnnotations.orEmpty()
            annotations.filter { it.annotationClass == ConditionalOnPlugin::class.java.name }.flatMap { it.arguments["value"] as List<*> }.map { it.toString() }
        }.toSet()
    }

    @Test
    fun `money in dialogues exists only with VersatiaNpcs`() {
        for (name in listOf("GiveMoneyAction", "TakeMoneyAction", "HasMoneyCondition")) assertEquals(setOf("VersatiaNpcs"), conditionsOf(name), name)
        assertEquals(emptySet(), conditionsOf("EconomyImpl"))
    }
}
