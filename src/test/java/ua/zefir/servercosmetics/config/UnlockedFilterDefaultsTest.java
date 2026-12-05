package ua.zefir.servercosmetics.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UnlockedFilterDefaultsTest {
  @TempDir Path directory;

  @Test
  void newItemSkinFilterConfigurationUsesChestsAndUnifiedLabels() {
    var filters =
        Json5ConfigStore.load(
            directory.resolve("filters.json5"),
            AbstractGuiConfig.FilterButtons.class,
            AbstractGuiConfig.FilterButtons::new);

    assertEquals("<lang 'servercosmetics.gui.show_unlocked'>", filters.showOwnedSkinsEnabled.name);
    assertEquals("minecraft:ender_chest", filters.showOwnedSkinsEnabled.item);
    assertEquals("<lang 'servercosmetics.gui.show_all'>", filters.showOwnedSkinsDisabled.name);
    assertEquals("minecraft:chest", filters.showOwnedSkinsDisabled.item);
    assertEquals(
        List.of("<lang 'servercosmetics.gui.show_filter_hint'>"),
        filters.showOwnedSkinsEnabled.lore);
    assertEquals(filters.showOwnedSkinsEnabled.lore, filters.showOwnedSkinsDisabled.lore);
  }

  @Test
  void newEquipmentFilterMessagesUseUnifiedLabels() {
    var messages =
        Json5ConfigStore.load(
            directory.resolve("messages.json5"),
            CosmeticsGuiConfig.Messages.class,
            CosmeticsGuiConfig.Messages::new);

    assertEquals("<lang 'servercosmetics.gui.show_unlocked'>", messages.availableOnlyEnabled);
    assertEquals("<lang 'servercosmetics.gui.show_all'>", messages.availableOnlyDisabled);
  }

  @Test
  void legacyFilterKeysPreserveCustomizedPresentation() throws Exception {
    Path path = directory.resolve("filters.json5");
    Files.writeString(
        path,
        """
        {
          showOwnedSkinsEnabled: {
            name: "My cosmetics",
            item: "minecraft:diamond",
            slotIndex: 12,
            lore: ["Custom hint"],
          },
          showOwnedSkinsDisabled: {
            name: "Everything",
            item: "minecraft:paper",
          },
        }
        """);

    var filters =
        Json5ConfigStore.load(
            path, AbstractGuiConfig.FilterButtons.class, AbstractGuiConfig.FilterButtons::new);
    assertEquals("My cosmetics", filters.showOwnedSkinsEnabled.name);
    assertEquals("minecraft:diamond", filters.showOwnedSkinsEnabled.item);
    assertEquals(12, filters.showOwnedSkinsEnabled.slotIndex);
    assertEquals(List.of("Custom hint"), filters.showOwnedSkinsEnabled.lore);
    assertEquals("Everything", filters.showOwnedSkinsDisabled.name);
    assertEquals("minecraft:paper", filters.showOwnedSkinsDisabled.item);
  }

  @Test
  void legacyEquipmentMessageKeysPreserveCustomizedLabels() throws Exception {
    Path path = directory.resolve("messages.json5");
    Files.writeString(
        path,
        """
        {
          availableOnlyEnabled: "My cosmetics",
          availableOnlyDisabled: "Everything",
        }
        """);

    var messages =
        Json5ConfigStore.load(
            path, CosmeticsGuiConfig.Messages.class, CosmeticsGuiConfig.Messages::new);
    assertEquals("My cosmetics", messages.availableOnlyEnabled);
    assertEquals("Everything", messages.availableOnlyDisabled);
  }
}
