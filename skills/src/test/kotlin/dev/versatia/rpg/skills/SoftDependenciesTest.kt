package dev.versatia.rpg.skills

import dev.versatia.ConditionalOnPlugin
import dev.versatia.VersatiaInternalApi
import dev.versatia.engine.descriptor.MemberTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Skills with and without its soft dependencies, as the generated descriptor tells VersatiaCore: every element of a
 * class naming another plugin's classes carries that plugin's `@ConditionalOnPlugin`, so VersatiaCore skips it, and
 * never loads the class, on a server without the plugin.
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
    fun `what names VersatiaRpg-Combat exists only with it`() = assertEquals(setOf("VersatiaRpg-Combat"), conditionsOf("CombatBridge"))

    @Test
    fun `what names VersatiaRpg-Characters exists only with it`() {
        for (name in listOf("CharactersBridge", "CharacterWatch")) assertEquals(setOf("VersatiaRpg-Characters"), conditionsOf(name), name)
    }

    @Test
    fun `the rest needs no other plugin`() {
        for (name in listOf("SkillsImpl", "SkillBar", "SkillUses", "Hits", "BarKeys", "BarWatch", "IconGuard", "SkillSets", "SkillBooks")) assertEquals(emptySet(), conditionsOf(name), name)
    }
}
