package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.config.ButtonConfig;
import ua.zefir.servercosmetics.config.ItemSkinsGuiConfig;

class PagedNavigationTest {
  @BeforeAll
  static void configureLoader() throws Exception {
    var field = FabricLoaderImpl.class.getDeclaredField("configDir");
    field.setAccessible(true);
    field.set(FabricLoaderImpl.INSTANCE, Path.of("build", "test-config"));
  }

  @Test
  void unavailableDirectionsAreClearedAndRestoreAfterPageTransitions() {
    var config = new ItemSkinsGuiConfig();
    config.commonButtons = config.buttons;
    config.displaySlots = List.of(0, 1);
    config.buttons.previous.slotIndex = 42;
    config.buttons.next.slotIndex = 43;
    var active = new HashMap<Integer, ButtonConfig>();
    var cleared = new HashSet<Integer>();
    // Keep the rendered buttons between pages to detect stale navigation.
    for (int page : List.of(0, 1, 2, 0)) {
      cleared.clear();
      PagedItemDisplayGui.drawNavigation(
          config,
          page,
          5,
          active::put,
          slot -> {
            active.remove(slot);
            cleared.add(slot);
          });
      assertEquals(page > 0, active.containsKey(42));
      assertEquals(page < 2, active.containsKey(43));
      assertEquals(page == 0, cleared.contains(42));
      assertEquals(page == 2, cleared.contains(43));
    }
  }

  @Test
  void noItemsOnePageAndNoDisplaySlotsClearBothDirections() {
    var config = new ItemSkinsGuiConfig();
    config.commonButtons = config.buttons;
    config.displaySlots = List.of(0, 1);
    for (int count : List.of(0, 1, 2)) {
      var cleared = new HashSet<Integer>();
      PagedItemDisplayGui.drawNavigation(config, 0, count, (slot, button) -> fail(), cleared::add);
      assertEquals(java.util.Set.of(47, 51), cleared);
    }
    config.displaySlots = List.of();
    var cleared = new HashSet<Integer>();
    PagedItemDisplayGui.drawNavigation(config, 0, 10, (slot, button) -> fail(), cleared::add);
    assertEquals(java.util.Set.of(47, 51), cleared);
  }
}
