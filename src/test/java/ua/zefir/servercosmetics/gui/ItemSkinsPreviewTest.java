package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.*;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.NEW_NBT_KEY_CUSTOM_ITEM_ID;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElement;
import eu.pb4.sgui.api.elements.SimpleGuiElement;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemLore;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.TestEnvironment;
import ua.zefir.servercosmetics.config.ItemSkinsGuiConfig;
import ua.zefir.servercosmetics.data.CosmeticComponent;
import ua.zefir.servercosmetics.data.CosmeticComponents;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.data.TestCosmetics;
import ua.zefir.servercosmetics.util.Utils;

class ItemSkinsPreviewTest {
  @BeforeAll
  static void bootstrap() throws Exception {
    TestEnvironment.bootstrap();
    TestEnvironment.bindEmptyComponents(Items.PAPER, Items.BARRIER);
  }

  @Test
  void separatePreviewAndPromptSlotsAreReplacedWithoutTouchingOtherSlots() {
    var gui = gui(5, 4);
    var untouched = new SimpleGuiElement(new ItemStack(Items.PAPER), GuiElement.EMPTY_CALLBACK);
    gui.setSlot(20, untouched);
    ItemSkinsGui.refreshSelectedItem(gui, ItemStack.EMPTY);
    assertNotNull(gui.getGuiElement(4));
    assertNull(gui.getGuiElement(5));
    var target = target();
    ItemSkinsGui.refreshSelectedItem(gui, target);
    assertNull(gui.getGuiElement(4));
    assertTrue(ItemStack.matches(target, gui.getGuiElement(5).getItemStack()));
    assertNotSame(target, gui.getGuiElement(5).getItemStack());
    ItemSkinsGui.refreshSelectedItem(gui, ItemStack.EMPTY);
    assertNull(gui.getGuiElement(5));
    assertNotNull(gui.getGuiElement(4));
    assertSame(untouched, gui.getGuiElement(20));
  }

  @Test
  void sharedPreviewAndPromptSlotDoesNotClearTheNewElement() {
    var gui = gui(4, 4);
    ItemSkinsGui.refreshSelectedItem(gui, target());
    assertEquals(
        "Target", gui.getGuiElement(4).getItemStack().get(DataComponents.CUSTOM_NAME).getString());
    ItemSkinsGui.refreshSelectedItem(gui, ItemStack.EMPTY);
    assertEquals(
        "Select item",
        gui.getGuiElement(4).getItemStack().get(DataComponents.CUSTOM_NAME).getString());
  }

  @Test
  void rightClickRemovesOnlyTheSkinAndRefreshesTheRealPreview() {
    var gui = gui(5, 4);
    var target = target();
    ItemSkinsGui.refreshSelectedItem(gui, target);
    gui.getGuiElement(5).getGuiCallback().click(5, ClickType.MOUSE_RIGHT, null, gui);
    assertFalse(
        target.get(DataComponents.CUSTOM_DATA).copyTag().contains(NEW_NBT_KEY_CUSTOM_ITEM_ID));
    assertTrue(ItemStack.matches(target, gui.getGuiElement(5).getItemStack()));
    assertNull(gui.getGuiElement(4));
  }

  @Test
  void shiftRightClickDoesNotRemoveAnUnknownSkin() {
    assertShiftRightClickLeavesPreviewUntouched(target());
  }

  @Test
  void shiftRightClickLeavesNonDyeableSkinUntouched() throws Exception {
    var entry = skin(false);
    try (var registration = TestCosmetics.register(entry)) {
      var target = target();
      setSkinId(target, entry.id());
      assertShiftRightClickLeavesPreviewUntouched(target);
    }
  }

  private static void assertShiftRightClickLeavesPreviewUntouched(ItemStack target) {
    var gui = gui(5, 4);
    var before = target.copy();
    ItemSkinsGui.refreshSelectedItem(gui, target);

    gui.getGuiElement(5).getGuiCallback().click(5, ClickType.MOUSE_RIGHT_SHIFT, null, gui);

    assertTrue(ItemStack.matches(before, target));
    assertTrue(ItemStack.matches(before, gui.getGuiElement(5).getItemStack()));
  }

  @Test
  void bothLegacyNbtKeysShowRecolorHintWithoutChangingTheRealItem() throws Exception {
    var entry = skin(true);
    try (var registration = TestCosmetics.register(entry)) {
      for (boolean legacy : List.of(false, true)) {
        var gui = gui(5, 4);
        var target = target();
        CustomData.update(
            DataComponents.CUSTOM_DATA,
            target,
            tag -> {
              tag.remove(NEW_NBT_KEY_CUSTOM_ITEM_ID);
              tag.putString(
                  legacy ? "itemSkinsID" : NEW_NBT_KEY_CUSTOM_ITEM_ID,
                  legacy ? "test_preview_recolor" : entry.id());
            });
        ItemSkinsGui.refreshSelectedItem(gui, target);
        assertEquals(
            List.of("", "servercosmetics.gui.recolor_hint"),
            gui.getGuiElement(5).getItemStack().get(DataComponents.LORE).lines().stream()
                .map(Component::getString)
                .toList());

        target.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Original lore"))));
        var before = target.copy();
        ItemSkinsGui.refreshSelectedItem(gui, target);
        ItemSkinsGui.refreshSelectedItem(gui, target);
        assertTrue(ItemStack.matches(before, target));
        var lore = gui.getGuiElement(5).getItemStack().get(DataComponents.LORE);
        assertNotNull(lore);
        assertEquals(
            List.of("Original lore", "", "servercosmetics.gui.recolor_hint"),
            lore.lines().stream().map(Component::getString).toList());
      }
    }
  }

