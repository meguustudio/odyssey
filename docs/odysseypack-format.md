# `.odysseypack` Format Guide (Schema `v2.0`)

Odyssey imports homebrew expansions and translation overlays offline using `.odysseypack` files. Each file is a standard ZIP archive containing a `manifest.json` file and one or more category JSON files.

## Safety and Validation Limits

When you import an archive via Settings > Content packs > Import .odysseypack, Odyssey checks the ZIP stream before writing any files:

- Total uncompressed size must not exceed `10 MB`.
- Each individual entry must not exceed `5 MB`.
- Archives may contain up to `64` entries.
- Paths must be relative. Entries containing `..`, `.`, absolute paths, Windows drive letters, or null bytes are rejected.
- `manifest.json` can sit at the archive root or inside one top-level folder (for example, `my_pack/manifest.json`).
- `rulesetVersion` must match the installed core ruleset (`"srd-5.2.1"`).
- `packId` must match `^[a-zA-Z0-9._-]{1,64}$`. Custom packs cannot use `packType: "CORE_RULESET"`.

## Supported Pack Types

| `packType` | Purpose | Merge behavior |
| :--- | :--- | :--- |
| `HOMEBREW_EXPANSION` | Adds new entries or overrides existing ones by ID | Loaded on top of the built-in core pack in installed order. Include only the category files you modify. |
| `LOCALE_OVERLAY` | Translates or overrides display text without changing mechanics | Maps entity IDs to partial text fields (`name`, `description`, `summary`, etc.). Omitted or `null` fields fall back to the base entry. |

## Manifest Schema (`manifest.json`)

```json
{
  "schemaVersion": "2.0",
  "packId": "pack_homebrew_ember",
  "packType": "HOMEBREW_EXPANSION",
  "rulesetVersion": "srd-5.2.1",
  "locale": "en",
  "name": "Ember Grimoire",
  "version": "1.0.0",
  "author": "Your Name",
  "license": "CC-BY-4.0",
  "attribution": "Original homebrew content by Your Name.",
  "dependencies": [],
  "files": {
    "spells": "spells.json",
    "monsters": "monsters.json"
  }
}
```

### Valid `files` Keys

Declare only the keys included in your archive:

- `classes` (`List<ClassDef>`)
- `species` (`List<SpeciesDef>`)
- `backgrounds` (`List<BackgroundDef>`)
- `feats` (`List<FeatDef>`)
- `equipment` (`EquipmentCatalog`: `weapons`, `armor`, `consumables`, `gear`, `tools`)
- `magicItems` (`List<MagicItemDef>`)
- `spells` (`List<SpellDef>`)
- `monsters` (`List<MonsterDef>`)
- `glossary` (`List<GlossaryEntry>`)

Prefix custom entity IDs with your own namespace (for example, `ember:spell.ash_veil` or `ember:monster.cinder_hound`) to avoid unintended collisions with `srd:*` entries.

## Minimal Example: Homebrew Expansion

Folder layout before zipping:

```text
ember_grimoire/
├── manifest.json
└── spells.json
```

`spells.json`:

```json
[
  {
    "id": "ember:spell.ash_veil",
    "name": "Ash Veil",
    "level": 2,
    "school": "ILLUSION",
    "classes": ["srd:class.wizard", "srd:class.sorcerer"],
    "castingTimeText": "1 Action",
    "rangeText": "30 feet",
    "componentsText": "V, S",
    "durationText": "Concentration, up to 1 minute",
    "concentration": true,
    "ritual": false,
    "description": "A swirling curtain of drifting ash surrounds you in a 10-foot radius, lightly obscuring the area until the spell ends.",
    "summary": "Surround yourself with lightly obscuring ash."
  }
]
```

Tabletop-only homebrew entries do not need a `combatSpec` object. They appear directly in the Compendium, Character Builder, Live Character Sheet, and Pocket DM tracker.

## Minimal Example: Locale Overlay

`manifest.json`:

```json
{
  "schemaVersion": "2.0",
  "packId": "pack_locale_id_sample",
  "packType": "LOCALE_OVERLAY",
  "rulesetVersion": "srd-5.2.1",
  "locale": "id",
  "name": "Indonesian Sample Overlay",
  "version": "1.0.0",
  "author": "Community Translator",
  "license": "CC-BY-4.0",
  "attribution": "Community translation overlay.",
  "files": {
    "spells": "spells.json"
  }
}
```

`spells.json`:

```json
{
  "srd:spell.fireball": {
    "name": "Bola Api",
    "summary": "Ledakan api 8d6 dalam bola radius 20 kaki (DEX save setengah)."
  }
}
```

## Packaging and Installing

1. Zip `manifest.json` and your JSON files into a standard `.zip` archive.
2. Rename the file extension to `.odysseypack` (for example, `ember_grimoire.odysseypack`).
3. Copy the file to your Android device and open Odyssey.
4. Go to Settings > Content packs > Import .odysseypack and choose the file.
5. Toggle installed packs on or off anytime. Removing a pack keeps existing saved tabletop characters intact.

## Content and Licensing Notice

Only package original work or material you have the right to distribute, such as CC-BY-4.0 SRD 5.2.1 derivatives. Include accurate license and attribution text in `manifest.json`.
