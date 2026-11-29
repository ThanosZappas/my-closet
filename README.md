<div align="center">

<img src="docs/icon.svg" alt="MyCloset icon" width="128" height="128">

# MyCloset

**Your wardrobe, curated.**
Photograph your outfits, tag the weather and occasions they suit,<br>
and let the app suggest what to wear today.

![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-0197F6?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-8.0%2B-02182B?logo=android&logoColor=white)
![Offline first](https://img.shields.io/badge/offline-first-D7263D)

<br>

<img src="docs/screens-wine-1.webp" alt="Closet, outfit details and the outfit editor in the Wine theme" width="880">

<sub>Wine theme: closet, outfit details, adding an outfit</sub>

<img src="docs/screens-ocean-2.webp" alt="Today, Insights and Settings in the Ocean theme" width="880">

<sub>Ocean theme: today's pick, insights, settings</sub>

</div>

## Features

| | |
|---|---|
| 👗 **Closet** | A grid of outfit cards with search across names, notes and tags (accent-insensitive, so Greek works too), quick filters, and sorting by newest, most or least worn, rating, or longest unworn. |
| 🏷️ **Smart tags** | Temperature ranges, seasons and occasions, several per outfit, plus your own tags. Filter by any mix of them. |
| 📸 **Photos** | Camera or gallery, several photos per outfit, and a crop tool with a movable, resizable 3:4 frame so the grid always looks tidy. |
| ⭐ **Wear log** | Half-star ratings, "Wore it today", a 14-day strip, full wear history and logging past days. |
| ☀️ **Today** | A suggestion that suits today's weather and hasn't been worn lately. Weather comes from a saved place (optional) or you pick the conditions yourself. |
| 📊 **Insights** | Outfits, wears and average rating for a period, most-worn outfits, wears by season and occasion, and what's never been worn. |
| 🎨 **Two themes** | **Wine** (dark) and **Ocean** (light), following the system or chosen by hand. |
| 🌍 **English and Greek** | Follows the phone's language, with a switch in Settings. |

## Privacy

Your closet stays on your phone: outfits, photos and history are stored locally and never uploaded.
The only network requests are optional, to [Open-Meteo](https://open-meteo.com/) (free, no account)
for the weather and city search. Saved places are rounded to about 1 km.

<details>
<summary><b>More screens</b></summary>
<br>
<div align="center">
<img src="docs/screens-ocean-1.webp" alt="Closet, outfit details and the outfit editor in the Ocean theme" width="880">
<img src="docs/screens-wine-2.webp" alt="Today, Insights and Settings in the Wine theme" width="880">
<br>
<sub>Screens are renders of the app's design mockups.</sub>
</div>
</details>

## Tech

- **Kotlin** and **Jetpack Compose** (Material 3), with shared-element transitions
- **Room** for local storage, **Coil** for images, **Navigation Compose**
- Hand-wired dependencies, no DI framework
- Fonts: Noto Serif Display and Manrope (SIL Open Font License, see `app/src/main/assets/licenses`)

## Build

Open the project in Android Studio, or from a terminal:

```bash
./gradlew :app:assembleDebug
```

Run the unit tests:

```bash
./gradlew :app:testDebugUnitTest
```

Debug builds include a sample-data tool for trying the app:

```bash
adb shell am start -n com.mycloset/.debug.SeedActivity                 # add sample outfits
adb shell am start -n com.mycloset/.debug.SeedActivity --ez clear true  # remove them
```
