package ua.zefir.servercosmetics.config;

import static org.junit.jupiter.api.Assertions.*;

import blue.endless.jankson.JsonObject;
import blue.endless.jankson.JsonPrimitive;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.StringDecomposer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ua.zefir.servercosmetics.TestEnvironment;
import ua.zefir.servercosmetics.datagen.ui.GuiTextures;

class GuiTranslationTest {
  @TempDir Path directory;

  @BeforeAll
  static void initialize() throws Exception {
    TestEnvironment.initializeLoader();
  }

  @Test
  void loadingLegacyMessagesMigratesOnlyTheirArgumentsAndKeepsComponents() throws Exception {
    var config = new CosmeticsGuiConfig();
    config.configFilePath = directory.resolve("CosmeticsGUI.json5");
    Files.writeString(
        config.configFilePath,
        """
        { messages: {
          selectedSlot: "&eChosen: %s",
          presetSlotNone: "&8%s: Empty",
          presetSlotCosmetic: "&7%s: &f%s",
          presetSlotUnknown: "&8%s: Unknown",
          typeFilterSpecific: "&bType: %s",
          selected: "Custom selection"
        }, customSetting: "keep me" }
        """);

    var loaded = (CosmeticsGuiConfig) config.loadConfig();

    assertEquals("&eChosen: ${slot}", loaded.messages.selectedSlot);
    assertEquals("&8${slot}: Empty", loaded.messages.presetSlotNone);
    assertEquals("&7${slot}: &f${cosmetic}", loaded.messages.presetSlotCosmetic);
    assertEquals("&8${slot}: Unknown", loaded.messages.presetSlotUnknown);
    assertEquals("&bType: ${type}", loaded.messages.typeFilterSpecific);
    assertEquals("Custom selection", loaded.messages.selected);
    var result =
        loaded.presetSlotCosmeticMessage(
            Component.translatable("slot.test"), Component.translatable("cosmetic.test"));
    assertTrue(containsKey(result, "slot.test"));
    assertTrue(containsKey(result, "cosmetic.test"));
    assertEquals(
        "keep me",
        Json5ConfigStore.loadObject(config.configFilePath).get(String.class, "customSetting"));
    String saved = Files.readString(config.configFilePath);
    assertTrue(saved.contains("${cosmetic}"));
    config.loadConfig();
    assertEquals(saved, Files.readString(config.configFilePath));
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "%2$s / %1$s / %2$s|${cosmetic} / ${slot} / ${cosmetic}",
        "Selected: %1$s (100%%)|Selected: ${slot} (100%)",
        "100%%|100%",
        "%%s: %s / %s|%s: ${slot} / ${cosmetic}",
        "%s / %2$s / %s|${slot} / ${cosmetic} / ${cosmetic}",
        "%1$S|%1$S",
        "%20s|%20s",
        "%.2s|%.2s"
      })
  void legacyFormatterSyntaxSurvivesMigrationAndReload(String legacy, String expected)
      throws Exception {
    var config = new CosmeticsGuiConfig();
    config.configFilePath = directory.resolve("CosmeticsGUI.json5");
    var messages = new JsonObject();
    messages.put("presetSlotCosmetic", new JsonPrimitive(legacy));
    var root = new JsonObject();
    root.put("messages", messages);
    Json5ConfigStore.write(config.configFilePath, root);
    for (int load = 0; load < 2; load++) {
      var loaded = (CosmeticsGuiConfig) config.loadConfig();
      assertEquals(expected, loaded.messages.presetSlotCosmetic);
    }
  }

  @Test
  void migrationPreservesNamedNativeAndUnsupportedTemplatesAcrossReloads() throws Exception {
    var config = new CosmeticsGuiConfig();
    config.configFilePath = directory.resolve("CosmeticsGUI.json5");
    Files.writeString(
        config.configFilePath,
        """
        { messages: {
          selectedSlot: "${slot}: literal %s",
          presetSlotNone: "<lang 'none.test' 'literal %s'>",
          presetSlotCosmetic: "%s / %s / %s"
        } }
        """);

    for (int load = 0; load < 2; load++) {
      var loaded = (CosmeticsGuiConfig) config.loadConfig();
      assertEquals("${slot}: literal %s", loaded.messages.selectedSlot);
      assertEquals("<lang 'none.test' 'literal %s'>", loaded.messages.presetSlotNone);
      assertEquals("%s / %s / %s", loaded.messages.presetSlotCosmetic);
    }
  }

  @Test
  void migratingUnversionedConfigPersistsVersionAndDoesNotRunAgain() throws Exception {
    var config = new CosmeticsGuiConfig();
    config.configFilePath = directory.resolve("CosmeticsGUI.json5");
    Files.writeString(config.configFilePath, "{ messages: { selectedSlot: \"Chosen: %s\" } }");
    config.loadConfig();
    var saved = Json5ConfigStore.loadObject(config.configFilePath);
    assertEquals(1, saved.getInt("configVersion", 0));
    ((JsonObject) saved.get("messages")).put("selectedSlot", new JsonPrimitive("Literal %s"));
    Json5ConfigStore.write(config.configFilePath, saved);

    var loaded = (CosmeticsGuiConfig) config.loadConfig();
    assertEquals("Literal %s", loaded.messages.selectedSlot);
  }

  @Test
  void translatedSelectedSlotKeepsNestedEmptyState() {
    var config = new CosmeticsGuiConfig();
    config.messages.selectedSlot = "<lang 'selection.test' '${slot}'>";
    config.messages.selectedSlotNone = "<lang 'none.test'>";
    Component result = config.selectedSlotMessage(null);
    var content = findKey(result, "selection.test");
    assertNotNull(content);
    assertTrue(containsKey((Component) content.getArgs()[0], "none.test"));
  }

  @Test
  void customPresetTemplateControlsColorOfUnstyledNames() {
    var config = new CosmeticsGuiConfig();
    config.messages.presetSlotCosmetic = "<yellow>${slot} / ${cosmetic}";
    Component result =
        config.presetSlotCosmeticMessage(Component.literal("Hat"), Component.literal("Crown"));
    assertColoredText(result, "Hat / Crown", 0xFFFF55);
  }

  @Test
  void presetTranslationCarriesItsColorOutsideTheLanguageString() throws Exception {
    var config = new CosmeticsGuiConfig();
    var template =
        Json5ConfigStore.loadObject(
            Path.of("src/main/resources/assets/servercosmetics/lang/en_us.json"));
    String fallback = template.get(String.class, "servercosmetics.gui.preset.slot_none");
    Component source = config.presetSlotNoneMessage(Component.literal("Hat"));
    Component localized = withFallback(source, "servercosmetics.gui.preset.slot_none", fallback);
    assertColoredText(localized, "Hat: None", 0x555555);
  }

  private static void assertColoredText(Component text, String expected, int color) {
    assertEquals(expected, StringDecomposer.getPlainText(text));
    StringDecomposer.iterateFormatted(
        text,
        Style.EMPTY,
        (index, style, point) -> {
          assertEquals(color, style.getColor().getValue());
          return true;
        });
  }

  private static Component withFallback(Component source, String key, String fallback) {
    var result =
        source.getContents() instanceof TranslatableContents t && t.getKey().equals(key)
            ? Component.translatableWithFallback(key, fallback, t.getArgs())
                .setStyle(source.getStyle())
            : MutableComponent.create(source.getContents()).setStyle(source.getStyle());
    source.getSiblings().forEach(c -> result.append(withFallback(c, key, fallback)));
    return result;
  }

  @Test
  void titleBackgroundDoesNotApplyItsFontToTranslatedText() {
    Component title = Component.translatable("title.test");
    Component result = GuiTextures.COSMETICS_MENU.apply(title);
    assertEquals(title, result.getSiblings().getLast());
    assertNotEquals(
        result.getSiblings().getFirst().getStyle().getFont(), title.getStyle().getFont());
  }

  static boolean containsKey(Component component, String key) {
    return findKey(component, key) != null;
  }

  private static TranslatableContents findKey(Component component, String key) {
    if (component.getContents() instanceof TranslatableContents t && t.getKey().equals(key))
      return t;
    for (Component sibling : component.getSiblings()) {
      var found = findKey(sibling, key);
      if (found != null) return found;
    }
    return null;
  }
}
