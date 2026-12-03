package dev.versatia.rpg.quests

import dev.versatia.ConditionalOnPlugin
import dev.versatia.VersatiaInternalApi
import dev.versatia.engine.descriptor.MemberTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Quests with and without its soft dependencies, as the generated descriptor tells VersatiaCore: every element of a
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
    fun `characters own quests only with VersatiaRpg-Characters`() {
        for (name in listOf("CharactersBridge", "CharacterWatch")) assertEquals(setOf("VersatiaRpg-Characters"), conditionsOf(name), name)
        assertEquals(emptySet(), conditionsOf("QuestsImpl"))
    }

    @Test
    fun `conditions and completions on other plugins exist only with them`() {
        assertEquals(setOf("VersatiaRpg-Items"), conditionsOf("ItemsBridge"))
        assertEquals(setOf("VersatiaRegions"), conditionsOf("RegionCondition"))
        assertEquals(setOf("Citizens"), conditionsOf("NpcCompletion"))
        for (name in listOf("QuestAction", "QuestCondition")) assertEquals(setOf("VersatiaNpcs"), conditionsOf(name), name)
        assertEquals(setOf("Citizens"), conditionsOf("MarkerTask"))
        for (name in listOf("QuestJournal", "JournalSlot")) assertEquals(emptySet(), conditionsOf(name), name)
        for (name in listOf("ItemCondition", "KillCounter", "ObjectiveTask", "ConditionRegistry")) assertEquals(emptySet(), conditionsOf(name), name)
    }

    @Test
    fun `the commands exist only with CommandAPI`() {
        for (name in listOf("QuestsCommand", "JournalCommand")) assertEquals(setOf("CommandAPI"), conditionsOf(name), name)
    }
}
