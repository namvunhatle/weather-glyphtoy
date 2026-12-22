# Weather Glyph Toy

A Glyph Toy for the Nothing Phone (3): an illustration of the current weather with the temperature below it.

![The toy on the round Glyph Matrix: clear, rain, snow, the next 3 hours, and high and low](design/toy-preview.svg)

These are the drawings, not photos. A long press moves from now to the next 3 hours, then to high and low.

The approved design is `design/weather-glyph-ui-v1.html`.

## Status

| Part | State |
|:--|:--|
| Glyph Toy (now, next 3 hours, high and low, always-on) | Built |
| Sample weather picker and brightness test (Settings, Test tools; debug builds) | Built |
| Live weather for the approximate location, updated in the background | Built |
| App screens: setup, Home, Settings | Built |

## Build

Needs JDK 17 and an Android SDK with platform 37.1 (`local.properties` or `ANDROID_HOME`).

```sh
./scripts/fetch-glyph-sdk.sh
./gradlew test lint assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

`./gradlew test` also draws every screen to PNG in `build/screens`.

`core/` holds the renderer, toy timing, forecast ageing and update rules in plain Kotlin. After a design change, run `node scripts/generate-fixtures.mjs` and port the difference to `Renderer.kt`. Partly cloudy at night is not in the design and only exists in `Renderer.kt`.

The tests do not use the internet. To also make one real request, for the centre of Tokyo:

```sh
LIVE_API=1 ./gradlew :app:testDebugUnitTest --rerun
```

## Live weather

- **When it updates:** about every 30 minutes in the background, and when the toy is selected or gets an always-on tick with a reading older than 30 minutes. After a failure the toy and the background job wait 2, 4, 8, 16 and then 30 minutes.
- **What the toy shows:** the last reading, dimmed after 2 hours without an update. The next 3 hours and today's high and low move on with the clock, and turn into dashes when the saved forecast has run out.
- **One city:** instead of following the phone, you can pick a city. This needs no location permission.
- **Location:** approximate only, from Android itself, without Google Play services. A position of up to 2 hours ago counts as current. If Android gives none, the last known place is used. Without "Allow all the time", Android shares the location only while the app is open; Home says so when the weather is for an older place.
- **What leaves the phone:** a request to Open-Meteo with the coordinates rounded to 0.1 degree (about 11 km). Like any website, Open-Meteo also sees the internet address of the phone. There is no key, account or device name in it, and coordinates are never logged. Searching for a city sends the typed name to Open-Meteo's geocoding service.

Weather data by [Open-Meteo.com](https://open-meteo.com/), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

## Brightness

SDK 2.0 treats 4095 as full LED brightness, but [a Nothing collaborator says 2047](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit/issues/8). The default is 2047; Test tools can switch to 4095 and has a brightness test to compare on a phone.

## Glyph Matrix SDK licence

The SDK belongs to Nothing and is not part of this repository. Its [licence](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit/blob/main/LICENSE.md) allows using it inside your own app, forbids redistributing it on its own, and forbids commercial use without Nothing's written permission.

## Font

The app bundles [Geist](https://github.com/vercel/geist-font) under the SIL Open Font License 1.1 (`app/src/main/assets/licenses/Geist-OFL.txt`).

## Licence

Our code is under the [MIT licence](LICENSE). It does not cover the Glyph Matrix SDK or the font, see above. This project is not made or endorsed by Nothing.
