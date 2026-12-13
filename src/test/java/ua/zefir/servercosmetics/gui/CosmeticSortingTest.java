package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import blue.endless.jankson.JsonArray;
import blue.endless.jankson.JsonPrimitive;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.TestEnvironment;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig;
import ua.zefir.servercosmetics.config.Json5ConfigStore;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.ItemType;

class CosmeticSortingTest {
  @BeforeAll
  static void initializeLoader() throws Exception {
    TestEnvironment.initializeLoader();
  }

  @Test
  void configuredSlotOrderControlsGroupSortingWithUnlistedSlotsLast() throws Exception {
    var config = new CosmeticsGuiConfig();
    var json = Json5ConfigStore.toObject(config, Path.of("CosmeticsGUI.json5"));
    var order = new JsonArray();
    order.add(new JsonPrimitive("BOOTS"));
    order.add(new JsonPrimitive("HAT"));
    json.put("sortSlotOrder", order);
    var configured = Json5ConfigStore.fromObject(json, config.getClass());
    var catalog =
        List.of(
            entry("head", ItemType.HELMET, 1, "set"),
            entry("chest", ItemType.CHESTPLATE, 1, "set"),
            entry("boots", ItemType.BOOTS_BODY_COSMETIC, 1, "set"));
    assertEquals(
        List.of("boots", "head", "chest"),
        catalog.stream()
            .sorted(CosmeticsGui.createDefaultSortComparator(catalog, configured.sortSlotOrder))
            .map(CustomItemEntry::id)
            .toList());
  }

  @Test
  void setsWithOverlappingPrioritiesStayTogetherInSlotOrder() {
    var catalog =
        List.of(
            entry("b_boots", ItemType.BOOTS, 8, "b"),
            entry("a_legs", ItemType.LEGGINGS, 7, "a"),
            entry("b_head", ItemType.HELMET, 5, "b"),
            entry("a_chest", ItemType.CHESTPLATE, 6, "a"),
            entry("b_legs", ItemType.LEGGINGS, 7, "b"),
            entry("a_head", ItemType.HELMET, 5, "a"),
            entry("b_chest", ItemType.CHESTPLATE, 6, "b"),
            entry("a_boots", ItemType.BOOTS, 8, "a"));

    var expected =
        List.of("a_head", "a_chest", "a_legs", "a_boots", "b_head", "b_chest", "b_legs", "b_boots");
    assertEquals(expected, sortedIds(catalog, catalog));
    assertEquals(expected, sortedIds(catalog.reversed(), catalog.reversed()));
  }

  @Test
  void thematicHatsUseTheirOwnPrioritiesInsideTheGroup() {
    var catalog =
        List.of(
            entry("xmas_a", ItemType.HAT, 2, "christmas_hats"),
            entry("standalone", ItemType.HAT, 0, null),
            entry("xmas_b", ItemType.HAT, 1, "christmas_hats"));

    assertEquals(List.of("xmas_b", "xmas_a", "standalone"), sortedIds(catalog, catalog));
  }

  @Test
  void ungroupedItemsKeepPrioritySemanticsAndDeterministicTies() {
    var catalog =
        List.of(
            entry("last", ItemType.HAT, 0, null),
            entry("two", ItemType.HAT, 2, null),
            entry("b_one", ItemType.HAT, 1, null),
            entry("negative", ItemType.HAT, -1, null),
            entry("a_one", ItemType.HAT, 1, null));

    assertEquals(List.of("negative", "a_one", "b_one", "two", "last"), sortedIds(catalog, catalog));
  }

  @Test
  void zeroPriorityMembersDoNotMoveAPrioritizedGroupToTheEnd() {
    var catalog =
        List.of(
            entry("a_head", ItemType.HELMET, 0, "a"),
            entry("a_boots", ItemType.BOOTS, 3, "a"),
            entry("single", ItemType.HAT, 4, null),
            entry("z_head", ItemType.HELMET, 0, "z"),
            entry("z_boots", ItemType.BOOTS, 0, "z"),
            entry("negative", ItemType.HAT, -2, "negative"));

    assertEquals(
        List.of("negative", "a_head", "a_boots", "single", "z_head", "z_boots"),
        sortedIds(catalog, catalog));
  }

  @Test
  void groupNameCannotCollideWithAnUngroupedItemId() {
    var catalog =
        List.of(
            entry("elf", ItemType.HAT, 5, null),
            entry("z_boots", ItemType.BOOTS, 5, "elf"),
            entry("z_head", ItemType.HELMET, 10, "elf"));

    assertEquals(List.of("z_head", "z_boots", "elf"), sortedIds(catalog, catalog));
  }

  @Test
  void filteringOutTheHighestPriorityMemberDoesNotReorderGroups() {
    var catalog =
        List.of(
            entry("a_head", ItemType.HELMET, 1, "a"),
            entry("a_boots", ItemType.BOOTS, 10, "a"),
            entry("b_boots", ItemType.BOOTS, 2, "b"));

    var boots = catalog.stream().filter(entry -> entry.type() == ItemType.BOOTS).toList();
    assertEquals(List.of("a_head", "a_boots", "b_boots"), sortedIds(catalog, catalog));
    assertEquals(List.of("a_boots", "b_boots"), sortedIds(catalog, boots));
  }

  @Test
  void bodyVariantsUseTheirEquippedSlotBeforeTheirOwnPriority() {
    var catalog =
        List.of(
            entry("body", ItemType.BODY_COSMETIC, -10, "set"),
            entry("boots", ItemType.BOOTS_BODY_COSMETIC, 1, "set"),
            entry("chest_body", ItemType.CHESTPLATE_BODY_COSMETIC, 2, "set"),
            entry("head_body", ItemType.HAT_BODY_COSMETIC, 1, "set"),
            entry("legs", ItemType.LEGGINGS_BODY_COSMETIC, 1, "set"),
            entry("helmet", ItemType.HELMET, 2, "set"),
            entry("chest", ItemType.CHESTPLATE, 1, "set"));

    assertEquals(
        List.of("head_body", "helmet", "chest", "chest_body", "legs", "boots", "body"),
        sortedIds(catalog, catalog));
  }

  @Test
  void itemSkinsCannotChangeTheCosmeticGroupPriority() {
    var catalog =
        List.of(
            entry("skin", ItemType.ITEM_SKIN, -100, "set"),
            entry("boots", ItemType.BOOTS, 10, "set"),
            entry("single", ItemType.HAT, 5, null));
    var cosmetics = catalog.stream().filter(entry -> entry.type() != ItemType.ITEM_SKIN).toList();

    assertEquals(List.of("single", "boots"), sortedIds(catalog, cosmetics));
  }

  private static List<String> sortedIds(
      List<CustomItemEntry> catalog, List<CustomItemEntry> visible) {
    return visible.stream()
        .sorted(
            CosmeticsGui.createDefaultSortComparator(
                catalog, new CosmeticsGuiConfig().sortSlotOrder))
        .map(CustomItemEntry::id)
        .toList();
  }

  private static CustomItemEntry entry(String id, ItemType type, int priority, String group) {
    return new CustomItemEntry(id, "", null, () -> null, type, "", priority, group, false, null);
  }
}
