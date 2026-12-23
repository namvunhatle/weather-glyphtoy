package com.weatherglyph.toy

import android.content.Context
import com.weatherglyph.toy.core.Show
import com.weatherglyph.toy.core.TempUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ShowSettingTest {
    private val app = RuntimeEnvironment.getApplication()
    private val prefs = app.getSharedPreferences("debug", Context.MODE_PRIVATE)

    @Test
    fun `both are shown until something else is chosen, and the choice is kept`() {
        assertEquals(Show.BOTH, ToyStore(app).load().show)
        for (show in Show.entries) {
            ToyStore(app).save(ToyStore(app).load().copy(show = show))
            assertEquals(show, ToyStore(app).load().show)
        }
    }

    /** What 0.5.0 saved for its switch "Weather picture". */
    @Test
    fun `the old switch carries over, in both kinds of build`() {
        for ((picture, show) in listOf(true to Show.BOTH, false to Show.TEMP)) {
            for (debug in listOf(true, false)) {
                prefs.edit().clear().putBoolean("picture", picture).commit()
                assertEquals(show, ToyStore(app, debug).load().show)
                // The next save keeps it under the new name only.
                ToyStore(app, debug).save(ToyStore(app, debug).load())
                assertFalse("picture" in prefs.all)
                assertEquals(show, ToyStore(app, debug).load().show)
            }
        }
    }

    /** Release builds drop the test tools' choices, but not the user's. */
    @Test
    fun `release builds keep the choice too`() {
        ToyStore(app).save(DebugChoice(unit = TempUnit.FAHRENHEIT, show = Show.WEATHER, live = false))
        assertEquals(DebugChoice(unit = TempUnit.FAHRENHEIT, show = Show.WEATHER), ToyStore(app, debug = false).load())
    }
}
