package ua.zefir.servercosmetics.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;
import ua.zefir.servercosmetics.gui.CosmeticsGui;
import ua.zefir.servercosmetics.gui.filters.CosmeticTypeFilter;

class UnselectedCosmeticsGuiTest {
  @Test
  @SuppressWarnings("unchecked")
  void noSelectedSlotSupportsTypeFiltersWithoutItemSkins() throws Exception {
    var unsafeField = Unsafe.class.getDeclaredField("theUnsafe");
    unsafeField.setAccessible(true);
    Unsafe unsafe = (Unsafe) unsafeField.get(null);
    CosmeticsGui gui = (CosmeticsGui) unsafe.allocateInstance(CosmeticsGui.class);
    var sortMode = CosmeticsGui.class.getDeclaredField("sortMode");
    sortMode.setAccessible(true);
    sortMode.set(gui, SortMode.DEFAULT);
    var typeFilter = CosmeticsGui.class.getDeclaredField("typeFilter");
    typeFilter.setAccessible(true);
    typeFilter.set(gui, CosmeticTypeFilter.ALL);

    var catalogField = CustomItemRegistry.class.getDeclaredField("catalog");
    catalogField.setAccessible(true);
    CustomItemCatalog catalog = (CustomItemCatalog) catalogField.get(null);
    List<CustomItemEntry> original = new ArrayList<>(catalog.entries());
    try {
      catalog.clear();
      catalog.add(entry("hat", ItemType.HAT));
      catalog.add(entry("boots", ItemType.BOOTS));
      catalog.add(entry("body", ItemType.BODY_COSMETIC));
      catalog.add(entry("skin", ItemType.ITEM_SKIN));

      var getFilteredItems = CosmeticsGui.class.getDeclaredMethod("getFilteredItems");
      getFilteredItems.setAccessible(true);
      List<CustomItemEntry> items = (List<CustomItemEntry>) getFilteredItems.invoke(gui);
      assertEquals(
          List.of("body", "boots", "hat"), items.stream().map(CustomItemEntry::id).toList());

      typeFilter.set(gui, new CosmeticTypeFilter(ItemType.BOOTS, false));
      items = (List<CustomItemEntry>) getFilteredItems.invoke(gui);
      assertEquals(List.of("boots"), items.stream().map(CustomItemEntry::id).toList());

      typeFilter.set(gui, new CosmeticTypeFilter(null, true));
      items = (List<CustomItemEntry>) getFilteredItems.invoke(gui);
      assertEquals(List.of("boots"), items.stream().map(CustomItemEntry::id).toList());

      var getTypeFilterOptions = CosmeticsGui.class.getDeclaredMethod("getTypeFilterOptions");
      getTypeFilterOptions.setAccessible(true);
      assertEquals(
          List.of(ItemType.HAT, ItemType.BOOTS, ItemType.BODY_COSMETIC),
          getTypeFilterOptions.invoke(gui));
      var hasDyeableItems = CosmeticsGui.class.getDeclaredMethod("hasDyeableItems");
      hasDyeableItems.setAccessible(true);
      assertEquals(true, hasDyeableItems.invoke(gui));
    } finally {
      catalog.clear();
      original.forEach(catalog::add);
    }
  }

  private static CustomItemEntry entry(String id, ItemType type) {
    return new CustomItemEntry(
        id, "", null, () -> null, type, "", 1, null, type == ItemType.BOOTS, null);
  }
}
