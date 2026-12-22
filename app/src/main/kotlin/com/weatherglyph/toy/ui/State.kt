package com.weatherglyph.toy.ui

import com.weatherglyph.toy.City
import com.weatherglyph.toy.core.Problem
import com.weatherglyph.toy.core.Reading
import com.weatherglyph.toy.core.TempUnit

/** Everything the screens show. Read again whenever something may have changed. */
data class AppState(
    val now: Long,
    val reading: Reading? = null,
    val problem: Problem? = null,
    val city: City? = null,
    val unit: TempUnit = TempUnit.CELSIUS,
    val animateToy: Boolean = true,
    val dimOld: Boolean = true,
    val approximateAllowed: Boolean = false,
    val alwaysAllowed: Boolean = false,
    val askedApproximate: Boolean = false,
    val askedAlways: Boolean = false,
    val rationale: Boolean = false,
    val deniedForGood: Boolean = false,
    val alwaysLabel: String = "Allow all the time",
    val connected: Boolean = true,
    val batteryUnrestricted: Boolean = false,
    val restricted: Boolean = false,
    val updating: Boolean = false,
    /** False when the system has animations turned off. */
    val motion: Boolean = true,
)

/** What the screens can ask for. The defaults do nothing, for rendering them in tests. */
class Actions(
    val setUp: () -> Unit = {},
    val allowLocation: () -> Unit = {},
    val allowAlways: () -> Unit = {},
    /** "Follow me" is settled; go on. */
    val follow: () -> Unit = {},
    val pickCity: (City) -> Unit = {},
    val openAppSettings: () -> Unit = {},
    val openLocationSettings: () -> Unit = {},
    val openBatterySettings: () -> Unit = {},
    val openToys: () -> Unit = {},
    val finish: () -> Unit = {},
    val openSettings: () -> Unit = {},
    val openLocation: () -> Unit = {},
    val openTestTools: (() -> Unit)? = null,
    val setUnit: (TempUnit) -> Unit = {},
    val setAnimate: (Boolean) -> Unit = {},
    val setDim: (Boolean) -> Unit = {},
    val updateNow: () -> Unit = {},
)
