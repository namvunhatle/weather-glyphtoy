package com.weatherglyph.toy

import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.nothing.ketchum.GlyphMatrixManager
import com.weatherglyph.toy.core.DetachableCallback
import com.weatherglyph.toy.core.Device
import com.weatherglyph.toy.core.GlyphLink

private const val TAG = "WeatherToy"

class SdkGlyphLink(context: Context, private val device: Device) : GlyphLink {
    private val manager = GlyphMatrixManager.getInstance(context.applicationContext)

    override fun open(callback: DetachableCallback) {
        manager.init(SdkCallback(callback))
    }

    override fun register() = manager.register(device.sdkName)

    // The SDK itself only logs a failed call to Nothing's service, so that cannot be seen here.
    override fun draw(frame: IntArray) =
        runCatching { manager.setMatrixFrame(frame) }.onFailure { Log.w(TAG, "Could not draw", it) }.isSuccess

    // No turnOff(): it runs on another SDK thread and could race unInit(). The session blanks first.
    override fun close() {
        runCatching { manager.unInit() }.onFailure { Log.w(TAG, "Could not release the SDK", it) }
    }
}

/** Held by the SDK singleton, so it must not reach the service except through [target]. */
private class SdkCallback(private val target: DetachableCallback) : GlyphMatrixManager.Callback {
    override fun onServiceConnected(name: ComponentName?) = target.onConnected()
    override fun onServiceDisconnected(name: ComponentName?) = target.onDisconnected()
}
