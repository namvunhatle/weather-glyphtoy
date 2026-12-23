package com.weatherglyph.toy

import android.Manifest.permission.ACCESS_BACKGROUND_LOCATION
import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.weatherglyph.toy.core.Problem
import com.weatherglyph.toy.ui.Actions
import com.weatherglyph.toy.ui.AppState
import com.weatherglyph.toy.ui.AppTheme
import com.weatherglyph.toy.ui.HomeScreen
import com.weatherglyph.toy.ui.LocationForm
import com.weatherglyph.toy.ui.LocalArt
import com.weatherglyph.toy.ui.LocalPlaceNames
import com.weatherglyph.toy.ui.LocationScreen
import com.weatherglyph.toy.ui.TurnOnScreen
import com.weatherglyph.toy.ui.WelcomeScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val store by lazy { ToyStore(this) }
    private val live by lazy { LiveWeather.get(this) }
    private val search by lazy { CitySearch { live.connected } }
    private val art by lazy { ArtStore(assets) }
    private val device by lazy { thisDevice() }
    private val names by lazy { CityNames { assets.open("cities.tsv") } }
    // Looked up in another package's resources, so not on every read. A new language makes a new activity.
    private val alwaysLabel by lazy { packageManager.backgroundPermissionOptionLabel.toString() }
    private var state by mutableStateOf(AppState(now = 0))
    private var stack by mutableStateOf(listOf(Screen.WELCOME))

    // A field, because SharedPreferences only holds it weakly.
    private val liveListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> read() }
    private val updateListener: () -> Unit = { read() }

    // What Android said before the question on screen, to tell a refusal for good from a closed dialog.
    private var rationaleBefore = false

    // A button has sent the user to Android's settings to put something right.
    private var fixing = false

    // From "Choose a city", the Location screen opens with nothing chosen.
    private var wantCity = false

    private val askApproximate = registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        // Allowed: a later reset of the permission starts afresh.
        live.store.askedApproximate = !allowed
        live.store.deniedForGood = !allowed &&
            (live.store.deniedForGood || refusedForGood(rationaleBefore, rationale()))
        // Only asked for after "current location" was chosen, so the choice is saved at once.
        if (allowed) commitFollow()
        // The first screen only asks. What comes of it, and the second question, is on the Location screen.
        if (stack.last() == Screen.WELCOME) afterAllowing(allowed)
        read()
    }
    private val askAlways = registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        live.store.askedAlways = true
        if (allowed && live.store.city == null) updateNow()
        read()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        rationaleBefore = savedInstanceState?.getBoolean(RATIONALE) ?: false
        fixing = savedInstanceState?.getBoolean(FIXING) ?: false
        stack = savedInstanceState?.getStringArrayList(STACK)
            // A stack saved by an older version may name a screen that is gone.
            ?.mapNotNull { name -> Screen.entries.firstOrNull { it.name == name } }?.ifEmpty { null }
            ?: startStack(live.store.onboarded)
        read()
        if (live.store.onboarded && store.load().live) startLive()
        setContent {
            AppTheme { CompositionLocalProvider(LocalArt provides { art[it] }, LocalPlaceNames provides names) { App() } }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(STACK, ArrayList(stack.map { it.name }))
        outState.putBoolean(RATIONALE, rationaleBefore)
        outState.putBoolean(FIXING, fixing)
    }

    override fun onStart() {
        super.onStart()
        live.appOpen = true
        live.store.watch(liveListener)
        live.watchUpdates(updateListener)
    }

    // Permissions and battery settings change on system screens, so look again on return.
    override fun onResume() {
        super.onResume()
        read()
        // Back from Android's settings with location now allowed: the old message must not stay.
        val permissionArrived = when (live.store.attempts.problem) {
            Problem.NO_PERMISSION -> live.store.city != null || granted(ACCESS_COARSE_LOCATION)
            Problem.ONLY_WHILE_OPEN -> granted(ACCESS_BACKGROUND_LOCATION)
            else -> false
        }
        val fixed = fixing && live.store.onboarded
        fixing = false
        if (permissionArrived || fixed) {
            if (!live.updating) updateNow()
        } else if (live.store.onboarded && store.load().live) {
            live.refreshIfDue()
        }
    }

    override fun onStop() {
        live.store.unwatch(liveListener)
        live.unwatchUpdates(updateListener)
        live.appOpen = false
        super.onStop()
    }

    @Composable
    private fun App() {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        // Ages move on while the app is open.
        LaunchedEffect(lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    delay(30_000)
                    read()
                }
            }
        }
        BackHandler(enabled = stack.size > 1) { back() }
        val screens = rememberSaveableStateHolder()
        val screen = stack.last()
        // A screen that was left starts afresh the next time.
        LaunchedEffect(stack) { Screen.entries.filter { it !in stack }.forEach { screens.removeState(it.name) } }
        screens.SaveableStateProvider(screen.name) {
            key(screen) {
                when (screen) {
                    Screen.WELCOME -> WelcomeScreen(state, actions)
                    Screen.LOCATION -> Location()
                    Screen.TURN_ON -> TurnOnScreen(state, setup = !live.store.onboarded, actions)
                    Screen.HOME -> HomeScreen(state, actions)
                    Screen.TEST_TOOLS -> TestToolsScreen(state, store, ::onLiveChanged, actions)
                }
            }
        }
    }

    @Composable
    private fun Location() {
        var form by rememberSaveable(
            stateSaver = listSaver(
                save = { listOf(it.current, it.query) },
                restore = { LocationForm(current = it[0] as Boolean, query = it[1] as String) },
            ),
        ) { mutableStateOf(LocationForm(current = live.store.city == null && !wantCity)) }
        // Chosen before it was allowed: saved as soon as Android allows it, here or in its settings.
        LaunchedEffect(form.current, state.approximateAllowed) {
            if (form.current && state.approximateAllowed && live.store.city != null) actions.saveFollow()
        }
        var attempt by rememberSaveable { mutableIntStateOf(0) }
        val query = form.query.trim()
        LaunchedEffect(query, attempt) {
            if (query.length < 2) {
                form = form.copy(search = SearchState.Idle)
                return@LaunchedEffect
            }
            form = form.copy(search = SearchState.Searching)
            delay(400) // Not one request per letter.
            val found = withContext(Dispatchers.IO) { search.search(query) }
            form = form.copy(search = found)
        }
        LocationScreen(state, form, setup = !live.store.onboarded, { form = it }, { attempt++ }, actions)
    }

    private val actions by lazy {
        Actions(
            followMe = {
                wantCity = false
                if (granted(ACCESS_COARSE_LOCATION)) {
                    commitFollow()
                    afterAllowing(true)
                } else {
                    askForLocation()
                }
            },
            chooseCity = {
                wantCity = true
                go(Screen.LOCATION)
            },
            allowLocation = ::askForLocation,
            allowAlways = ::askForAlways,
            fixAlways = {
                // Not asked yet: the Location screen explains the question first.
                if (live.store.askedAlways) {
                    fix(::openAppSettings)
                } else {
                    wantCity = false
                    go(Screen.LOCATION)
                }
            },
            follow = {
                commitFollow()
                leaveLocation()
            },
            saveFollow = {
                commitFollow()
                read()
            },
            // Saved at once. From Home that is all; the first run stays, to go on with "Continue".
            pickCity = { city ->
                if (city != live.store.city) {
                    live.store.city = city
                    startLive()
                    updateNow()
                }
                if (live.store.onboarded) back()
            },
            next = { go(Screen.TURN_ON) },
            back = ::back,
            openAppSettings = { fix(::openAppSettings) },
            openLocationSettings = {
                fix { open(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS), R.string.no_settings) }
            },
            // The list of apps, not the direct question: that needs one more permission, which Google Play restricts.
            openBatterySettings = {
                fix { open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), R.string.no_settings) }
            },
            openSettings = { open(Intent(Settings.ACTION_SETTINGS), R.string.no_settings) },
            openToys = {
                val manager = ComponentName(
                    "com.nothing.thirdparty", "com.nothing.thirdparty.matrix.toys.manager.ToysManagerActivity",
                )
                open(Intent().setComponent(manager), R.string.no_toys_manager)
            },
            done = {
                if (live.store.onboarded) {
                    back()
                } else {
                    live.store.onboarded = true
                    stack = listOf(Screen.HOME)
                    startLive()
                    live.refreshIfDue()
                }
            },
            openTurnOn = { go(Screen.TURN_ON) },
            openLocation = {
                wantCity = false
                go(Screen.LOCATION)
            },
            openTestTools = if (BuildConfig.DEBUG) ({ go(Screen.TEST_TOOLS) }) else null,
            setUnit = { save(store.load().copy(unit = it)) },
            setShow = { save(store.load().copy(show = it)) },
            updateNow = ::updateNow,
        )
    }

    private fun askForLocation() {
        rationaleBefore = rationale()
        askApproximate.launch(ACCESS_COARSE_LOCATION)
    }

    private fun askForAlways() {
        // Asked before: Android may stay silent, so go where it can be changed.
        if (live.store.askedAlways) openAppSettings() else askAlways.launch(ACCESS_BACKGROUND_LOCATION)
    }

    private fun afterAllowing(allowed: Boolean) =
        go(if (allowed && granted(ACCESS_BACKGROUND_LOCATION)) Screen.TURN_ON else Screen.LOCATION)

    private fun fix(openSettings: () -> Unit) {
        fixing = true
        openSettings()
    }

    private fun go(screen: Screen) {
        if (stack.last() != screen) stack = stack + screen
    }

    private fun back() {
        if (stack.size > 1) stack = stack.dropLast(1)
    }

    /** The first run goes on to the next step; from Home it goes back there. */
    private fun leaveLocation() = if (live.store.onboarded) back() else go(Screen.TURN_ON)

    private fun commitFollow() {
        val changed = live.store.city != null
        if (changed) live.store.city = null
        startLive()
        if (changed || live.store.reading == null) updateNow()
    }

    private fun save(choice: DebugChoice) {
        store.save(choice)
        read()
    }

    private fun onLiveChanged(on: Boolean) = if (on) startLive() else live.setBackgroundUpdates(false)

    private fun startLive() {
        if (store.load().live) live.setBackgroundUpdates(true)
    }

    private fun updateNow() {
        live.refresh()
        read()
    }

    private fun openAppSettings() {
        val app = Uri.fromParts("package", packageName, null)
        open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app), R.string.no_settings)
    }

    private fun granted(permission: String) = checkSelfPermission(permission) == PERMISSION_GRANTED

    private fun rationale() = shouldShowRequestPermissionRationale(ACCESS_COARSE_LOCATION)

    private fun read() {
        // Allowed in Android's settings: an earlier refusal for good no longer holds.
        if (granted(ACCESS_COARSE_LOCATION) && live.store.deniedForGood) live.store.deniedForGood = false
        val choice = store.load()
        val (reading, readingPlace) = live.store.shown
        state = AppState(
            now = System.currentTimeMillis(),
            device = device,
            reading = reading,
            readingPlace = readingPlace,
            problem = live.store.attempts.problem,
            city = live.store.city,
            unit = choice.unit,
            show = choice.show,
            sample = choice.takeIf { !it.live },
            approximateAllowed = granted(ACCESS_COARSE_LOCATION),
            alwaysAllowed = granted(ACCESS_BACKGROUND_LOCATION),
            askedApproximate = live.store.askedApproximate,
            askedAlways = live.store.askedAlways,
            rationale = rationale(),
            deniedForGood = live.store.deniedForGood,
            alwaysLabel = alwaysLabel,
            connected = live.connected,
            batteryUnrestricted = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName),
            restricted = getSystemService(ActivityManager::class.java).isBackgroundRestricted,
            updating = live.updating,
            motion = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f,
        )
    }

    private fun open(intent: Intent, missing: Int) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, missing, Toast.LENGTH_LONG).show()
        } catch (e: SecurityException) {
            Toast.makeText(this, missing, Toast.LENGTH_LONG).show()
        }
    }

    private companion object {
        const val STACK = "stack"
        const val RATIONALE = "rationaleBefore"
        const val FIXING = "fixing"
    }
}
