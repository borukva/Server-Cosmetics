package ua.zefir.servercosmetics.config;

import static org.junit.jupiter.api.Assertions.*;

import blue.endless.jankson.JsonArray;
import blue.endless.jankson.JsonElement;
import blue.endless.jankson.JsonObject;
import blue.endless.jankson.JsonPrimitive;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class TranslationResourcesTest {
  private static final Path RESOURCES = Path.of("src/main/resources");
  private static final Path DEMOS = RESOURCES.resolve("assets/servercosmetics/demo-configs");

  @Test
  void everyDemoNameAndNonblankLoreLineCanBeTranslated() throws Exception {
    try (var paths = Files.walk(DEMOS)) {
      for (Path path : paths.filter(p -> p.toString().endsWith(".json5")).toList()) {
        JsonObject definition = Json5ConfigStore.loadObject(path);
        assertTrue(
            definition.get(String.class, "displayName").startsWith("<lang "), path.toString());
        if (definition.get("lore") instanceof JsonArray lore) {
          for (var line : lore) {
            String text = ((JsonPrimitive) line).asString();
            assertTrue(text.isBlank() || text.startsWith("<lang "), path.toString());
          }
        }
      }
    }
  }

  @Test
  void bothLanguagesCoverDefaultsAndDemosWithMatchingArguments() throws Exception {
    var english = language("en_us");
    var ukrainian = language("uk_ua");
    assertEquals(english.keySet(), ukrainian.keySet());
    for (String key : english.keySet()) {
      assertEquals(
          placeholders(english.get(String.class, key)),
          placeholders(ukrainian.get(String.class, key)),
          key);
      assertFalse(
          english.get(String.class, key).contains("<"),
          "Use vanilla formatting, not unparsed tags: " + key);
    }
    assertReferences(
        Json5ConfigStore.toObject(new CosmeticsGuiConfig.Messages(), Path.of("messages.json5")),
        english);
    assertReferences(
        Json5ConfigStore.toObject(new CosmeticsGuiConfig.Buttons(), Path.of("buttons.json5")),
        english);
    assertReferences(
        Json5ConfigStore.toObject(new CosmeticsGuiConfig.EquipmentSlots(), Path.of("slots.json5")),
        english);
    assertReferences(
        Json5ConfigStore.toObject(
            new CosmeticsGuiConfig.ColorPickerSettings(), Path.of("color.json5")),
        english);
    assertReferences(
        Json5ConfigStore.toObject(new CosmeticsGuiConfig.ColorInput(), Path.of("input.json5")),
        english);
    assertReferences(
        Json5ConfigStore.toObject(new ItemSkinsGuiConfig.Buttons(), Path.of("items.json5")),
        english);
    assertReferences(
        Json5ConfigStore.toObject(new MainConfig.Messages(), Path.of("reload.json5")), english);
    try (var paths = Files.walk(DEMOS)) {
      for (Path path : paths.filter(p -> p.toString().endsWith(".json5")).toList()) {
        assertReferences(Json5ConfigStore.loadObject(path), english);
      }
    }
  }

  private static JsonObject language(String code) throws Exception {
    return Json5ConfigStore.loadObject(
        RESOURCES.resolve("assets/servercosmetics/lang/" + code + ".json"));
  }

  private static List<String> placeholders(String text) {
    var matcher = Pattern.compile("%(?:\\d+\\$)?[sd]").matcher(text);
    List<String> result = new ArrayList<>();
    while (matcher.find()) result.add(matcher.group());
    return result;
  }

  private static void assertReferences(JsonElement value, JsonObject language) {
    if (value instanceof JsonObject object) {
      object.values().forEach(v -> assertReferences(v, language));
    } else if (value instanceof JsonArray array) {
      array.forEach(v -> assertReferences(v, language));
    } else if (value instanceof JsonPrimitive primitive && primitive.asString() != null) {
      String text = primitive.asString();
      var keys = Pattern.compile("<lang ['\"]?([A-Za-z0-9_.:/-]+)").matcher(text);
      while (keys.find()) assertTrue(language.containsKey(keys.group(1)), text);
    }
  }
}
