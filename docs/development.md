# Development

The first design is `design/weather-glyph-ui-v1.html`. The toy still follows it, except that its digits have the look of 0xProto and the now view follows the "Show" setting: in "Both" the temperature is small and dim under the picture, and "Weather" and "Temp" show one of the two alone, large. All of this differs from the design on purpose. The app has since been cut down to one screen.

## Build

Needs JDK 17 and an Android SDK with platform 37.1 (`local.properties` or `ANDROID_HOME`).

```sh
./scripts/fetch-glyph-sdk.sh
./gradlew test lint assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

`./gradlew assembleRelease` builds the unsigned release APK, shrunk by R8. The app has no keep rules of its own, as nothing of it is looked up by name beyond what the manifest lists. Code that adds reflection needs one in `app/build.gradle.kts`, and a try on a phone: the tests run the code before it is shrunk. To read a stack trace from a release build, run it through R8's `retrace` with `app/build/outputs/mapping/release/mapping.txt` from the same build; for a published version, build its tag again.

`./gradlew test` also draws every screen to PNG in `build/screens`.

`core/` holds the renderer, toy timing, forecast ageing and update rules in plain Kotlin. After a design change, run `node scripts/generate-fixtures.mjs` and port the difference to `Renderer.kt`. Partly cloudy at night is not in the design and only exists in `Renderer.kt`.

The README's `design/toy-preview.svg` and the toy's picture in the Glyph settings (`res/drawable/toy_preview.xml`) are made from the renderer, with our own drawings. When the drawing changes, `./gradlew test` fails until the new files are copied over from `build/preview/`.

The tests do not use the internet. To also make one real request, for the centre of Tokyo:

```sh
LIVE_API=1 ./gradlew :app:testDebugUnitTest --rerun
```

## Phone (4a) Pro

Supported, but **not tested on a real phone**. It is built from Nothing's Glyph Matrix kit: the phone is the model `Common.is25111p()` recognises, the app registers as `Glyph.DEVICE_25111p`, and a frame is 13×13 (169 values). Every other phone is treated as a Phone (3).

It has no Glyph Button, so it only has always-on toys, which get an `aod` event every minute. The toy shows the still current weather: no animation, no other views, button events ignored. The brightness test only has its first page.

To turn the toy on, in Settings:

1. Open Glyph Interface
2. Open Flip to Glyph
3. Open Always-on Glyph Toy
4. Turn it on
5. Choose Weather

The back of the phone in the app is our own simplified drawing, with its layout based on the pictures in Nothing's [Glyph Matrix Developer Kit](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit).

The drawing on the matrix is `core/…/SmallRenderer.kt`; `core/src/test/resources/frames13.txt` holds the approved frames it is checked against. The weather pictures in `local-art/` are not used on this matrix. `./gradlew test` draws every 13×13 frame to `build/toy-4a-pro.png`.

## City list

The app names the current location from `app/src/main/assets/cities.tsv`, so that nothing is sent for it: the most populous city within 20 km of the saved rounded place, else the nearest within 100 km, else it says "Current". The list is made from [GeoNames](https://www.geonames.org/) `cities15000` ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)) without sections of cities, and keeps only name, latitude, longitude and population. To renew it:

```sh
dir=$(mktemp -d)
curl -fL -o "$dir/cities15000.zip" https://download.geonames.org/export/dump/cities15000.zip
unzip "$dir/cities15000.zip" cities15000.txt -d "$dir"
node scripts/build-city-list.mjs "$dir/cities15000.txt"
```

The licences of the list, the icons (Lucide, `res/drawable/ic_*.xml`) and the font are in `app/src/main/assets/licenses/`.

## Weather pictures (`local-art/`)

On the Phone (3) the toy can show Nothing Weather's own dot pictures. They are Nothing's copyright, so they are not in this repository: put them in `local-art/` (gitignored) and they are bundled into the APK. Without the folder, or for a file that is missing or damaged, the toy draws its own animation. An APK built with them is for personal use only; do not share it.

Files: `clearday`, `clearnight`, `partlycloudy`, `cloudynight`, `cloudy`, `overcast`, `fog`, `rainy`, `thunderstorm`, `sleet`, `snow`, `windy`, `extremeheat`, `extremecold`, each `<name>.gwf`: `GWF2`, width and height (1 byte each), frame count and milliseconds per frame (2 bytes each, big-endian), then one brightness byte per pixel per frame.

A picture plays once when the toy is selected and then holds its last frame, which is also what always-on shows. The matrix in the app shows the same pictures.

With "Show: Weather" the picture is drawn at double size. It gets one place for all its frames: the last frame loses no dot to the round edge, and the other frames as few as possible. `./gradlew test` lists those in `build/weather-lost-dots.txt` and draws "Both" and "Weather" for every condition to `build/toy-show.png`. Without a picture, "Weather" shows the Phone (4a) Pro's icon at double size, still.

## Weather states

- **Sleet:** freezing drizzle or freezing rain (WMO 56, 57, 66, 67).
- **Overcast:** code 3 with at least 95% cloud cover; below that it is cloudy.
- **Extreme heat, extreme cold, windy:** only when nothing falls and there is no fog (codes 0 to 3): 40 °C or more, −10 °C or less, otherwise wind of 40 km/h or more.

## Live weather

- **When it updates:** about every 30 minutes in the background, and when the toy is selected or gets an always-on tick with a reading older than 30 minutes. After a failure the toy and the background job wait 2, 4, 8, 16 and then 30 minutes.
- **What the toy sends:** after a minute tick or a change to the saved data, only a frame that differs from the last one that reached the matrix, and the same one again every fifth time, in case something else drew there. On selection, reconnection, an always-on tick, a button event and release it always sends, as the system may have cleared the matrix.
- **What the toy shows:** the last reading, dimmed after 2 hours without an update. The next 3 hours and today's high and low move on with the clock, and turn into dashes when the saved forecast has run out.
- **City:** instead of following the phone, you can pick a city. This needs no location permission.
- **Location:** approximate only, from Android itself, without Google Play services. A position of up to 2 hours ago counts as current. If Android gives none, the last known place is used. Without "Allow all the time", Android shares the location only while the app is open; the main screen says so when the weather is for an older place. The name on the main screen belongs to the place of the reading shown.
- **What leaves the phone:** a request to Open-Meteo with the coordinates rounded to 0.1 degree (about 11 km). Like any website, Open-Meteo also sees the internet address of the phone. There is no key, account or device name in it, and coordinates are never logged. Searching for a city sends the typed name to Open-Meteo's geocoding service.

Weather data by [Open-Meteo.com](https://open-meteo.com/), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

## Brightness

SDK 2.0 treats 4095 as full LED brightness, but [a Nothing collaborator says 2047](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit/issues/8). The default is 2047; the test tools can switch to 4095 and include a brightness test to compare on a phone.

## Glyph Matrix SDK licence

The SDK belongs to Nothing and is not part of this repository. Its [licence](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit/blob/main/LICENSE.md) allows using it inside your own app, forbids redistributing it on its own, and forbids commercial use without Nothing's written permission.

## Font

The app bundles [0xProto](https://github.com/0xType/0xProto) 2.502, Regular and Bold, unmodified from the official release, under the SIL Open Font License 1.1 (`app/src/main/assets/licenses/0xProto-OFL.txt`). The digits on the matrix are not a font: they are dots in `Renderer.kt`, drawn to look like it.
