package ua.zefir.servercosmetics.config;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import net.fabricmc.loader.impl.launch.FabricLauncherBase;
import net.fabricmc.loader.impl.launch.knot.Knot;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.zefir.servercosmetics.datagen.ui.GuiTextures;

class GuiTranslationTest {
  @TempDir Path directory;

  @BeforeAll
  static void initialize() throws Exception {
    if (FabricLauncherBase.getLauncher() == null) new Knot(EnvType.SERVER);
    var configDir = FabricLoaderImpl.class.getDeclaredField("configDir");
    configDir.setAccessible(true);
    configDir.set(FabricLoaderImpl.INSTANCE, Path.of("build", "test-config"));
  }

  @Test
  void guiDefaultsUseDifferentTranslatableTitles() {
    assertEquals("<lang 'servercosmetics.gui.cosmetics_title'>", new CosmeticsGuiConfig().guiName);
    assertEquals("<lang 'servercosmetics.gui.item_skins_title'>", new ItemSkinsGuiConfig().guiName);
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

  @Test
  void migrationLeavesNamedAndNativeTemplatesUnchangedAndSkipsEscapedPercents() throws Exception {
    var config = new CosmeticsGuiConfig();
    config.configFilePath = directory.resolve("CosmeticsGUI.json5");
    Files.writeString(
        config.configFilePath,
        """
        { messages: {
          selectedSlot: "<yellow>${slot}",
          presetSlotNone: "<lang 'none.test' '${slot}'>",
          presetSlotCosmetic: "%%s: %s / %s"
        } }
        """);

    var loaded = (CosmeticsGuiConfig) config.loadConfig();

    assertEquals("<yellow>${slot}", loaded.messages.selectedSlot);
    assertEquals("<lang 'none.test' '${slot}'>", loaded.messages.presetSlotNone);
    assertEquals("%%s: ${slot} / ${cosmetic}", loaded.messages.presetSlotCosmetic);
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
  void namedPresetPatternsKeepTranslatedSlotAndCosmetic() {
    var config = new CosmeticsGuiConfig();
    config.messages.presetSlotCosmetic = "<gray>${slot}: <white>${cosmetic}";
    Component slot = Component.translatable("slot.test");
    Component cosmetic = Component.translatable("cosmetic.test");
    Component result = config.presetSlotCosmeticMessage(slot, cosmetic);
    assertTrue(containsKey(result, "slot.test"));
    assertTrue(containsKey(result, "cosmetic.test"));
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
    java.util.List<Integer> colors = new java.util.ArrayList<>();
    net.minecraft.util.StringDecomposer.iterateFormatted(
        result,
        net.minecraft.network.chat.Style.EMPTY,
        (index, style, point) -> {
          colors.add(style.getColor() == null ? -1 : style.getColor().getValue());
          return true;
        });
    assertEquals(java.util.Collections.nCopies(11, 0xFFFF55), colors);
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
    java.util.List<Integer> colors = new java.util.ArrayList<>();
    net.minecraft.util.StringDecomposer.iterateFormatted(
        localized,
        net.minecraft.network.chat.Style.EMPTY,
        (index, style, point) -> {
          colors.add(style.getColor() == null ? -1 : style.getColor().getValue());
          return true;
        });
    assertEquals("Hat: None", net.minecraft.util.StringDecomposer.getPlainText(localized));
    assertEquals(java.util.Collections.nCopies(9, 0x555555), colors);
  }

  private static Component withFallback(Component source, String key, String fallback) {
    var result =
        source.getContents() instanceof TranslatableContents t && t.getKey().equals(key)
            ? Component.translatableWithFallback(key, fallback, t.getArgs())
                .setStyle(source.getStyle())
            : net.minecraft.network.chat.MutableComponent.create(source.getContents())
                .setStyle(source.getStyle());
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
