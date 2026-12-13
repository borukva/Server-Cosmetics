package ua.zefir.servercosmetics.migration;

import blue.endless.jankson.JsonObject;
import blue.endless.jankson.JsonPrimitive;
import java.util.IllegalFormatException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class CosmeticsGuiConfigMigration {
  private static final Pattern SUPPORTED_FORMAT = Pattern.compile("%%|%(?:\\d+\\$)?s");

  public static boolean migrate(JsonObject config) {
    if (config.getInt("configVersion", 0) >= 1) {
      return false;
    }
    migrateMessages(config);
    config.put("configVersion", new JsonPrimitive(1));
    return true;
  }

  private static void migrateMessages(JsonObject config) {
    if (!(config.get("messages") instanceof JsonObject messages)) return;
    var arguments =
        Map.of(
            "selectedSlot", List.of("slot"),
            "presetSlotNone", List.of("slot"),
            "presetSlotCosmetic", List.of("slot", "cosmetic"),
            "presetSlotUnknown", List.of("slot"),
            "typeFilterSpecific", List.of("type"));
    for (var entry : arguments.entrySet()) {
      String template = messages.get(String.class, entry.getKey());
      if (template == null || template.contains("${") || template.contains("<lang")) continue;
      if (SUPPORTED_FORMAT.matcher(template).replaceAll("").contains("%")) continue;
      Object[] placeholders = entry.getValue().stream().map(name -> "${" + name + "}").toArray();
      try {
        messages.put(
            entry.getKey(), new JsonPrimitive(String.format(Locale.ROOT, template, placeholders)));
      } catch (IllegalFormatException exception) {
        continue;
      }
    }
  }
}
