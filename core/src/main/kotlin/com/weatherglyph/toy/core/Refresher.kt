package com.weatherglyph.toy.core

import java.io.IOException
import java.math.BigDecimal
import kotlin.math.roundToInt

/** A position that can only exist rounded to 0.1 degree (about 11 km), and that does not print itself. */
class Place private constructor(val latTenths: Int, val lonTenths: Int) {
    val latitude: String get() = BigDecimal.valueOf(latTenths.toLong(), 1).toPlainString()
    val longitude: String get() = BigDecimal.valueOf(lonTenths.toLong(), 1).toPlainString()

    override fun equals(other: Any?) = other is Place && other.latTenths == latTenths && other.lonTenths == lonTenths
    override fun hashCode() = latTenths * 3601 + lonTenths
    override fun toString() = "Place(hidden)"

    companion object {
        fun near(latitude: Double, longitude: Double) =
            Place((latitude * 10).roundToInt(), (longitude * 10).roundToInt())

        fun ofTenths(lat: Int, lon: Int) = Place(lat, lon)
    }
}

/** A place and when the phone was there, in epoch milliseconds. */
data class Fix(val place: Place, val at: Long)

interface Locator {
    /** Whether the user allows approximate location at all. */
    val allowed: Boolean

    /** False when it is only allowed while the app is open, and the app is closed. */
    val canLocate: Boolean

    /** The newest position Android gives, however old, or null. May block for up to a minute. */
    fun locate(): Fix?
}

interface ForecastService {
    /** False only when a request is certain to fail. */
    val connected: Boolean

    /**
     * The answer for [place], checked to be a complete forecast. Blocks. Throws [IOException] when the
     * service cannot be reached and [BadAnswerException] when its answer is of no use.
     */
    fun fetch(place: Place): String
}

/** Carries no details: a message from the network layer could contain the address with the coordinates. */
class BadAnswerException : Exception()

/** Everything that survives a restart. */
interface WeatherStore {
    val reading: Reading?

    /** [oldPlace] as in [Reading.oldPlace]. */
    fun saveReading(answer: String, fetchedAt: Long, oldPlace: Boolean)

    /** The last place the phone was at. */
    var place: Fix?
    var attempts: Attempts
}

/** What stood in the way at the last update. */
enum class Problem {
    NO_PERMISSION,

    /**
     * Location is only allowed while the app is open, and it was closed. If a place was known, there still
     * is a new reading for that one.
     */
    ONLY_WHILE_OPEN,
    NO_LOCATION,
    OFFLINE,
    BAD_ANSWER,

    /** There is a new reading, but for the last known place, as Android gave no location. */
    OLD_PLACE,
}

/** [failures] in a row, the last one started at [lastAt]. */
data class Attempts(val failures: Int = 0, val lastAt: Long = 0, val problem: Problem? = null)

/** Gets a new reading and saves it. Call [refresh] from one thread at a time, off the main thread. */
class Refresher(
    private val now: () -> Long,
    private val locator: Locator,
    private val service: ForecastService,
    private val store: WeatherStore,
) {
    /**
     * How long until the next update should be made, 0 if now: when the reading is [DUE_MS] old, and after
     * a failure not before the waiting time has passed. The toy asks every minute in always-on, so this is
     * what prevents a storm.
     */
    fun dueIn(): Long {
        val now = now()
        val fresh = store.reading?.let { DUE_MS - it.age(now) } ?: 0
        val (failures, lastAt) = store.attempts
        // A last attempt in the future means the clock was changed; do not wait for that.
        val wait = if (lastAt > now) 0 else lastAt + backOff(failures) - now
        return maxOf(0, fresh, wait)
    }

    fun isDue() = dueIn() == 0L

    /** Updates now, even if the reading is recent. Returns what went wrong, if anything. */
    fun refresh(): Problem? {
        val before = store.attempts
        // These cost nothing to check, so they do not count as failures and the toy recovers at once.
        val blocked = when {
            !locator.allowed -> Problem.NO_PERMISSION
            !locator.canLocate && store.place == null -> Problem.ONLY_WHILE_OPEN
            !service.connected -> Problem.OFFLINE
            else -> null
        }
        if (blocked != null) {
            store.attempts = before.copy(problem = blocked)
            return blocked
        }
        // Counted before trying, so that being killed halfway also leads to a wait.
        val attempt = before.copy(failures = before.failures + 1, lastAt = now())
        store.attempts = attempt
        val found = if (locator.canLocate) locator.locate() else null
        val located = found != null && now() - found.at <= CURRENT_MS
        // Asked again, because the app may have been closed while waiting for a position.
        val canLocate = locator.canLocate
        val place = if (located) found else newest(found, store.place)
        val failure = if (place == null) Problem.NO_LOCATION else fetch(place, oldPlace = !located)
        val problem = when {
            failure != null && failure != Problem.NO_LOCATION -> failure
            located -> null
            !canLocate -> Problem.ONLY_WHILE_OPEN
            else -> failure ?: Problem.OLD_PLACE
        }
        store.attempts = if (failure == null) Attempts(problem = problem) else attempt.copy(problem = problem)
        return problem
    }

    private fun newest(found: Fix?, saved: Fix?) =
        if (found == null || saved != null && saved.at >= found.at) saved else found

    /** Null if there is a new reading. */
    private fun fetch(fix: Fix, oldPlace: Boolean): Problem? {
        store.place = fix
        return try {
            store.saveReading(service.fetch(fix.place), now(), oldPlace)
            null
        } catch (_: IOException) {
            Problem.OFFLINE
        } catch (_: BadAnswerException) {
            Problem.BAD_ANSWER
        }
    }

    companion object {
        const val DUE_MS = 30 * MINUTE_MS

        /** A position up to this old still counts as where the phone is. */
        const val CURRENT_MS = 2 * HOUR_MS

        /** 2, 4, 8, 16 and then 30 minutes. */
        fun backOff(failures: Int) =
            if (failures <= 0) 0 else minOf(30, 1 shl failures.coerceAtMost(5)) * MINUTE_MS
    }
}
