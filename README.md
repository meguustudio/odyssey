# Odyssey

Offline Android companion for fifth edition tabletop roleplaying built on the System Reference Document 5.2.1 (`CC-BY-4.0`), by Meguustudio.

Odyssey includes an offline SRD 5.2.1 compendium, Level 1 to 20 character sheets with custom entry forms, a Pocket DM encounter tracker, and a Level 1 to 5 combat test arena for all 12 core classes. It does not request internet permission and contains no trackers, ads, or proprietary SDKs.

## Features

- SRD 5.2.1 compendium with search, filters, and bookmarks across 339 spells, 330 monsters and animals, 258 magic items, 12 classes (Levels 1 to 20), 9 species, 4 backgrounds, 19 feats, 180 equipment items (weapons, armor, consumables, gear, tools), and 218 rules glossary entries.
- Character builder and live sheet for Levels 1 to 20 across all 12 core classes and imported homebrew. Includes Combat, Spells, Features, and Gear tabs, tap-to-roll checks, saves, and attacks with a math breakdown log, Short and Long Rest tracking, Death Saving Throws, Attunement, and forms for adding custom weapons, rest-tracked features, and spells directly on the sheet.
- Pocket DM tracker for building encounters from saved characters and SRD or homebrew monsters, calculating SRD 5.2.1 encounter XP budgets (Low, Moderate, High), rolling and stepping through initiative, tracking HP, Temporary HP, conditions, and concentration checks, and rolling attacks from inline monster stat blocks.
- Delve Arena for Levels 1 to 5 across all 12 classes, with zone-based combat (Engaged, Near, Far, and terrain tags), Weapon Masteries, Unarmed Strikes (Damage, Grapple, Shove), combat interrupts, a random hero generator, and a Turn Coach. You can copy any Level 1 to 5 tabletop character into the arena without modifying your saved sheet's HP or spell slots.
- Custom content packs (`.odysseypack`) imported offline through Android's system file picker with no storage permissions. See [docs/odysseypack-format.md](docs/odysseypack-format.md).
- Dark Obsidian and Light Parchment themes (or follow the system setting) with system font scaling support.

## Screenshots

| Landing Hub (Dark) | Compendium (Dark) | Spell Detail (Light) |
| :---: | :---: | :---: |
| ![Landing Hub](fastlane/metadata/android/en-US/images/phoneScreenshots/1_hub_dark.png) | ![Compendium](fastlane/metadata/android/en-US/images/phoneScreenshots/2_compendium_dark.png) | ![Spell Detail](fastlane/metadata/android/en-US/images/phoneScreenshots/3_spell_detail_light.png) |

| Live Character Sheet (Dark) | Pocket DM (Dark) | Delve Arena (Light) |
| :---: | :---: | :---: |
| ![Live Character Sheet](fastlane/metadata/android/en-US/images/phoneScreenshots/4_character_sheet_dark.png) | ![Pocket DM](fastlane/metadata/android/en-US/images/phoneScreenshots/5_pocket_dm_dark.png) | ![Delve Arena](fastlane/metadata/android/en-US/images/phoneScreenshots/6_delve_arena_light.png) |

## Installation

Download the signed `odyssey-v1.0.0-release.apk` and `SHA256SUMS.txt` from [GitHub Releases](https://github.com/meguustudio/odyssey/releases). Verify the checksum and signing certificate fingerprint listed in [SECURITY.md](SECURITY.md).

Fastlane metadata and unsigned reproducible Gradle build settings for F-Droid and IzzyOnDroid live under `fastlane/metadata/android/en-US/`.

## Architecture

- `:core-engine` (pure Kotlin/JVM) has no Android dependencies and no `java.*` imports in domain logic. It contains the seeded d20 dice engine, Schema `v2.0` pack loader, validator, and merger, Level 1 to 20 character math, Pocket DM engine, compendium search index, and zone combat state machine.
- `content-packs/` stores modular Schema `v2.0` JSON data separately from engine logic. It ships `pack_srd_5_2_1_core` (`rulesetVersion: "srd-5.2.1"`, `CC-BY-4.0`).
- `:app` (Android Native, Kotlin and Jetpack Compose Material 3) targets `minSdk 26` and `targetSdk 36`, with edge-to-edge UI, bundled SIL OFL 1.1 fonts (`Literata`, `Inter`, `JetBrains Mono`), local atomic JSON storage, and English strings in `values/strings.xml` ready for translation.

## Build and Test

Requires JDK 17 and Android SDK (`compileSdk 36`, `minSdk 26`).

```bash
# Run pure JVM engine and SRD pack integrity tests
./gradlew :core-engine:test

# Run Android unit tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug

# Build minified release APK (unsigned by default for reproducible FOSS builds)
./gradlew :app:assembleRelease
```

To sign local release builds, add an untracked `keystore.properties` file in the repository root with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`. Without it, `:app:assembleRelease` builds unsigned.

## Licensing and Attribution

- Application and engine source code (`core-engine/`, `app/`) is licensed under GNU General Public License v3.0 or later (`GPL-3.0-or-later`). See [LICENSE](LICENSE).
- The SRD 5.2.1 core content pack (`content-packs/pack_srd_5_2_1_core/`) is licensed under Creative Commons Attribution 4.0 International (`CC-BY-4.0`). See [NOTICE](NOTICE).
- Bundled fonts (`app/src/main/res/font/`) are `Literata`, `Inter`, and `JetBrains Mono` under the SIL Open Font License 1.1 (`OFL-1.1`). See [NOTICE](NOTICE).
- The Meguustudio name, Odyssey name, and emblem remain trademarks of Meguustudio. Unofficial forks should rebrand clearly so users can distinguish them from official signed builds.

> *This work includes material from the System Reference Document 5.2.1 (“SRD 5.2.1”) by Wizards of the Coast LLC, available at https://www.dndbeyond.com/srd. The SRD 5.2.1 is licensed under the Creative Commons Attribution 4.0 International License, available at https://creativecommons.org/licenses/by/4.0/legalcode.*

## Support

Odyssey is free and open source. Optional tips help cover maintenance and future ruleset packs:

- [GitHub Sponsors](https://github.com/sponsors/meguustudio)
- [SociaBuzz](https://sociabuzz.com/meguustudio/tribe)
