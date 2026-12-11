<div align="center">

<img src="docs/logo.png" alt="Tinybit logo" width="128" height="128" />

# Tinybit

**Turn your world into loot.**

Point your camera at anything real. Tinybit turns it into a pixel-art item, rolls a rarity and puts it on a collectible card.

[![Release](https://img.shields.io/github/v/release/Layfate/Tinybit?style=for-the-badge&color=6FA028&label=release)](https://github.com/Layfate/Tinybit/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/Layfate/Tinybit/total?style=for-the-badge&color=6FA028)](https://github.com/Layfate/Tinybit/releases)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Layfate/Tinybit/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)

[**Download the APK**](https://github.com/Layfate/Tinybit/releases/latest) · [Features](#-features) · [How it works](#-how-it-works) · [Build from source](#-build-from-source)

</div>

---

## 📖 Table of contents

- [Features](#-features)
- [Rarities](#-rarities)
- [Install](#-install)
- [How it works](#-how-it-works)
- [Tech stack](#-tech-stack)
- [Build from source](#-build-from-source)
- [Project structure](#-project-structure)
- [Tuning the pixel engine](#-tuning-the-pixel-engine)
- [Credits](#-credits)

## ✨ Features

<div align="center">
  <img src="docs/shop-items.png" alt="Pixel items drawn by the Tinybit engine" width="100%" />
</div>

- 📷 **Photo to pixel art.** Take a photo or pick one from the gallery. Tinybit cuts out the subject and redraws it as a 32×32 or 64×64 sprite with an outline, shading and a fitted palette.
- 🎲 **Rarity rolls.** Each item gets one of seven rarities, from Common to Ultra Rare, with its own card frame. Ultra Rare cards have an animated rainbow border.
- 💰 **Keep or sell.** Add items to your inventory or sell them for coins. Rescanning the same thing on the same day gives no reward.
- 🏆 **Progression.** Earn XP, climb coloured ranks and complete daily and weekly quests, achievements and collection sets.
- 🛒 **Shop.** Spend coins on hand-drawn premade items that restock over time.
- 🤝 **Marketplace.** Every two hours, NPC traders list rare items. Offer your own items in exchange and wait for an answer.
- 🔊 **8-bit sound.** Retro sound effects synthesised in code.
- 🖼️ **Share cards.** Export any item as a card image to share.
- 🔒 **Offline and private.** Works without internet or an account. Photos are processed on the device.

<div align="center">
  <img src="docs/traders.png" alt="Marketplace trader portraits" width="70%" />
  <br />
  <sub>Trader and player portraits, drawn by the engine.</sub>
</div>

## 💎 Rarities

| Code | Rarity | Chance | Sell value (coins) | XP |
|:---:|---|---:|---:|---:|
| C | Common | 45% | 5 to 15 | 10 |
| UC | Uncommon | 27% | 20 to 50 | 15 |
| R | Rare | 15% | 75 to 150 | 25 |
| SR | Super Rare | 8% | 200 to 400 | 40 |
| SSR | Super Super Rare | 3.5% | 500 to 1,000 | 70 |
| LR | Legendary Rare | 1.3% | 2,000 to 5,000 | 120 |
| UR | Ultra Rare | 0.2% | 10,000 to 25,000 | 250 |

## 📲 Install

1. Download `Tinybit-x.y.apk` from the [latest release](https://github.com/Layfate/Tinybit/releases/latest).
2. Open it on your phone. If you are asked, allow installs from your browser or file manager.
3. Requires Android 8.0 (API 26) or newer and Google Play services. Play services provides the on-device ML Kit models.

> [!NOTE]
> Releases are signed with the Tinybit release key. Certificate SHA-256:
> `BA:30:77:53:CA:AF:0B:2C:36:03:E4:80:D5:51:AB:8A:82:05:CC:DF:18:6C:65:25:89:C2:16:8D:AD:E6:37:24`

## ⚙️ How it works

```mermaid
flowchart LR
    A[CameraX photo<br/>or gallery] --> B[ML Kit<br/>cut-out + label]
    B --> C{Complexity<br/>score}
    C -->|simple| D[32×32]
    C -->|detailed| E[64×64]
    D --> F[PixelEngine]
    E --> F
    F --> G[Rarity roll<br/>pHash xor day]
    G --> H[Reveal]
    H --> I[Keep]
    H --> J[Sell]
```

1. **Capture.** CameraX takes a photo, or you pick one from the gallery.
2. **Segment and label.** On-device ML Kit cuts out the subject and labels it. A border-colour `FallbackSegmenter` stands in until the models have downloaded.
3. **Pick a size.** A complexity score chooses 32×32 or 64×64. Animals, plants, buildings, vehicles and scenes always use 64×64.
4. **Pixelate.** `PixelEngine` lights the image, reduces it to a palette with OKLab k-means and hue-shifted ramps, then outlines and shades the sprite.
5. **Roll.** The rarity is seeded by the photo's perceptual hash XOR the day. The same photo rolls the same result on the same day. A photo already kept or sold today, within 8 bits of hash distance, gives no reward.

### Marketplace rules

Five of ten NPC traders each list one item every two hours. Each trader has a name, a portrait and a favourite category. You can offer up to four items, and they stay locked until the trader answers. The answer is rolled when you send the offer, based on its value against the listing. Items in the trader's favourite category count 30% extra, and some traders are fussier than others. The answer arrives after 1 to 9 minutes, depending on rarity.

## 🧰 Tech stack

| Area | Technology |
|---|---|
| Language | Kotlin 2.2 |
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Camera | CameraX 1.6 |
| On-device ML | ML Kit Subject Segmentation and Image Labeling (Play services) |
| Storage | Room 2.8 (KSP), DataStore Preferences |
| Concurrency | Kotlin Coroutines |
| Build | Android Gradle Plugin 9.4, R8 |
| Testing | JUnit on the desktop JVM for the pure-Kotlin engine |

## 🛠️ Build from source

**Requirements:** Android Studio (its bundled JDK 25 works) and Android SDK 37.

```bash
git clone https://github.com/Layfate/Tinybit.git
cd Tinybit

./gradlew assembleDebug          # APK in app/build/outputs/apk/debug
./gradlew testDebugUnitTest      # pixel engine, rarity and catalog tests (desktop JVM)
./gradlew assembleRelease        # R8-optimised build in app/build/outputs/apk/release
```

<details>
<summary><b>Signing release builds</b></summary>

<br />

Release signing details are never stored in the repository. To sign with your own key, add this line to `local.properties`, which git ignores:

```properties
tinybit.signing=C:/path/to/signing.properties
```

The file it points to should contain:

```properties
storeFile=C:/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Without it, release builds are signed with the debug key.

</details>

## 🗂️ Project structure

```
app/src/main/java/com/layfate/tinybit/
├── engine/   Pure Kotlin, no Android types: photo → sprite, palettes, rarity, card art, market, avatars
├── game/     Levels and ranks, daily and weekly quests, achievements, collection sets
├── data/     Room database, DataStore player state, GameRepository
├── scan/     ML Kit scan pipeline and bitmap I/O
├── audio/    8-bit sound effects synthesised in code
└── ui/       Compose theme, item cards, screens, navigation, share card
```

| Package | Key types |
|---|---|
| `engine` | `PixelEngine`, `MaskOps`, `FallbackSegmenter`, `Palette`, `Rarity`, `RarityEngine`, `PHash`, `Catalog`, `CardArt`, `Premades`, `Market`, `Avatars` |
| `data` | Room tables `items`, `scan_log` and `trade_offers` (v1 → v2 auto-migration), `PlayerStore`, `GameRepository` |
| `scan` | `ScanPipeline` (segmentation + labeling → engine → rarity) |

## 🎨 Tuning the pixel engine

The engine has no Android dependencies, so you can tune it on your computer without a phone. `PixelEngineTest.real_photos_on_cards` converts every JPG and PNG in a folder and writes previews (`cards.png`, `sprite-*.png`) to `app/build/pixel-out`:

```bat
set TINYBIT_SAMPLES=C:\path\to\photos
gradlew testDebugUnitTest
```

Files named `scene*` are converted as scenes. Files named `cat*` and `plant*` are always 64×64.

## 🙏 Credits

- **Icons:** [pixelarticons](https://github.com/halfmage/pixelarticons) (MIT), via Icones and Iconify.
- **Fonts:** [Pixelify Sans](https://fonts.google.com/specimen/Pixelify+Sans) and [Inter](https://rsms.me/inter/) under the SIL Open Font License. See [`licenses/`](licenses).

---

<div align="center">

Made by [Layfate](https://github.com/Layfate)

If you enjoy Tinybit, consider giving the repo a ⭐

</div>
