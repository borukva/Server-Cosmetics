TODO: Update docs to 1.21.10
# Adding Cosmetics and Skins

Cosmetics and item skins are defined as JSON5 files inside the `ServerCosmetics/` config directory. The filename (minus `.json5`) becomes the cosmetic/skin ID, which is used to reference its texture and model.

## Cosmetic Types

| Type                                                                                            | Description                                    | Base Item                                                                                 |
|-------------------------------------------------------------------------------------------------|------------------------------------------------|-------------------------------------------------------------------------------------------|
| `HAT`                                                                                           | A hat cosmetic rendered on the head slot       | Can be specified via `material` (e.g. `minecraft:paper`, `minecraft:leather_horse_armor`) |
| `BODY_COSMETIC`                                                                                 | A body cosmetic rendered as a passenger entity | Can be specified via `material`                                                           |
| `HELMET`, `CHESTPLATE`, `LEGGINGS`, `BOOTS`                                                     | Armor cosmetic — helmet                        | Automatically uses chain mail                                                             |
| `CHESTPLATE_BODY_COSMETIC`,`LEGGINGS_BODY_COSMETIC`, `BOOTS_BODY_COSMETIC`, `HAT_BODY_COSMETIC` | Body cosmetic occupying armor slots            | Automatically determined by type                                                          |
| _(no `type` field)_                                                                             | Item skin                                      | Specified via `material` (can be a list)                                                  |

## Cosmetic sorting groups

Set the optional `sortGroup` field to the same value on cosmetics that should appear together:

```json5
// Each piece of an armor set:
{
  sortGroup: "elf",
}
```

```json5
// Each hat in a themed collection:
{
  sortGroup: "christmas_hats",
}
```

Groups apply in the cosmetics menu's **Default** sort mode, with or without a selected equipment slot. **Name** and **Recent** sorting are unchanged. Item skins are unaffected.

The group's priority is the lowest nonzero `sortingPriority` among all its cosmetics, even when some are filtered out. A group with only zero priorities appears last. Inside a group, cosmetics are ordered by equipment slot (head, chest, legs, feet, body), then their own priority, then ID. Hats in the same group therefore follow their own priorities. No unique priority ranges are needed for different sets.

Ungrouped cosmetics retain their own priority; equal priorities are ordered deterministically by ID. Group ties are ordered by the case-sensitive group ID, with groups before ungrouped cosmetics at the same priority. One cosmetic can belong to only one group. Missing or blank `sortGroup` means no group; surrounding whitespace is trimmed. Groups may continue onto the next page.

Configure the slot order in `CosmeticsGUI.json5` with `sortSlotOrder`
(default: `["HAT", "CHESTPLATE", "LEGGINGS", "BOOTS", "BODY_COSMETIC"]`).
Helmet and body-cosmetic variants use their equipped slot. Unlisted slots sort last.

## Hats

**File: `ServerCosmetics/Cosmetics/hats/top_hat.json5`**
```json5
{
  type: "HAT",
  dyeable: true,
  "displayName": "&bFancy Paintable Hat",
  permission: "cosmetics.hat.top_hat",
}
```

**File: `ServerCosmetics/Cosmetics/hats/shogun.json5`**
```json5
{
  type: "HAT",
  material: "PAPER", // Short form without namespace defaults to minecraft:
  "displayName": "&bShogun",
  sortingPriority: 1, // Lower priority number = sorted first. Default 0 means no sorting (appears last).
  lore: ["Some description"],
  permission: "cosmetics.hat.shogun",
}
```

### Fields

- `type` (required): Must be `HAT` for hat cosmetics.
- `material`: The base Minecraft item for non-dyeable hats. You can omit the `minecraft:` prefix.
- `displayName` (string): Name shown in the GUI. Supports QuickText tags and legacy color codes (see [Formatting](Formatting.md)).
- `lore` (list of strings, optional): Description lines shown in the GUI.
- `sortingPriority` (integer, optional): Lower values are sorted first. `0` (default) pushes items to the end.
- `permission` (required): Permission node required to equip this cosmetic.

### Paintable hats

