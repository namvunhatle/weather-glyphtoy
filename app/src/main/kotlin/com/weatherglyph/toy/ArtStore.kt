package com.weatherglyph.toy

import android.content.res.AssetManager
import com.weatherglyph.toy.core.Art
import com.weatherglyph.toy.core.Condition
import com.weatherglyph.toy.core.artName

/** The pictures bundled from local-art/. A build without that folder has none, and the toy draws its own. */
class ArtStore(private val assets: AssetManager) {
    private val loaded = HashMap<Condition, Art?>()

    /** Null for a missing or damaged file. Read once: the toy asks on every frame. */
    operator fun get(condition: Condition): Art? {
        if (condition !in loaded) loaded[condition] = load(condition)
        return loaded[condition]
    }

    private fun load(condition: Condition) =
        runCatching { assets.open("art/${condition.artName}.gwf").use { Art.parse(it.readBytes()) } }.getOrNull()
}
