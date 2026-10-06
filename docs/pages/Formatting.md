TODO: Update docs to 1.21.10
# Formatting

Display names and lore use **QuickText** format (from [Placeholder API](https://placeholders.pb4.eu/user/quicktext/)), with legacy `&`/`§` color codes also supported. Both can be mixed in the same string.

## QuickText (primary format)

QuickText uses HTML-style tags. See the [full QuickText reference](https://placeholders.pb4.eu/user/quicktext/) for all available tags.

```json5
{
  // Named colors
  "displayName": "<blue>Colored</blue> and <green>like this</green>",

  // HEX colors
  "displayName": "<color #d24c9f>HEX color like this</color>",

  // Short form: <c> works as an alias for <color>
  "displayName": "<c #FF5555>Short HEX color</c>",

  // Decorations: <bold>/<b>, <italic>/<i>, <underline>, <strikethrough>/<st>, <obfuscated>/<obf>
  "displayName": "<bold>Important</bold>",

  // Gradients
  "displayName": "<gradient #ff0000 #0000ff>Gradient text</gradient>",

  // Rainbow
  "displayName": "<rainbow>Rainbow text</rainbow>",

  // Hover and click
  "displayName": "<hover 'Tooltip text!'><red>Hover me</red></hover>",
  "displayName": "<run_cmd '/cm'><yellow>Click to open cosmetics</yellow></run_cmd>",
}
```

## Legacy format (`&` and `§` codes)

Legacy `&` codes are automatically converted to `§` before QuickText parsing, so they can be freely mixed:

```json5
{
  // Legacy codes
  "displayName": "&f Color &c§lcan be§o like this",

  // Mixed — legacy and QuickText
  "displayName": "&f&n Underlined <red>and red</red> in one string",
}
```

Unicode escapes (`\uXXXX`) are also supported (e.g. `\u00a7` for `§`).

## Example configs

**`shogun.json5`** (cosmetic)
```json5
{
  type: "HAT",
  material: "PAPER",
  "displayName": "<blue>Shogun</blue>",
  sortingPriority: 1,
  lore: ["<yellow>Some description with <gradient #ff0 #f00>formatting</gradient></yellow>"],
  permission: "cosmetics.hat.shogun",
}
```

**`sword_ruby.json5`** (item skin)
```json5
{
  material: "netherite_sword",
  "displayName": "<color #d24c9f>Ruby Sword</color>",
  permission: "itemskins.sword.sword_ruby",
}
```

**Legacy YAML format** (converted to modern JSON5 fields during migration; `legacyMode` in `config.yml` enables legacy item-skin names and lore):
```yaml
type: HAT
cosmetic-item:
  material: PAPER
  display-name: "&bBeekeeper"
  lore: ["<blue>Some </blue> description & &bformatting"]
permission: cosmetics.helmet.beekeeper
```
