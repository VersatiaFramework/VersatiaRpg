package dev.versatia.rpg.monsters

import dev.versatia.ConditionalOnPlugin
import dev.versatia.VersatiaInternalApi
import dev.versatia.engine.descriptor.MemberTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Monsters with and without their soft dependencies, as the generated descriptor tells VersatiaCore: every element of a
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
    fun `every bridge exists only with its plugin`() {
        assertEquals(setOf("VersatiaRpg-Economy"), conditionsOf("EconomyBridge"))
        assertEquals(setOf("VersatiaRpg-Items"), conditionsOf("ItemsBridge"))
        assertEquals(setOf("VersatiaRegions"), conditionsOf("RegionsBridge"))
        assertEquals(setOf("CommandAPI"), conditionsOf("MonstersCommand"))
    }

    @Test
    fun `the monsters themselves need no other plugin`() {
        for (name in listOf("MonstersImpl", "MonsterBook", "MonsterDeaths", "PackSlots", "PackTask", "MonsterBrain")) assertEquals(emptySet(), conditionsOf(name), name)
    }
}
