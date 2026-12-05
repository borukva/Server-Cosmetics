package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.config.ItemSkinsGuiConfig;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.gui.filters.FilterManager;
import ua.zefir.servercosmetics.gui.filters.SelectedItemFilter;

class ItemSkinsSelectionTest {
  @BeforeAll
  static void bootstrap() throws Exception {
    var configDir = FabricLoaderImpl.class.getDeclaredField("configDir");
    configDir.setAccessible(true);
    configDir.set(FabricLoaderImpl.INSTANCE, Path.of("build", "test-config"));
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    for (var item : List.of(Items.PAPER, Items.DIAMOND)) {
      var holder = item.builtInRegistryHolder();
      if (!holder.areComponentsBound()) {
        holder.bindComponents(DataComponentMap.EMPTY);
      }
    }
  }

  @Test
  void disabledSelectedItemFilterAllowsSelectionChangesWithoutFiltering() {
    var filters = filters(List.of("selected-item"));
    assertNull(filters.getFilter("selected-item"));

    assertDoesNotThrow(
        () -> ItemSkinsGui.updateSelectedItemFilter(filters, new ItemStack(Items.DIAMOND)));
    assertTrue(filters.getCombinedPredicate().test(entry(Items.PAPER)));
    assertTrue(filters.getCombinedPredicate().test(entry(Items.DIAMOND)));

    assertDoesNotThrow(() -> ItemSkinsGui.updateSelectedItemFilter(filters, ItemStack.EMPTY));
  }

  @Test
  void enabledFilterTracksNewSelectionAndResetsOnDeselection() {
    var filters = filters(List.of());
    var paper = entry(Items.PAPER);
    var diamond = entry(Items.DIAMOND);

    ItemSkinsGui.updateSelectedItemFilter(filters, new ItemStack(Items.PAPER));
    assertTrue(filters.getCombinedPredicate().test(paper));
    assertFalse(filters.getCombinedPredicate().test(diamond));

    ItemSkinsGui.updateSelectedItemFilter(filters, new ItemStack(Items.DIAMOND));
    assertFalse(filters.getCombinedPredicate().test(paper));
    assertTrue(filters.getCombinedPredicate().test(diamond));

    ItemSkinsGui.updateSelectedItemFilter(filters, ItemStack.EMPTY);
    assertTrue(filters.getCombinedPredicate().test(paper));
    assertTrue(filters.getCombinedPredicate().test(diamond));
  }

  @Test
  void selectionUpdatePreservesOtherActiveFilters() {
    var filters = filters(List.of());
    filters.addFilter("permission", entry -> entry.id().equals("diamond"), null, true);

    ItemSkinsGui.updateSelectedItemFilter(filters, new ItemStack(Items.DIAMOND));
    assertTrue(filters.getCombinedPredicate().test(entry(Items.DIAMOND)));
    ItemSkinsGui.updateSelectedItemFilter(filters, ItemStack.EMPTY);
    assertFalse(filters.getCombinedPredicate().test(entry(Items.PAPER)));
    assertTrue(filters.getCombinedPredicate().test(entry(Items.DIAMOND)));
  }

  private static FilterManager filters(List<String> disabled) {
    var config = new ItemSkinsGuiConfig();
    config.menuType = MenuType.GENERIC_9x6;
    config.title = Component.literal("Selection test");
    config.displaySlots = List.of();
    config.commonButtons = config.buttons;
    config.disabledFilters = disabled;
    var gui = new PagedItemDisplayGui(null, config, List::of, (player, entry, target) -> {});
    gui.filterManager.addFilter("selected-item", new SelectedItemFilter(), null, true, true);
    return gui.filterManager;
  }

  private static CustomItemEntry entry(net.minecraft.world.item.Item item) {
    var id = item == Items.PAPER ? "paper" : "diamond";
    return new CustomItemEntry(
        id, "", Component.literal(id), () -> new ItemStack(item), null, id, 0, null, false, null);
  }
}
