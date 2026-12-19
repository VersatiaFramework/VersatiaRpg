package dev.versatia.rpg.stats

import dev.versatia.ConditionalOnPlugin
import dev.versatia.VersatiaInternalApi
import dev.versatia.engine.descriptor.MemberTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Stats with and without CommandAPI and VersatiaRpg-Characters, as the generated descriptor tells VersatiaCore. */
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
    fun `the command needs CommandAPI, the points need VersatiaRpg-Characters, the rest nothing`() {
        assertEquals(setOf("CommandAPI"), conditionsOf("StatsCommand"))
        for (name in listOf("StatPointsImpl", "StatsIconSlot", "StatsIconListener", "PointsDialog")) {
            assertEquals(setOf("VersatiaRpg-Characters"), conditionsOf(name), name)
        }
        for (name in listOf("StatsImpl", "StatSheets", "StatSettings", "StatNames", "SheetReport", "CharacterPointStore", "PointSettings")) {
            assertEquals(emptySet(), conditionsOf(name), name)
        }
    }
}
