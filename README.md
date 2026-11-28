# MyCloset

An offline Android app for cataloguing your outfits: photograph them, tag the weather,
seasons and occasions they suit, and track how often you wear each one.

## Features

- **Closet**: a grid of outfit cards with search (names, notes and tags, accent-insensitive),
  quick filters, a filter sheet (temperature, season, occasion, your own tags, favourites)
  and sorting (newest, most or least worn, top rated, longest unworn).
- **Outfit details**: swipeable photos, tags, half-star rating, a wear log with a 14-day
  strip, "Wore it today", wear history and logging past days.
- **Add and edit**: camera or gallery, several photos per outfit, a crop tool with a
  movable 3:4 frame, multi-select tags plus custom tags, layers and notes.
- **Today**: an outfit suggestion that fits today's conditions and hasn't been worn lately.
  Conditions come from live weather for a saved place (optional) or are picked by hand.
- **Insights**: outfits, wears, average rating, most worn, wears by season and by
  occasion, and outfits never worn.
- Two themes, **Wine** (dark) and **Ocean** (light), following the system or chosen by hand.
- English and Greek.

Everything is stored on the phone. The only network calls are optional: weather and city
search from [Open-Meteo](https://open-meteo.com/) (free, no account).

## Tech

Kotlin, Jetpack Compose (Material 3), Room, Coil, Navigation Compose. minSdk 26.
Fonts: Noto Serif Display and Manrope (SIL Open Font License, see `app/src/main/assets/licenses`).

## Build

Open the folder in Android Studio, or:

```bash
./gradlew :app:assembleDebug
```

Unit tests: `./gradlew :app:testDebugUnitTest`.

Debug builds also include a sample-data tool for trying the app:

```bash
adb shell am start -n com.mycloset/.debug.SeedActivity                 # add samples
adb shell am start -n com.mycloset/.debug.SeedActivity --ez clear true  # remove them
```
