package com.weatherglyph.toy

import com.nothing.ketchum.Common
import com.nothing.ketchum.Glyph
import com.weatherglyph.toy.core.Device

/** The phone this runs on. Any phone other than the (4a) Pro is treated as a Phone (3). */
fun thisDevice() = if (Common.is25111p()) Device.PHONE_4A_PRO else Device.PHONE_3

/** The name the Glyph Matrix SDK registers this app under. */
val Device.sdkName: String
    get() = when (this) {
        Device.PHONE_3 -> Glyph.DEVICE_23112
        Device.PHONE_4A_PRO -> Glyph.DEVICE_25111p
    }
