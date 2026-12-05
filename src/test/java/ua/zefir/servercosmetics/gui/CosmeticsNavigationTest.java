package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.config.ButtonConfig;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig;
import ua.zefir.servercosmetics.util.GuiUtils;

class CosmeticsNavigationTest {
  @BeforeAll
  static void configureLoader() throws Exception {
    if (net.fabricmc.loader.impl.launch.FabricLauncherBase.getLauncher() == null)
      new net.fabricmc.loader.impl.launch.knot.Knot(net.fabricmc.api.EnvType.SERVER);
    var configDir = FabricLoaderImpl.class.getDeclaredField("configDir");
    configDir.setAccessible(true);
    configDir.set(FabricLoaderImpl.INSTANCE, Path.of("build", "test-config"));
  }

  @Test
  void navigationPassesConfiguredAppearanceToGuiAtNavigationSlots() {
    CosmeticsGuiConfig config = config();
    Map<Integer, ButtonConfig> buttons = new HashMap<>();

    CosmeticsGui.drawNavigation(config, 1, 3, buttons::put, slot -> fail());

    assertSame(config.buttons.previous, buttons.get(82));
    assertSame(config.buttons.next, buttons.get(88));
    assertEquals("custom_back", buttons.get(82).textureName);
    assertEquals("custom_next", buttons.get(88).textureName);
    assertFalse(buttons.containsKey(47));
    assertFalse(buttons.containsKey(51));
  }

  @Test
  void bothRenderersConsumeSharedButtonTranslations() {
    CosmeticsGuiConfig config = new CosmeticsGuiConfig();
    config.commonButtons = config.buttons;
    Map<Integer, ButtonConfig> cosmetics = new HashMap<>();
    CosmeticsGui.drawNavigation(config, 1, 3, cosmetics::put, slot -> fail());
    Map<Integer, ButtonConfig> itemSkins = new HashMap<>();
    PagedItemDisplayGui.drawNavigation(
        config, 1, config.displaySlots.size() * 3, itemSkins::put, slot -> fail());
    for (Map<Integer, ButtonConfig> rendered : List.of(cosmetics, itemSkins)) {
      assertEquals(
          java.util.Set.of(
              "<lang 'servercosmetics.gui.back'>", "<lang 'servercosmetics.gui.next'>"),
          rendered.values().stream()
              .map(button -> button.name)
              .collect(java.util.stream.Collectors.toSet()));
      assertEquals(
          java.util.Set.of("servercosmetics.gui.back", "servercosmetics.gui.next"),
          rendered.values().stream()
              .map(
                  button ->
                      ua.zefir.servercosmetics.util.Utils.formatDisplayName(button.name)
                          .getString())
              .collect(java.util.stream.Collectors.toSet()));
    }
  }

  @Test
  void unavailableNavigationIsClearedAndTextureCanBeDisabled() {
    CosmeticsGuiConfig config = config();
    config.buttons.next.textureName = null;
    Map<Integer, ButtonConfig> buttons = new HashMap<>();
    buttons.put(82, config.buttons.previous);
    CosmeticsGui.drawNavigation(config, 0, 2, buttons::put, buttons::remove);
    assertFalse(buttons.containsKey(82));
    assertSame(config.buttons.next, buttons.get(88));
    assertNull(buttons.get(88).textureName);

    CosmeticsGui.drawNavigation(config, 1, 2, buttons::put, buttons::remove);
    assertSame(config.buttons.previous, buttons.get(82));
    assertFalse(buttons.containsKey(88));

    for (int pages : List.of(0, 1)) {
      buttons.put(82, config.buttons.previous);
      buttons.put(88, config.buttons.next);
      CosmeticsGui.drawNavigation(config, 0, pages, buttons::put, buttons::remove);
      assertTrue(buttons.isEmpty());
    }
  }

  private static CosmeticsGuiConfig config() {
    CosmeticsGuiConfig config = new CosmeticsGuiConfig();
    config.previousPageSlot = 82;
    config.nextPageSlot = 88;
    config.buttons.previous =
        new ButtonConfig(
            "Custom back", "minecraft:diamond", "custom_back", 47, List.of("Back lore"));
    config.buttons.next =
        new ButtonConfig(
            "Custom next", "minecraft:emerald", "custom_next", 51, List.of("Next lore"));
    return config;
  }

  @Test
  void rememberedPageIsNormalizedBeforeRenderingShrunkenResults() {
    assertEquals(0, GuiUtils.clampPage(3, 1, 4));
    assertEquals(0, GuiUtils.clampPage(3, 0, 4));
    assertEquals(1, GuiUtils.clampPage(3, 8, 4));
    assertEquals(2, GuiUtils.clampPage(3, 9, 4));
    assertEquals(1, GuiUtils.clampPage(1, 9, 4));
    assertEquals(0, GuiUtils.clampPage(-1, 9, 4));
    assertEquals(0, GuiUtils.clampPage(3, 9, 0));
  }
}
