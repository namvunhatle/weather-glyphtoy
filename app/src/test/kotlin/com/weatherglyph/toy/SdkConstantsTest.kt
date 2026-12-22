package com.weatherglyph.toy

import com.nothing.ketchum.GlyphToy
import com.weatherglyph.toy.core.ToySession
import org.junit.Assert.assertEquals
import org.junit.Test

class SdkConstantsTest {
    @Test
    fun coreEventNamesMatchTheSdk() {
        assertEquals(GlyphToy.EVENT_CHANGE, ToySession.EVENT_CHANGE)
        assertEquals(GlyphToy.EVENT_AOD, ToySession.EVENT_AOD)
    }
}