Set `dyeable: true` to open the color picker when a player selects the hat in the GUI or receives it via `/wearcosmetic`. Dyeable hats use `minecraft:leather_horse_armor` automatically, even if an existing config specifies another material. Non-dyeable hats are equipped immediately.

## Armor Cosmetics

Armor cosmetics ride on vanilla chainmail armor items using `ArmorTrim` overlays. Because of this, **you do not specify `material`** — it is automatically set to the corresponding chainmail armor piece.

**File: `ServerCosmetics/Cosmetics/armor/flamebringer_helmet.json5`**
```json5
{
  type: "HELMET",
  "displayName": "<color #FF5555>Flame Bringer",
  lore: ["<white>Author: <blue>Myllyd_Ogoy"],
  permission: "cosmetics.armor.flamebringer",
}
```

### Texture naming convention

For a cosmetic set named `flamebringer`, you need these texture files:

```
ServerCosmetics/Assets/textures/armor/
├── flamebringer_helmet.png        (helmet icon)
├── flamebringer_chestplate.png     (chestplate icon)
├── flamebringer_leggings.png       (leggings icon)
├── flamebringer_boots.png          (boots icon)
├── flamebringer_layer_1.png        (armor on body — upper)
└── flamebringer_layer_2.png        (armor on body — lower/legs)
```

