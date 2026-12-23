package com.weatherglyph.toy

import com.weatherglyph.toy.core.TempUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PictureSettingTest {
    private val app = RuntimeEnvironment.getApplication()

    @Test
    fun `the picture is on until turned off, and the choice is kept`() {
        assertTrue(ToyStore(app).load().picture)
        ToyStore(app).save(ToyStore(app).load().copy(picture = false))
        assertEquals(false, ToyStore(app).load().picture)
    }

    /** Release builds drop the test tools' choices, but not the user's. */
    @Test
    fun `release builds keep the choice too`() {
        ToyStore(app).save(DebugChoice(unit = TempUnit.FAHRENHEIT, picture = false, live = false))
        assertEquals(DebugChoice(unit = TempUnit.FAHRENHEIT, picture = false), ToyStore(app, debug = false).load())
    }
}