  @Test
  void componentSelectionSuppliesHintAndPickerColorWithoutRerenderingPalette() throws Exception {
    var entry = skin(true);
    try (var registration = TestCosmetics.register(entry)) {
      var target = new ItemStack(Items.PAPER);
      target.set(
          CosmeticComponents.COSMETIC, new CosmeticComponent(entry.id(), Optional.of(0x001234)));
      var before = target.copy();
      var gui = gui(5, 4);
      ItemSkinsGui.refreshSelectedItem(gui, target);
      assertTrue(gui.getGuiElement(5).getItemStack().has(DataComponents.LORE));
      var preview = ColorPickerComponent.itemSkinColorPreview(entry, target);
      assertEquals(0x001234, preview.get(DataComponents.DYED_COLOR).rgb());
      assertFalse(preview.has(CosmeticComponents.COSMETIC));
      preview.set(DataComponents.DYED_COLOR, new DyedItemColor(0xABCDEF));
      assertEquals(
          0xABCDEF, Utils.filterItemStack(preview, preview).get(DataComponents.DYED_COLOR).rgb());
      assertTrue(ItemStack.matches(before, target));
    }
  }

  @Test
  void pickerPreviewKeepsAppliedColorButNotForADifferentSkin() throws Exception {
    var entry = skin(true);
    try (var registration = TestCosmetics.register(entry)) {
      var target = target();
      target.set(DataComponents.DYED_COLOR, new DyedItemColor(0x987654));
      for (String id : List.of(entry.id(), "test_preview_recolor")) {
        target.set(CosmeticComponents.COSMETIC, new CosmeticComponent(id, Optional.of(0x123456)));

        var preview = ColorPickerComponent.itemSkinColorPreview(entry, target);

        assertEquals(0x123456, preview.get(DataComponents.DYED_COLOR).rgb());
        preview.set(DataComponents.DYED_COLOR, new DyedItemColor(0xABCDEF));
        assertEquals(
            0xABCDEF, Utils.filterItemStack(preview, preview).get(DataComponents.DYED_COLOR).rgb());
        assertEquals(0xFFFFFF, entry.itemStack().get(DataComponents.DYED_COLOR).rgb());
        assertEquals("Target", target.get(DataComponents.CUSTOM_NAME).getString());
        assertEquals(0x987654, target.get(DataComponents.DYED_COLOR).rgb());
      }
      target.remove(CosmeticComponents.COSMETIC);
      for (String id : List.of(entry.id(), "another_skin")) {
        setSkinId(target, id);
        var preview = ColorPickerComponent.itemSkinColorPreview(entry, target);
        assertEquals(0xFFFFFF, preview.get(DataComponents.DYED_COLOR).rgb(), id);
      }
    }
  }

  private static void setSkinId(ItemStack target, String id) {
    CustomData.update(
        DataComponents.CUSTOM_DATA, target, tag -> tag.putString(NEW_NBT_KEY_CUSTOM_ITEM_ID, id));
  }

  private static CustomItemEntry skin(boolean dyeable) {
    var template = new ItemStack(Items.PAPER);
    template.set(DataComponents.DYED_COLOR, new DyedItemColor(0xFFFFFF));
    template.set(
        CosmeticComponents.COSMETIC,
        new CosmeticComponent("test_preview_recolor_minecraft:paper", Optional.empty()));
    return new CustomItemEntry(
        "test_preview_recolor_minecraft:paper",
        "test.recolor",
        Component.literal("Skin"),
        () -> template,
        ItemType.ITEM_SKIN,
        "minecraft:paper",
        0,
        null,
        dyeable,
        null);
  }

  @Test
  void leftClickDeselectsWithoutMutatingTheLiveTarget() {
    for (var click : List.of(ClickType.MOUSE_LEFT, ClickType.MOUSE_LEFT_SHIFT)) {
      var gui = gui(5, 4);
      var target = target();
      var before = target.copy();
      ItemSkinsGui.refreshSelectedItem(gui, target);
      gui.getGuiElement(5).getGuiCallback().click(5, click, null, gui);
      assertTrue(ItemStack.matches(before, target));
      assertNull(gui.getGuiElement(5));
      assertNotNull(gui.getGuiElement(4));
    }
  }

  private static PagedItemDisplayGui gui(int itemSlot, int promptSlot) {
    var config = new ItemSkinsGuiConfig();
    config.menuType = MenuType.GENERIC_9x6;
    config.title = Component.literal("Preview");
    config.displaySlots = List.of();
    config.slots.itemSlot = itemSlot;
    config.buttons.selectItem.slotIndex = promptSlot;
    config.buttons.selectItem.name = "Select item";
    config.buttons.removeSkin.slotIndex = 8;
    config.buttons.selectItem.initialize("select", "test");
    config.buttons.removeSkin.initialize("remove", "test");
    config.commonButtons = config.buttons;
    return new PagedItemDisplayGui(null, config, List::of, (player, entry, gui) -> {});
  }

  private static ItemStack target() {
    var target = new ItemStack(Items.PAPER);
    target.set(DataComponents.CUSTOM_NAME, Component.literal("Target"));
    setSkinId(target, "skin");
    return target;
  }
}
