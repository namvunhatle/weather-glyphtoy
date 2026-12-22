package com.weatherglyph.toy

import android.annotation.SuppressLint
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.net.ConnectivityManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import com.weatherglyph.toy.core.MINUTE_MS
import com.weatherglyph.toy.core.Refresher
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/** One per process, so that the toy, the background job and the app never update at the same time. */
class LiveWeather internal constructor(
    private val context: Context,
    private val worker: Executor = Executors.newSingleThreadExecutor(),
    now: () -> Long = System::currentTimeMillis,
) {
    val store = LiveStore(context)

    /** Whether the app is on screen. Without "all the time", Android only shares the location then. */
    @Volatile
    var appOpen = false

    /** Also false while Doze keeps this app off the network. */
    val connected get() = context.getSystemService(ConnectivityManager::class.java).activeNetwork != null

    private val pending = AtomicInteger()
    private val watchers = CopyOnWriteArraySet<() -> Unit>()

    /** Whether an update is waiting or running, whoever asked for it. */
    val updating get() = pending.get() > 0

    /** [onDone] runs on the main thread after each update. */
    fun watchUpdates(onDone: () -> Unit) {
        watchers += onDone
    }

    fun unwatchUpdates(onDone: () -> Unit) {
        watchers -= onDone
    }

    private val refresher = Refresher(
        now = now,
        locator = ChosenLocator(store, phoneLocator(context) { appOpen }, now),
        service = OpenMeteo { connected },
        store = store,
    )
    private val main = Handler(Looper.getMainLooper())

    fun refreshIfDue() {
        // Checked again in turn, as the update before this one may have been enough.
        if (refresher.isDue()) awake { if (refresher.isDue()) refreshNow() }
    }

    /** Updates even if the reading is recent. [done] runs on the worker thread. */
    fun refresh(done: () -> Unit = {}) = awake {
        try {
            refreshNow()
        } finally {
            done()
        }
    }

    /**
     * For the background job. When it comes a little early, the [repeating] one leaves the update to a
     * single run at the right time, instead of to its own next run up to 40 minutes later.
     */
    fun refreshFromJob(repeating: Boolean, done: () -> Unit) {
        val wait = refresher.dueIn()
        if (wait == 0L) {
            return awake {
                try {
                    if (refresher.isDue()) refreshNow()
                } finally {
                    done()
                }
            }
        }
        if (repeating) {
            context.getSystemService(JobScheduler::class.java)
                .schedule(job(ONCE_JOB_ID).setMinimumLatency(wait).build())
        }
        done()
    }

    private fun refreshNow() {
        val problem = try {
            refresher.refresh()
        } finally {
            store.endUpdate()
        }
        // Only the kind of problem: coordinates must never reach the log.
        if (BuildConfig.DEBUG) Log.d(TAG, "update: ${problem ?: "done"}")
    }

    /**
     * Runs [work] on the worker thread and keeps the phone awake from this call on. An always-on tick wakes
     * it only for a moment, which is too short for a request and could even end before the worker starts.
     */
    private fun awake(work: () -> Unit) {
        val lock = context.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WeatherGlyph:update")
        // The limit is only for when all else fails: two updates in a row, each at its slowest.
        lock.acquire(3 * MINUTE_MS)
        pending.incrementAndGet()
        fun release() {
            pending.decrementAndGet()
            if (lock.isHeld) lock.release()
            watchers.forEach { it() }
        }
        try {
            worker.execute {
                try {
                    work()
                } finally {
                    // The toy redraws on the main thread. What was saved is already in line there, so this
                    // comes after the redraw.
                    main.post(::release)
                }
            }
        } catch (e: RuntimeException) {
            release()
            throw e
        }
    }

    private fun job(id: Int) = JobInfo.Builder(id, ComponentName(context, RefreshJob::class.java))
        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)

    /** Starts or stops the background updates. Safe to call often: a job already waiting is left alone. */
    fun setBackgroundUpdates(on: Boolean) {
        val jobs = context.getSystemService(JobScheduler::class.java)
        if (!on) {
            jobs.cancel(JOB_ID)
            jobs.cancel(ONCE_JOB_ID)
        } else if (jobs.getPendingJob(JOB_ID) == null) {
            jobs.schedule(
                job(JOB_ID).setPeriodic(Refresher.DUE_MS, 10 * MINUTE_MS).setPersisted(true).build(),
            )
        }
    }

    companion object {
        private const val TAG = "WeatherToy"
        internal const val JOB_ID = 1
        internal const val ONCE_JOB_ID = 2

        @SuppressLint("StaticFieldLeak") // Only ever the application context, see get().
        @Volatile
        private var instance: LiveWeather? = null

        fun get(context: Context): LiveWeather = instance ?: synchronized(this) {
            instance ?: LiveWeather(context.applicationContext).also { instance = it }
        }
    }
}

/** Runs about every 30 minutes while there is a network. A failed update waits for the next run. */
class RefreshJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        LiveWeather.get(this).refreshFromJob(params.jobId == LiveWeather.JOB_ID) { jobFinished(params, false) }
        return true
    }

    override fun onStopJob(params: JobParameters) = false
}