The `_layer_1` / `_layer_2` textures are used as trim pattern textures on chainmail armor. Config filenames must follow: `<name>_<armortype>.json5` (e.g. `flamebringer_helmet.json5`.

### Armor types

`HELMET`, `CHESTPLATE`, `LEGGINGS`, `BOOTS` — each requires its own `.json5` file.

## Body Cosmetics

Body cosmetics are rendered as invisible passenger entities on the player. When `dyeable: true`, they also use `minecraft:leather_horse_armor` automatically.

**File: `ServerCosmetics/Cosmetics/body/body_cosmetic.json5`**
```json5
{
  type: "BODY_COSMETIC",
  material: "PAPER",
  "displayName": "<blue>Body cosmetic",
  lore: ["Some description"],

  // Body cosmetic model options (all default to false)
  isMirrored: true, // Mirror the model (flip 180° on Y axis)
  autoAlignment: true, // Auto-position the model on the player body
  offsetWhenSneaking: true, // Apply a Y-offset when player is sneaking
  autoscale: true, // Auto-scale the model to fit the player

  rendering: {
    normal: {
      rotation: [0, -180, 0],
      translation: [0, -56.5, 2.15],
    },
    sneaking: {
      rotation: [-28, -180, 0],
      translation: [0, -56.5, 4.15],
    },
    scale: [1.45, 1.45, 1.45],
  },
  permission: "cosmetics.body.body_cosmetic",
}
```

### Body cosmetic sub-types

- `BODY_COSMETIC` — standalone body cosmetic (no armor slot)
- `HAT_BODY_COSMETIC` — body cosmetic that occupies the hat slot
- `CHESTPLATE_BODY_COSMETIC` — body cosmetic that occupies the chestplate slot
- `LEGGINGS_BODY_COSMETIC` — body cosmetic that occupies the leggings slot
- `BOOTS_BODY_COSMETIC` — body cosmetic that occupies the boots slot

### Sneaking models

Body cosmetics use a generated model with the `_sneaking` suffix. For `body_cosmetic.json5`, the generated resource-pack paths are:

```
ServerCosmetics/Assets/models/item/
├── body_cosmetic.json             (standing model)
└── body_cosmetic_sneaking.json     (sneaking model)
```

The sneaking model is generated from the standing model. The `rendering` vectors override the legacy `isMirrored`, `autoAlignment`, and `autoscale` transforms; use an empty vector to disable an inherited transform.

## Item Skins

Item skins override the appearance of vanilla items (like swords, axes, etc.) for players who have the skin equipped. Unlike cosmetics, item skins do **not** have a `type` field.

**File: `ServerCosmetics/ItemSkins/swords/sword_ruby.json5`**
```json5
{
  material: "netherite_sword", // Can be a single item or a list (see below)
  "displayName": "&dRuby Sword",
  permission: "itemskins.sword.sword_ruby",
}
```

### Multi-material skins

A single skin can apply to multiple item types:

```json5
{
  material: ["minecraft:diamond_sword", "minecraft:netherite_sword"],
  "displayName": "&cFlaming Sword Skin",
  lore: ["A Sword", "", "<red>Makes your sword hot!"],
  permission: "servercosmetics.skin.flaming_sword",
}
```

When `material` is a list, each material gets its own internal ID (`<filename>_<material>`), e.g. `flaming_sword_minecraft:diamond_sword`. Textures/models must match each generated ID.

### Fields

- `material` (required): The Minecraft item ID(s) this skin applies to. Can be a string or a list.
- `displayName` (string): Name shown in the Item Skins GUI.
- `lore` (list of strings, optional): Description lines.
- `sortingPriority` (integer, optional): Lower values sorted first.
- `permission` (required): Permission node required to use this skin.

## Adding Textures and Models

ServerCosmetics uses Polymer to generate a server-side resource pack. Custom textures and models are placed in the `Assets/` directory.

### Directory structure

```
ServerCosmetics/Assets/
├── textures/
│   ├── item/            # Standard item textures (placed here by default)
│   ├── item/armor/      # Armor icon textures (*_helmet.png, *_chestplate.png, etc.)
│   ├── hats/            # Hat textures
│   ├── body/            # Body cosmetic textures
│   ├── swords/          # Sword skin textures
│   ├── axes/            # Axe skin textures
│   └── ui/              # GUI background textures
├── models/
│   ├── item/            # Standard item models (placed here by default)
│   ├── item/armor/      # Armor item models
│   ├── hats/            # Hat models
│   ├── body/            # Body cosmetic models
│   ├── swords/          # Sword skin models
│   ├── axes/            # Axe skin models
│   └── ui/              # GUI button models
```

Files can technically be placed in any subdirectory of `Assets/` — the mod scans recursively for `.png`, `.json`, and `.mcmeta` files and routes them to the correct resource pack path based on their filename pattern.

### Filename routing rules

| Filename pattern                                                    | Resource pack target path                                                                           |
|---------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------|
| `*_helmet.png`, `*_chestplate.png`, `*_leggings.png`, `*_boots.png` | `assets/servercosmetics/textures/item/armor/`                                                       |
| `*_layer_1.png`                                                     | `assets/servercosmetics/textures/trims/models/armor/` (renamed to `<name>_<material>.png`)          |
| `*_layer_2.png`                                                     | `assets/servercosmetics/textures/trims/models/armor/` (renamed to `<name>_leggings_<material>.png`) |
| Other `.png`                                                        | `assets/servercosmetics/textures/item/`                                                             |
| `.json` (body cosmetic)                                             | Processed to generate standing + sneaking variants                                                  |
| `.json` (other)                                                     | `assets/servercosmetics/models/item/`                                                               |
| `.mcmeta`                                                           | `assets/servercosmetics/textures/item/`                                                             |

### Texture/model naming

The cosmetic/skin ID (JSON5 filename without `.json5`) must match the texture and model filenames. For example:
- `top_hat.json5` expects `top_hat.png` and `top_hat.json` in the Asset directories.
- Armor set `flamebringer_helmet.json5` expects `flamebringer_helmet.png`, plus the shared `flamebringer_layer_1.png` / `flamebringer_layer_2.png`.

### Model JSON format

Item models must reference textures using the `servercosmetics:item/<id>` path:

```json
{
  "textures": {
    "0": "servercosmetics:item/cool_hat"
  }
}
```

Animations are also supported (via `.mcmeta` files alongside textures).

### Button textures

GUI buttons defined in config with a `textureName` property will look for a corresponding model at `assets/servercosmetics/models/item/<textureName>.json`. The built-in button textures (`next`, `previous`, `remove`, `paint_button`) are provided by the demo assets.

## Polymer Autohost

To automatically serve the resource pack to players, see the [Official Polymer Documentation](https://polymer.pb4.eu/latest/user/resource-pack-hosting/).
