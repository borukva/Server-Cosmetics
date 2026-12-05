package ua.zefir.servercosmetics.gui.filters;

import static org.junit.jupiter.api.Assertions.*;

import eu.pb4.sgui.api.ClickType;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import net.fabricmc.loader.impl.launch.FabricLauncherBase;
import net.fabricmc.loader.impl.launch.knot.Knot;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.config.FilterButtonPair;
import ua.zefir.servercosmetics.config.ItemSkinsGuiConfig;
import ua.zefir.servercosmetics.gui.PagedItemDisplayGui;

class UnlockedFilterRenderingTest {
  @BeforeAll
  static void bootstrapMinecraft() throws Exception {
    if (FabricLauncherBase.getLauncher() == null) new Knot(EnvType.SERVER);
    var configDir = FabricLoaderImpl.class.getDeclaredField("configDir");
    configDir.setAccessible(true);
    configDir.set(FabricLoaderImpl.INSTANCE, Path.of("build", "test-config"));
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    for (var item : List.of(Items.CHEST, Items.ENDER_CHEST)) {
      var holder = item.builtInRegistryHolder();
      if (!holder.areComponentsBound()) holder.bindComponents(DataComponentMap.EMPTY);
    }
  }

  @Test
  void renderedButtonAndItsRealCallbackTrackTheFilterState() {
    var gui = gui(List.of());
    var filters = gui.filterManager;
    var buttons = pair(gui);
    filters.addFilter("permission", entry -> false, buttons, false);
    filters.drawFilterButtons();
    assertTrue(filters.getCombinedPredicate().test(null));
    assertEquals(Items.CHEST, gui.getGuiElement(10).getItemStack().getItem());
    assertEquals(
        "Show: All",
        net.minecraft.util.StringDecomposer.getPlainText(
            gui.getGuiElement(10).getItemStack().get(DataComponents.CUSTOM_NAME)));

    gui.getGuiElement(10).getGuiCallback().click(10, ClickType.MOUSE_LEFT, null, gui);
    assertFalse(filters.getCombinedPredicate().test(null));
    assertEquals(Items.ENDER_CHEST, gui.getGuiElement(10).getItemStack().getItem());
    assertEquals(
        "Show: Unlocked",
        net.minecraft.util.StringDecomposer.getPlainText(
            gui.getGuiElement(10).getItemStack().get(DataComponents.CUSTOM_NAME)));

    gui.getGuiElement(10).getGuiCallback().click(10, ClickType.MOUSE_LEFT, null, gui);
    assertTrue(filters.getCombinedPredicate().test(null));
    assertEquals(Items.CHEST, gui.getGuiElement(10).getItemStack().getItem());
  }

  @Test
  void hiddenAndDisabledFiltersDoNotRenderButtons() {
    var gui = gui(List.of("disabled"));
    gui.filterManager.addFilter("hidden", entry -> false, pair(gui), true, true);
    gui.filterManager.addFilter("disabled", entry -> false, pair(gui), true);
    gui.filterManager.drawFilterButtons();
    assertNull(gui.getGuiElement(10));
    assertFalse(gui.filterManager.getCombinedPredicate().test(null));
    assertNull(gui.filterManager.getFilter("disabled"));
  }

  private static PagedItemDisplayGui gui(List<String> disabled) {
    var config = new ItemSkinsGuiConfig();
    config.menuType = MenuType.GENERIC_9x6;
    config.title = Component.literal("Filter test");
    config.displaySlots = List.of();
    config.commonButtons = config.buttons;
    config.disabledFilters = disabled;
    config.buttons.filter.initialize("test");
    return new PagedItemDisplayGui(null, config, List::of, (player, entry, gui) -> {});
  }

  private static FilterButtonPair pair(PagedItemDisplayGui gui) {
    var buttons = gui.guiConfig.commonButtons.filter;
    return new FilterButtonPair(buttons.showOwnedSkinsEnabled, buttons.showOwnedSkinsDisabled);
  }
}
