package com.weatherglyph.toy.ui

import com.weatherglyph.toy.City
import com.weatherglyph.toy.DebugChoice
import com.weatherglyph.toy.core.Device
import com.weatherglyph.toy.core.Place
import com.weatherglyph.toy.core.Problem
import com.weatherglyph.toy.core.Reading
import com.weatherglyph.toy.core.Show
import com.weatherglyph.toy.core.TempUnit

/** Everything the screens show. Read again whenever something may have changed. */
data class AppState(
    val now: Long,
    val reading: Reading? = null,
    /** Where [reading] was fetched for, to name it. */
    val readingPlace: Place? = null,
    val problem: Problem? = null,
    val city: City? = null,
    val unit: TempUnit = TempUnit.CELSIUS,
    /** The "Show" row. */
    val show: Show = Show.BOTH,
    /** Set in the test tools when the toy shows sample weather instead of the reading. */
    val sample: DebugChoice? = null,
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
    /** The phone the app runs on, which decides what is drawn of it. */
    val device: Device = Device.PHONE_3,
)

/** What the screens can ask for. The defaults do nothing, for rendering them in tests. */
class Actions(
    /** "Follow me" and "Choose a city" on the first screen. */
    val followMe: () -> Unit = {},
    val chooseCity: () -> Unit = {},
    val allowLocation: () -> Unit = {},
    /** Asks Android the second question, after the Location screen has explained it. */
    val allowAlways: () -> Unit = {},
    /** The same from Home: to the explanation, or to the settings if it was asked before. */
    val fixAlways: () -> Unit = {},
    /** "Follow me" is settled; go on. */
    val follow: () -> Unit = {},
    /** Saves current location without leaving the screen. */
    val saveFollow: () -> Unit = {},
    /** From the first run's Location screen, with a city chosen, to the next step. */
    val next: () -> Unit = {},
    val back: () -> Unit = {},
    val pickCity: (City) -> Unit = {},
    val openAppSettings: () -> Unit = {},
    val openLocationSettings: () -> Unit = {},
    val openBatterySettings: () -> Unit = {},
    val openToys: () -> Unit = {},
    /** Android's settings, where the Phone (4a) Pro has its always-on toy. */
    val openSettings: () -> Unit = {},
    val done: () -> Unit = {},
    val openTurnOn: () -> Unit = {},
    val openLocation: () -> Unit = {},
    val openTestTools: (() -> Unit)? = null,
    val setUnit: (TempUnit) -> Unit = {},
    val setShow: (Show) -> Unit = {},
    val updateNow: () -> Unit = {},
)
