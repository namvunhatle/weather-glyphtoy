# Weather Glyph

The weather and the temperature on the back of the Nothing Phone (3) and Phone (4a) Pro. A Glyph Toy with one small app screen. The (4a) Pro is supported but not tested on a real phone yet.

![The toy on the round Glyph Matrix: clear, rain, snow, the next 3 hours, and high and low](design/toy-preview.svg)

On the Phone (3), long press the Glyph Button to go from now to the next 3 hours, then to high and low.

The Phone (4a) Pro has no Glyph Button: there the toy is always-on only and shows the current weather, still, on its 13×13 matrix.

In the app, "Show" picks what the current weather looks like:

- **Both:** the weather picture, with the temperature small and dim under it.
- **Weather:** the picture alone, on the Phone (3) at double size.
- **Temp:** the temperature alone, large and centred.

| | First open | Toy setup | The app |
|:-:|:-:|:-:|:-:|
| **Phone (3)** | <img src="docs/images/1-welcome.png" width="200" alt="First open: a sample of the toy, with Use current location and Choose a city"> | <img src="docs/images/2-turn-on.png" width="200" alt="Toy setup: buttons for Glyph Toys and the battery settings"> | <img src="docs/images/3-home.png" width="200" alt="The app: what the toy shows on the back of the phone, the last update, location, what to show, temperature unit and toy setup"> |
| **Phone (4a) Pro** | <img src="docs/images/4a-pro-1-welcome.png" width="200" alt="First open on the Phone (4a) Pro: a sample of the toy on its 13×13 matrix, with Use current location and Choose a city"> | <img src="docs/images/4a-pro-2-turn-on.png" width="200" alt="Toy setup on the Phone (4a) Pro: the five steps in Settings to the always-on toy, and the battery settings"> | <img src="docs/images/4a-pro-3-home.png" width="200" alt="The app on the Phone (4a) Pro: its 13×13 matrix on the back of the phone, the last update, location, what to show, temperature unit and toy setup"> |

These pictures are drawn by the app's tests, not photos.

## Install

1. Download the APK from [Releases](https://github.com/namvunhatle/weather-glyphtoy/releases) and open it on the phone. Allow installing from that app if Android asks.
2. Open Weather Glyph and choose the current location or search for a city.
3. Choose the toy:
   - **Phone (3):** under Glyph Toys, add **Weather**, and set it as always-on if you like.
   - **Phone (4a) Pro** (from version 0.5.0), in Settings:
     1. Open **Glyph Interface**
     2. Open **Flip to Glyph**
     3. Open **Always-on Glyph Toy**
     4. Turn it on
     5. Choose **Weather**
4. Allow background updates, so the weather stays current. "Toy setup" in the app has buttons for this step and the one before.

## Status

| Part | State |
|:--|:--|
| Now, next 3 hours, high and low | Works on the Phone (3) |
| Always-on | Built, still being tested over longer times |
| Weather for the current location or one city | Works |
| Nothing Phone (3) | Supported |
| Nothing Phone (4a) Pro | Supported, not tested on a real phone; always-on only |
| Other Nothing phones | Not supported |

## Limits

- Weather updates about every 30 minutes. Android may delay that when the phone is idle.
- After 2 hours without an update the toy dims, so old weather is easy to spot.
- To follow the current location in the background, Android needs "Allow all the time".

## Privacy

There is no account, advertising or tracking. The app sends the approximate location (rounded to about 11 km) or the chosen city to [Open-Meteo](https://open-meteo.com/) to get the forecast. City searches go there too. The place name shown for the current location is looked up in a city list inside the app, so nothing is sent for it.

## Credits

- Weather data by [Open-Meteo.com](https://open-meteo.com/), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)
- [Glyph Matrix SDK](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit) by Nothing, under its own licence
- [0xProto](https://github.com/0xType/0xProto), SIL Open Font License 1.1
- City names from [GeoNames](https://www.geonames.org/), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)
- Icons by [Lucide](https://lucide.dev/), ISC licence

## Licence

Our code is under the [MIT licence](LICENSE). It does not cover the SDK, the font, the city list or the icons. This project is not made or endorsed by Nothing.

To build it yourself, see [docs/development.md](docs/development.md) and [CONTRIBUTING.md](CONTRIBUTING.md).
