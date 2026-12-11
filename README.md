# Tinybit

> Turn your world into loot.

Point the camera at anything real and Tinybit turns it into a hand-made-looking pixel-art item
(32×32 or 64×64), names it, rolls a rarity from Common to UR and puts it on a pixel card. Keep it or
sell it for coins. Android only, offline, no account.

## Build

```
gradlew assembleDebug          # APK in app/build/outputs/apk/debug
gradlew testDebugUnitTest      # pixel engine, rarity, catalog tests (desktop JVM)
```

## Layout

| Package | What it holds |
|---|---|
| `engine` | Plain Kotlin, no Android types: `PixelEngine` (photo → sprite), `MaskOps` + `FallbackSegmenter`, `Palette` (OKLab k-means, hue-shifted ramps), `Rarity` / `RarityEngine` / `PHash`, `Catalog` (labels → category and name), `CardArt` (48×60 card background, frame, sparkles, card back), `Premades` (shop items drawn as shapes, then run through the engine), `Market` (NPC traders, listings, how likely a trader accepts), `Avatars` (player and trader pictures, with glasses, cap, beard and bow accessories) |
| `game` | Levels and coloured ranks, daily and weekly quests, achievements, collection sets |
| `data` | Room (`items`, `scan_log`, `trade_offers`; v1 → v2 is an auto-migration), DataStore (`PlayerStore`: coins, XP, quests, shop, settings), `GameRepository` |
| `scan` | `ScanPipeline` (ML Kit subject segmentation + image labeling → engine → rarity), bitmap I/O |
| `audio` | `Sfx`: 8-bit sounds synthesised in code |
| `ui` | Compose: theme, `ItemCard`, pixel components, screens, navigation, share card |

## Pipeline

CameraX photo (or gallery) → ML Kit cut-out mask and label (on-device, Play services; the border-colour
`FallbackSegmenter` stands in until the models are installed) → complexity score picks 32 or 64
(animals, plants, buildings, vehicles and scenes are always 64) → `PixelEngine` → rarity seeded by
`pHash xor day` → Reveal → Keep (Room) or Sell (coins). A photo already kept or sold today
(pHash within 8 bits) gives no reward.

## Marketplace

Every two hours five NPC traders (out of ten, each with a name, picture and favourite category) list
one premade item each, rarer on average than the shop. The player offers up to four items; they are
locked (`items.lockedBy`) until the trader answers. The answer is rolled when the offer is sent, from
the offer's value against the listing's (items in the trader's favourite category count 30% extra,
and each trader is more or less fussy), and shown after 1 to 9 minutes depending on rarity. Accepted:
the offered items are gone and the listing joins the inventory. Declined or taken back: the items unlock.

## Tuning the pixel engine without a phone

`PixelEngineTest.real_photos_on_cards` converts every JPG/PNG in a folder and writes previews to
`app/build/pixel-out` (`cards.png`, `sprite-*.png`). Point it at your photos with:

```
set TINYBIT_SAMPLES=C:\path\to\photos
gradlew testDebugUnitTest
```

Files named `scene*` are converted as scenes; `cat*` and `plant*` are forced to 64×64.

## Credits

- Icons: [pixelarticons](https://github.com/halfmage/pixelarticons) (MIT), via Icones / Iconify.
- Fonts: Pixelify Sans and Inter (SIL Open Font License, see `licenses/`).
