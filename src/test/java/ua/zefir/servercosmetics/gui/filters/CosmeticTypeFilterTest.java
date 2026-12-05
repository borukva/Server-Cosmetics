package ua.zefir.servercosmetics.gui.filters;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.ItemType;

class CosmeticTypeFilterTest {
  @Test
  void dyeableMatchesBothHatsAndArmorButRejectsNonDyeable() {
    var filter = new CosmeticTypeFilter(null, true);
    assertTrue(filter.test(entry(ItemType.HAT, true)));
    assertTrue(filter.test(entry(ItemType.HELMET, true)));
    assertTrue(filter.test(entry(ItemType.CHESTPLATE, true)));
    assertFalse(filter.test(entry(ItemType.HELMET, false)));
  }

  @Test
  void allAndSpecificTypesKeepTheirMeaning() {
    assertTrue(new CosmeticTypeFilter(null, false).test(entry(ItemType.HAT, false)));
    assertTrue(new CosmeticTypeFilter(ItemType.HAT, false).test(entry(ItemType.HAT, false)));
    assertFalse(new CosmeticTypeFilter(ItemType.HAT, false).test(entry(ItemType.HELMET, true)));
    assertNull(new CosmeticTypeFilter(ItemType.HAT, true).type());
  }

  @Test
  void cyclesAllTypesThenDyeableThenAll() {
    var types = List.of(ItemType.HAT, ItemType.HELMET);
    var filter = new CosmeticTypeFilter(null, false);
    filter = filter.next(types, true);
    assertEquals(new CosmeticTypeFilter(ItemType.HAT, false), filter);
    filter = filter.next(types, true);
    assertEquals(new CosmeticTypeFilter(ItemType.HELMET, false), filter);
    filter = filter.next(types, true);
    assertEquals(new CosmeticTypeFilter(null, true), filter);
    assertEquals(new CosmeticTypeFilter(null, false), filter.next(types, true));
  }

  @Test
  void supportsSingleTypeAndSkipsDyeableWhenAbsent() {
    var types = List.of(ItemType.CHESTPLATE);
    var specific = new CosmeticTypeFilter(ItemType.CHESTPLATE, false);
    assertEquals(new CosmeticTypeFilter(null, true), specific.next(types, true));
    assertEquals(new CosmeticTypeFilter(null, false), specific.next(types, false));
    assertEquals(
        new CosmeticTypeFilter(null, false),
        new CosmeticTypeFilter(null, false).next(List.of(), false));
  }

  private static CustomItemEntry entry(ItemType type, boolean dyeable) {
    return new CustomItemEntry("test", "", null, () -> null, type, "", 0, null, dyeable, null);
  }

  @Test
  void chestLegsAndFeetOfferOnlyAllAndDyeableIncludingBodyCosmetics() {
    var catalog =
        List.of(
            entry(ItemType.CHESTPLATE, true),
            entry(ItemType.CHESTPLATE_BODY_COSMETIC, false),
            entry(ItemType.LEGGINGS, true),
            entry(ItemType.LEGGINGS_BODY_COSMETIC, false),
            entry(ItemType.BOOTS, true),
            entry(ItemType.BOOTS_BODY_COSMETIC, false));
    for (var slot :
        List.of(
            ItemType.CHESTPLATE,
            ItemType.LEGGINGS,
            ItemType.BOOTS,
            ItemType.CHESTPLATE_BODY_COSMETIC,
            ItemType.LEGGINGS_BODY_COSMETIC,
            ItemType.BOOTS_BODY_COSMETIC)) {
      var options = CosmeticTypeFilter.typeOptions(slot, catalog);
      assertTrue(options.isEmpty(), slot.toString());
      var all = new CosmeticTypeFilter(null, false);
      var dyeable = all.next(options, true);
      assertEquals(new CosmeticTypeFilter(null, true), dyeable);
      assertEquals(all, dyeable.next(options, true));
      assertEquals(all, all.next(options, false));
      assertEquals(all, new CosmeticTypeFilter(slot, false).validated(options, true));
      assertEquals(dyeable, dyeable.validated(options, true));
    }
  }

  @Test
  void headKeepsOnlyTypesPresentInCatalog() {
    var catalog =
        List.of(
            entry(ItemType.HAT, true),
            entry(ItemType.HELMET, true),
            entry(ItemType.CHESTPLATE, true));
    assertEquals(
        List.of(ItemType.HAT, ItemType.HELMET),
        CosmeticTypeFilter.typeOptions(ItemType.HAT, catalog));
    var helmet = new CosmeticTypeFilter(ItemType.HELMET, false);
    assertEquals(helmet, helmet.validated(List.of(ItemType.HAT, ItemType.HELMET), true));
    assertEquals(
        new CosmeticTypeFilter(null, false), helmet.validated(List.of(ItemType.HAT), true));
  }

  @Test
  void dyeableFilterFallsBackToAllIfSlotHasNoDyeableItems() {
    var dyeable = new CosmeticTypeFilter(null, true);
    assertEquals(
        new CosmeticTypeFilter(null, false), dyeable.validated(List.of(ItemType.HAT), false));
  }
}
