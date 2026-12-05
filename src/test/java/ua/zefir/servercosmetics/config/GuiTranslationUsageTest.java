package ua.zefir.servercosmetics.config;

import static org.junit.jupiter.api.Assertions.*;

import blue.endless.jankson.JsonArray;
import blue.endless.jankson.JsonElement;
import blue.endless.jankson.JsonObject;
import blue.endless.jankson.JsonPrimitive;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class GuiTranslationUsageTest {
  @BeforeAll
  static void configureLoader() throws Exception {
    if (net.fabricmc.loader.impl.launch.FabricLauncherBase.getLauncher() == null)
      new net.fabricmc.loader.impl.launch.knot.Knot(net.fabricmc.api.EnvType.SERVER);
    var configDir = FabricLoaderImpl.class.getDeclaredField("configDir");
    configDir.setAccessible(true);
    configDir.set(FabricLoaderImpl.INSTANCE, Path.of("build", "test-config"));
  }

  @Test
  void guiCatalogCoversConfiguredSharedKeysAndDistinctFlatTitles() throws Exception {
    Set<String> references = new HashSet<>();
    collect(
        Json5ConfigStore.toObject(new CosmeticsGuiConfig(), Path.of("cosmetics.json5")),
        references);
    collect(
        Json5ConfigStore.toObject(new ItemSkinsGuiConfig(), Path.of("items.json5")), references);
    references.removeIf(key -> !key.startsWith("servercosmetics.gui."));
    // The numbered preset item title is rendered directly rather than configured.
    references.add("servercosmetics.gui.preset.name");
    for (String locale : Set.of("en_us", "uk_ua")) {
      JsonObject catalog =
          Json5ConfigStore.loadObject(
              Path.of("src/main/resources/assets/servercosmetics/lang/" + locale + ".json"));
      Set<String> guiKeys = new HashSet<>(catalog.keySet());
      guiKeys.removeIf(key -> !key.startsWith("servercosmetics.gui."));
      assertFalse(
          guiKeys.stream()
              .anyMatch(
                  key ->
                      key.startsWith("servercosmetics.gui.cosmetics.")
                          || key.startsWith("servercosmetics.gui.item_skins.")),
          "Shared GUI text must not be split into per-menu branches");
      assertEquals(references, guiKeys, "Unused or missing GUI translations in " + locale);
    }
  }

  @Test
  void obsoleteNavigationMessagesAreAbsentAndNotRegenerated(
      @org.junit.jupiter.api.io.TempDir Path directory) throws Exception {
    JsonObject defaults =
        Json5ConfigStore.toObject(new CosmeticsGuiConfig.Messages(), Path.of("messages.json5"));
    assertFalse(defaults.containsKey("previousPage"));
    assertFalse(defaults.containsKey("nextPage"));
    Path file = directory.resolve("CosmeticsGUI.json5");
    Json5ConfigStore.load(file, CosmeticsGuiConfig.class, CosmeticsGuiConfig::new);
    var messages = (JsonObject) Json5ConfigStore.loadObject(file).get("messages");
    assertFalse(messages.containsKey("previousPage"));
    assertFalse(messages.containsKey("nextPage"));
    for (String locale : Set.of("en_us", "uk_ua")) {
      var catalog =
          Json5ConfigStore.loadObject(
              Path.of("src/main/resources/assets/servercosmetics/lang/" + locale + ".json"));
      assertFalse(catalog.containsKey("servercosmetics.gui.previous_page"));
      assertFalse(catalog.containsKey("servercosmetics.gui.next_page"));
    }
  }

  @Test
  void colorControlLabelsDescribeTheSaturationTheyModify() throws Exception {
    var config = new CosmeticsGuiConfig();
    for (String locale : Set.of("en_us", "uk_ua")) {
      var catalog =
          Json5ConfigStore.loadObject(
              Path.of("src/main/resources/assets/servercosmetics/lang/" + locale + ".json"));
      String expectedWord = locale.equals("en_us") ? "saturation" : "насиченість";
      for (ButtonConfig button :
          java.util.List.of(config.buttons.decreaseBrightness, config.buttons.increaseBrightness)) {
        Set<String> keys = new HashSet<>();
        collect(new JsonPrimitive(button.name), keys);
        String text = catalog.get(String.class, keys.iterator().next());
        assertTrue(text.toLowerCase(java.util.Locale.ROOT).contains(expectedWord), text);
      }
    }
  }

  @Test
  void unsupportedGuiFieldsAreIgnoredByTheRuntimeConfigurationSchema() {
    JsonObject messages = new JsonObject();
    messages.put("unlocked", new JsonPrimitive("<lang 'servercosmetics.gui.unlocked'>"));
    messages.put("noPreviousPage", new JsonPrimitive("<lang 'obsolete.previous'>"));
    JsonObject search = new JsonObject();
    search.put("name", new JsonPrimitive("<lang 'obsolete.search'>"));
    JsonObject buttons = new JsonObject();
    buttons.put("search", search);
    buttons.put("pageIndicator", search);
    buttons.put("unavailable", search);
    JsonObject input = new JsonObject();
    input.put("messages", messages);
    input.put("buttons", buttons);
    input.put("pageIndicatorEnabled", new JsonPrimitive(true));
    for (Class<?> type : Set.of(CosmeticsGuiConfig.class, ItemSkinsGuiConfig.class)) {
      Object runtime = Json5ConfigStore.fromObject(input, type);
      Set<String> references = new HashSet<>();
      var serialized = Json5ConfigStore.toObject(runtime, Path.of("gui.json5"));
      assertFalse(serialized.containsKey("pageIndicatorEnabled"));
      collect(serialized, references);
      assertFalse(references.contains("obsolete.previous"));
      assertFalse(references.contains("obsolete.search"));
      assertTrue(references.contains("servercosmetics.gui.unlocked"));
    }
  }

  private static void collect(JsonElement element, Set<String> references) {
    if (element instanceof JsonObject object) {
      object.values().forEach(child -> collect(child, references));
    } else if (element instanceof JsonArray array) {
      array.forEach(child -> collect(child, references));
    } else if (element instanceof JsonPrimitive primitive && primitive.asString() != null) {
      var matcher =
          Pattern.compile("<lang ['\"]?([A-Za-z0-9_.:/-]+)").matcher(primitive.asString());
      while (matcher.find()) references.add(matcher.group(1));
    }
  }
}
