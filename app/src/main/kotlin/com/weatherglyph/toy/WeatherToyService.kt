package com.weatherglyph.toy

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import com.nothing.ketchum.GlyphToy
import com.weatherglyph.toy.core.Scheduler
import com.weatherglyph.toy.core.ToyController
import com.weatherglyph.toy.core.ToySession

/**
 * The Glyph Toy. The system binds it when selected and unbinds it when another toy takes over.
 * This class only connects Android to [ToySession], which holds the logic and its tests.
 */
class WeatherToyService : Service() {
    private val handler = Handler(Looper.getMainLooper(), ::onToyMessage)
    private val messenger = Messenger(handler)

    // A second handler, so cancelling frames never drops a queued button event.
    private val frames = Handler(Looper.getMainLooper())

    private val store by lazy { ToyStore(this) }
    private val live by lazy { LiveWeather.get(this) }
    private val art by lazy { ArtStore(assets) }
    private val device by lazy { thisDevice() }

    private val session by lazy {
        ToySession(
            link = SdkGlyphLink(this, device),
            newController = { draw -> newController(draw) },
            watchData = ::watchData,
            log = { Log.w(TAG, it) },
            refresh = { if (store.load().live) live.refreshIfDue() },
            device = device,
        )
    }

    override fun onBind(intent: Intent?): IBinder {
        logIntent("onBind", intent)
        live.setBackgroundUpdates(store.load().live)
        session.bind()
        return messenger.binder
    }

    override fun onRebind(intent: Intent?) {
        logIntent("onRebind", intent)
        session.bind()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        logIntent("onUnbind", intent)
        session.unbind()
        // True, so that a returning Intent reaches onRebind and is counted again.
        return true
    }

    override fun onDestroy() {
        debugLog { "onDestroy" }
        session.destroy()
        super.onDestroy()
    }

    private fun onToyMessage(message: Message): Boolean {
        val event = message.data.getString(GlyphToy.MSG_GLYPH_TOY_DATA)
        debugLog { "message what=${message.what} event=$event" }
        if (message.what != GlyphToy.MSG_GLYPH_TOY) return false
        session.onEvent(event)
        return true
    }

    private fun watchData(onChange: () -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange() }
        store.watch(listener)
        live.store.watch(listener)
        // A frame held for long must still dim and move on to the next hours. This arrives every minute
        // while the phone is awake and never wakes it.
        val clock = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = onChange()
        }
        val ticks = IntentFilter(Intent.ACTION_TIME_TICK).apply { addAction(Intent.ACTION_TIME_CHANGED) }
        registerReceiver(clock, ticks, RECEIVER_NOT_EXPORTED)
        // The returned function holds the listener, which SharedPreferences only holds weakly.
        return {
            store.unwatch(listener)
            live.store.unwatch(listener)
            unregisterReceiver(clock)
        }
    }

    private fun newController(draw: (IntArray) -> Unit) = ToyController(
        scheduler = object : Scheduler {
            override fun now() = SystemClock.uptimeMillis()
            override fun post(delayMs: Long, action: () -> Unit) {
                frames.postDelayed(action, delayMs)
            }
            override fun cancel() = frames.removeCallbacksAndMessages(null)
        },
        weather = { store.load().weather(live.store.reading, System.currentTimeMillis()) },
        animationsEnabled = {
            Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
        },
        draw = draw,
        maxLed = { store.load().maxLed },
        brightnessTest = { store.load().brightnessTest },
        art = { art[it] },
        picture = { store.load().picture },
        device = device,
    )

    // To see on a phone how selection and always-on reach the toy.
    private fun logIntent(call: String, intent: Intent?) = debugLog {
        val extras = intent?.extras
        @Suppress("DEPRECATION")
        val values = extras?.keySet()?.joinToString { "$it=${extras.get(it)}" }
        "$call $intent extras={${values.orEmpty()}}"
    }

    private inline fun debugLog(message: () -> String) {
        if (BuildConfig.DEBUG) Log.d(TAG, message())
    }

    private companion object {
        const val TAG = "WeatherToy"
    }
}
