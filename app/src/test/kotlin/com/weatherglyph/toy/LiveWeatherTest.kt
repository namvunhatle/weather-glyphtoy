package com.weatherglyph.toy

import android.app.job.JobScheduler
import android.content.SharedPreferences
import android.os.Looper
import com.weatherglyph.toy.core.Attempts
import com.weatherglyph.toy.core.MINUTE_MS
import com.weatherglyph.toy.core.Problem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowPowerManager
import java.util.concurrent.RejectedExecutionException
import kotlin.concurrent.thread

/** Location is not allowed here, so an update ends at once with that problem and without the internet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LiveWeatherTest {
    private val app = RuntimeEnvironment.getApplication()
    private val jobs = app.getSystemService(JobScheduler::class.java)
    private val now = 1_800_000_000_000L
    private val waiting = mutableListOf<Runnable>()
    private val live = LiveWeather(app, { waiting += it }) { now }

    private val awake get() = ShadowPowerManager.getLatestWakeLock()?.isHeld == true

    /** Does the waiting work on another thread, as the app does. */
    private fun work() {
        waiting.toList().also { waiting.clear() }.forEach { thread(block = it::run).join() }
    }

    private fun readingOfAge(minutes: Int) =
        live.store.saveReading(ChosenPlaceTest.SAMPLE, now - minutes * MINUTE_MS, false)

    @Test
    fun `the phone is kept awake from the call until the toy has redrawn`() {
        val redraws = mutableListOf<Boolean>()
        val toy = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> redraws += awake }
        live.store.watch(toy)
        live.refreshIfDue()
        assertTrue("before the worker has started", awake)
        work()
        assertTrue("the toy has not redrawn yet", awake)
        assertTrue(redraws.isEmpty())
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(redraws.isNotEmpty() && redraws.all { it })
        assertFalse(awake)
        live.store.unwatch(toy)
    }

    @Test
    fun `the lock is released when the work or its start fails`() {
        live.refresh { error("done failed") }
        val task = waiting.single()
        thread { runCatching { task.run() } }.join()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(awake)

        val full = LiveWeather(app, { throw RejectedExecutionException() }) { now }
        assertThrows(RejectedExecutionException::class.java) { full.refresh() }
        assertFalse(awake)
    }

    @Test
    fun `8 it is updating until the last of two updates is done`() {
        var told = 0
        live.watchUpdates { told++ }
        live.refresh()
        live.refresh()
        assertTrue(live.updating)
        val (first, second) = waiting.toList().also { waiting.clear() }
        thread(block = first::run).join()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(live.updating)
        thread(block = second::run).join()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(live.updating)
        assertEquals(2, told)
    }

    @Test
    fun `nothing is locked when no update is due`() {
        readingOfAge(5)
        live.refreshIfDue()
        assertNull(ShadowPowerManager.getLatestWakeLock())
        assertTrue(waiting.isEmpty())
    }

    @Test
    fun `the job updates a reading that is due`() {
        readingOfAge(30)
        var done = 0
        live.refreshFromJob(repeating = true) { done++ }
        assertEquals("the job lasts as long as the work", 0, done)
        work()
        assertEquals(1, done)
        assertEquals(Problem.NO_PERMISSION, live.store.attempts.problem)
        assertTrue(jobs.allPendingJobs.isEmpty())
    }

    @Test
    fun `a job that comes a few minutes early leaves one run for the right time`() {
        readingOfAge(26)
        var done = 0
        live.refreshFromJob(repeating = true) { done++ }
        assertTrue(waiting.isEmpty())
        assertEquals(1, done)
        assertEquals(4 * MINUTE_MS, jobs.getPendingJob(LiveWeather.ONCE_JOB_ID)!!.minLatencyMillis)
    }

    @Test
    fun `the job waits out a failure`() {
        live.store.attempts = Attempts(failures = 3, lastAt = now - 5 * MINUTE_MS, Problem.OFFLINE)
        live.refreshFromJob(repeating = true) {}
        assertTrue(waiting.isEmpty())
        assertEquals(3 * MINUTE_MS, jobs.getPendingJob(LiveWeather.ONCE_JOB_ID)!!.minLatencyMillis)
    }

    @Test
    fun `the single run never schedules itself again`() {
        readingOfAge(1)
        live.refreshFromJob(repeating = false) {}
        assertTrue(jobs.allPendingJobs.isEmpty())
    }

    @Test
    fun `turning background updates off cancels both jobs`() {
        live.setBackgroundUpdates(true)
        readingOfAge(26)
        live.refreshFromJob(repeating = true) {}
        assertEquals(2, jobs.allPendingJobs.size)
        live.setBackgroundUpdates(false)
        assertTrue(jobs.allPendingJobs.isEmpty())
    }
}
