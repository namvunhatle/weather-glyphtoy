package com.weatherglyph.toy

import com.weatherglyph.toy.core.Condition
import com.weatherglyph.toy.core.artName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** Holds with and without local-art/: a picture loads exactly when its file is there to be bundled. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ArtStoreTest {
    @Test
    fun bundlesExactlyTheFilesInLocalArt() {
        val store = ArtStore(RuntimeEnvironment.getApplication().assets)
        for (condition in Condition.entries) {
            val there = File("../local-art/${condition.artName}.gwf").exists()
            assertEquals("$condition", there, store[condition] != null)
            if (there) assertNotNull(store[condition])
        }
    }
}
