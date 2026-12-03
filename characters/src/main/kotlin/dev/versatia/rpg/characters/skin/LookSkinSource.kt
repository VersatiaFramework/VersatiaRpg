package dev.versatia.rpg.characters.skin

import dev.versatia.ConditionalOnPlugin
import dev.versatia.Phase
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.npcs.skin.NpcSkinSource
import dev.versatia.npcs.skin.NpcSkins
import dev.versatia.npcs.skin.SkinTexture

/** The looks of the skins folder as the NPC skin source `characters`: each look's skin for a rank is `<look>/<rank>`. */
@ConditionalOnPlugin("VersatiaNpcs")
@LocalBean
internal class LookSkinSource(private val npcSkins: NpcSkins, private val settings: SkinSettings) : NpcSkinSource {
    /** Registers again at every reload, so NPCs wearing a look put on its skin as the skins folder has it now. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun register() = npcSkins.register(NAME, this)

    override fun paths() = settings.catalog.looks.flatMap { (look, skins) -> skins.keys.map { "$look/$it" } }

    override fun texture(path: String): SkinTexture? {
        val (look, rank) = path.split('/').takeIf { it.size == 2 } ?: return null
        return settings.catalog.looks[look]?.get(rank)?.let { SkinTexture(it.value, it.signature) }
    }

    private companion object {
        const val NAME = "characters"
    }
}
