package ua.zefir.servercosmetics.config;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LanguageAssetRoutingTest {
  @TempDir Path assets;

  @Test
  void languageFilesArePackLanguagesNeverItemModels() throws Exception {
    Files.createDirectories(assets.resolve("lang/nested"));
    Files.createDirectories(assets.resolve("models"));
    Files.createDirectories(assets.resolve("textures"));
    Files.writeString(assets.resolve("lang/en_us.json"), "{\"test.name\":\"Override\"}");
    Files.writeString(assets.resolve("lang/nested/not_a_model.json"), "{}");
    Files.writeString(
        assets.resolve("models/probe.json"), "{\"parent\":\"minecraft:item/generated\"}");
    byte[] png = new byte[] {1, 2, 3};
    Files.write(assets.resolve("textures/icon.png"), png);
    var output = new InMemoryResourcePackBuilder();
    ResourcePackAssetProcessor.processResourcePackAssets(assets, output);
    assertTrue(
        new String(output.get("assets/servercosmetics/lang/en_us.json"), StandardCharsets.UTF_8)
            .contains("Override"));
    assertTrue(output.containsKey("assets/servercosmetics/models/item/probe.json"));
    assertArrayEquals(png, output.get("assets/servercosmetics/textures/item/icon.png"));
    assertFalse(output.containsKey("assets/servercosmetics/models/item/en_us.json"));
    assertFalse(output.containsKey("assets/servercosmetics/models/item/not_a_model.json"));
  }

  @Test
  void packLanguagesKeepBundledKeysAndGenerateRussianFromAllFinalLocales() throws Exception {
    Files.createDirectories(assets.resolve("lang"));
    Files.writeString(
        assets.resolve("lang/en_us.json"),
        "{\"servercosmetics.type.hat\":\"Custom hat\",\"custom.en\":\"English\"}");
    Files.writeString(assets.resolve("lang/de_de.json"), "{\"custom.de\":\"Deutsch\"}");
    Files.writeString(assets.resolve("lang/ru_ru.json"), "{\"custom.ru\":\"Do not use\"}");
    var output = new InMemoryResourcePackBuilder();
    ResourcePackAssetProcessor.processResourcePackAssets(assets, output);
    var en = language(output, "en_us");
    assertEquals("Custom hat", en.get("servercosmetics.type.hat").getAsString());
    assertTrue(en.has("servercosmetics.gui.cosmetics_title"));
    assertEquals("English", en.get("custom.en").getAsString());
    assertEquals("Deutsch", language(output, "de_de").get("custom.de").getAsString());
    var russian = language(output, "ru_ru");
    java.util.Set<String> expected = new java.util.HashSet<>(en.keySet());
    expected.addAll(language(output, "uk_ua").keySet());
    expected.add("custom.de");
    assertEquals(expected, russian.keySet());
    assertTrue(
        russian.entrySet().stream()
            .allMatch(entry -> entry.getValue().getAsString().equals("СЛАВА УКРАЇНІ")));
    assertFalse(output.keySet().stream().anyMatch(path -> path.startsWith("assets/minecraft/")));
  }

  @Test
  void invalidLocalLanguagesDoNotEraseBundledEntriesOrStopOtherLanguages() throws Exception {
    Files.createDirectories(assets.resolve("lang"));
    Files.writeString(assets.resolve("lang/en_us.json"), "{\"servercosmetics.type.hat\":123}");
    Files.writeString(assets.resolve("lang/uk_ua.json"), "not json");
    Files.writeString(assets.resolve("lang/de_de.json"), "{\"custom.de\":\"Deutsch\"}");
    var output = new InMemoryResourcePackBuilder();
    ResourcePackAssetProcessor.processResourcePackAssets(assets, output);
    assertEquals("Hat", language(output, "en_us").get("servercosmetics.type.hat").getAsString());
    assertTrue(language(output, "uk_ua").has("servercosmetics.type.hat"));
    assertTrue(language(output, "ru_ru").has("custom.de"));
  }

  @Test
  void missingAssetsDirectoryStillIncludesBundledAndGeneratedLanguages() {
    var output = new InMemoryResourcePackBuilder();
    ResourcePackAssetProcessor.processResourcePackAssets(assets.resolve("missing"), output);
    assertEquals("Hat", language(output, "en_us").get("servercosmetics.type.hat").getAsString());
    assertTrue(language(output, "ru_ru").has("servercosmetics.type.hat"));
  }

  private static com.google.gson.JsonObject language(Map<String, byte[]> output, String locale) {
    byte[] data = output.get("assets/servercosmetics/lang/" + locale + ".json");
    assertNotNull(data, "Missing language " + locale);
    return com.google.gson.JsonParser.parseString(new String(data, StandardCharsets.UTF_8))
        .getAsJsonObject();
  }
}
