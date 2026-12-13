# Translations

## Add translations

Create a UTF-8 file at `config/ServerCosmetics/Assets/lang/<locale>.json`,
for example `en_us.json`. Use the same keys in each language. To override a
bundled translation, reuse its key in the file for that locale.
Polymer merges language entries, overriding matching bundled keys with local values.

```json
{
  "myserver.cosmetic.crown.name": "Crown",
  "myserver.gui.selected_slot": "Selected: %s"
}
```

## Use translations

Use `<lang 'key'>` in JSON5 text fields. Pass dynamic values after the key,
and use `%s` or indexed placeholders such as `%1$s` in the language JSON.
Put formatting tags in the JSON5 field.

```json5
{
  displayName: "<gold><lang 'myserver.cosmetic.crown.name'>",
  selectedSlot: "<yellow><lang 'myserver.gui.selected_slot' '${slot}'>",
}
```

- `selectedSlot`, `presetSlotNone`, `presetSlotUnknown`: `${slot}`.
- `presetSlotCosmetic`: `${slot}`, `${cosmetic}`.
- `typeFilterSpecific`: `${type}`.

Reload the relevant config after editing JSON5. After editing language files,
run `/polymer generate-pack` and distribute the updated resource pack.
Minecraft uses the language selected by each player.
