package dev.versatia.rpg.shops

import dev.versatia.ConditionalOnPlugin
import dev.versatia.VersatiaInternalApi
import dev.versatia.engine.descriptor.MemberTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Shops with and without CommandAPI and MaRPG-Quests, as the generated descriptor tells VersatiaCore. */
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
    fun `the command needs CommandAPI, the hook MaRPG-Quests, the items bridge and lore part VersatiaRpg-Items, the rest nothing`() {
        assertEquals(setOf("CommandAPI"), conditionsOf("ShopCommand"))
        assertEquals(setOf("MaRPG-Quests"), conditionsOf("ShopHooks"))
        assertEquals(setOf("VersatiaRpg-Items"), conditionsOf("ItemsBridge"))
        assertEquals(setOf("VersatiaRpg-Items"), conditionsOf("ShopLorePart"))
        for (name in listOf("Shops", "ShopService", "ShopWindows", "ShopSettings", "ShopCatalog", "Archetypes", "Purchases", "PurchaseLifecycle", "ShopLore")) {
            assertEquals(emptySet(), conditionsOf(name), name)
        }
    }
}
