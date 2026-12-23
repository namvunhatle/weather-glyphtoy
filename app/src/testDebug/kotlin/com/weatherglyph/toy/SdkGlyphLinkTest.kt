package com.weatherglyph.toy

import com.weatherglyph.toy.core.Device
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The real SDK, which is not connected to any Glyph service here. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SdkGlyphLinkTest {
    @Test
    fun `a frame the SDK refuses counts as not drawn`() {
        val link = SdkGlyphLink(RuntimeEnvironment.getApplication(), Device.PHONE_3)
        assertFalse(link.draw(IntArray(Device.PHONE_3.pixels)))
    }
}
