package dev.versatia.rpg.items

import dev.versatia.ConditionalOnPlugin
import dev.versatia.VersatiaInternalApi
import dev.versatia.engine.descriptor.MemberTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Items with and without its soft dependencies, as the generated descriptor tells VersatiaCore. */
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
    fun `only the bridges need other plugins, only the command CommandAPI`() {
        for (name in listOf("StatsBridge", "RequiredStatsWatch")) assertEquals(setOf("VersatiaRpg-Stats"), conditionsOf(name), name)
        for (name in listOf("CharactersBridge", "ClassWatch")) assertEquals(setOf("VersatiaRpg-Characters"), conditionsOf(name), name)
        for (name in listOf("ViewsBridge", "ItemsView")) assertEquals(setOf("VersatiaModule-ItemViews"), conditionsOf(name), name)
        assertEquals(setOf("CommandAPI"), conditionsOf("ItemsCommand"))
        for (name in listOf("DialogueItems", "GiveItemAction", "TakeItemAction", "HasItemCondition")) assertEquals(setOf("VersatiaNpcs"), conditionsOf(name), name)
        assertEquals(setOf("VersatiaTrade"), conditionsOf("TradeLock"))
        for (name in listOf("ItemsImpl", "ItemTypes", "ItemLooks", "ItemUse", "Requirements", "LoreRefresh", "LoreExtensions", "ItemSettings", "LoreSettings", "ItemLocks")) {
            assertEquals(emptySet(), conditionsOf(name), name)
        }
    }
}
