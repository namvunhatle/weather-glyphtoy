package com.weatherglyph.toy

import android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.SystemClock
import com.weatherglyph.toy.core.Fix
import com.weatherglyph.toy.core.Locator
import com.weatherglyph.toy.core.MINUTE_MS
import com.weatherglyph.toy.core.Place
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** The chosen city, which needs no permission, or else the [phone]'s own location. */
class ChosenLocator(
    private val store: LiveStore,
    private val phone: Locator,
    private val now: () -> Long = System::currentTimeMillis,
) : Locator {
    private var city: City? = null

    // Asked first in every update, so the choice is read once here.
    override val allowed: Boolean
        get() {
            city = store.beginUpdate()
            return city != null || phone.allowed
        }

    override val canLocate get() = city != null || phone.canLocate

    override fun locate() = city?.let { Fix(it.place, now()) } ?: phone.locate()
}

/** What [PhoneLocator] needs from Android. */
interface Positions {
    /** The providers that are switched on. */
    val providers: List<String>
    fun lastKnown(provider: String): Fix?

    /** Asks for a new position and waits for it, up to [timeoutMs]. */
    fun current(provider: String, timeoutMs: Long): Fix?
}

/** Approximate location from Android itself, so it does not need Google Play services. */
class PhoneLocator(
    private val positions: Positions,
    private val mayLocate: () -> Boolean,
    private val mayLocateClosed: () -> Boolean,
    private val appOpen: () -> Boolean,
    private val now: () -> Long = System::currentTimeMillis,
) : Locator {
    override val allowed get() = mayLocate()
    override val canLocate get() = mayLocateClosed() || appOpen()

    override fun locate(): Fix? {
        val providers = positions.providers
        val last = providers.mapNotNull { orNull { positions.lastKnown(it) } }.maxByOrNull { it.at }
        if (last != null && now() - last.at < RECENT_MS) return last
        return TIMEOUTS.filterKeys { it in providers }
            .firstNotNullOfOrNull { (provider, timeout) -> orNull { positions.current(provider, timeout) } }
            ?: last
    }

    private fun orNull(ask: () -> Fix?) = try {
        ask()
    } catch (_: SecurityException) {
        null // The permission was taken away in the meantime.
    }

    companion object {
        /** A place this recent is used as it is, to save battery. */
        const val RECENT_MS = 15 * MINUTE_MS

        /** In the order they are tried. Satellites are last, as they are slow and use the most battery. */
        val TIMEOUTS = linkedMapOf(
            LocationManager.FUSED_PROVIDER to 15_000L,
            LocationManager.NETWORK_PROVIDER to 15_000L,
            LocationManager.GPS_PROVIDER to 30_000L,
        )
    }
}

fun phoneLocator(context: Context, appOpen: () -> Boolean): PhoneLocator {
    fun granted(permission: String) = context.checkSelfPermission(permission) == PERMISSION_GRANTED
    return PhoneLocator(
        AndroidPositions(context.getSystemService(LocationManager::class.java)),
        mayLocate = { granted(ACCESS_COARSE_LOCATION) },
        mayLocateClosed = { granted(ACCESS_BACKGROUND_LOCATION) },
        appOpen = appOpen,
    )
}

@SuppressLint("MissingPermission") // PhoneLocator is only asked when allowed, and handles losing it.
private class AndroidPositions(private val manager: LocationManager) : Positions {
    override val providers: List<String> get() = manager.getProviders(true)

    override fun lastKnown(provider: String) = manager.getLastKnownLocation(provider)?.toFix()

    override fun current(provider: String, timeoutMs: Long): Fix? {
        val result = CompletableFuture<Location?>()
        val cancel = CancellationSignal()
        manager.getCurrentLocation(provider, cancel, Runnable::run) { result.complete(it) }
        return try {
            result.get(timeoutMs, TimeUnit.MILLISECONDS)?.toFix()
        } catch (_: TimeoutException) {
            cancel.cancel()
            null
        }
    }

    // By the time since start-up, as a position's own clock time can be off.
    private fun Location.toFix() = Fix(
        Place.near(latitude, longitude),
        System.currentTimeMillis() - (SystemClock.elapsedRealtime() - elapsedRealtimeMillis),
    )
}
