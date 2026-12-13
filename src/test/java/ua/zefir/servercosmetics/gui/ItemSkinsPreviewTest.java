package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.*;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.NEW_NBT_KEY_CUSTOM_ITEM_ID;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElement;
import eu.pb4.sgui.api.elements.SimpleGuiElement;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.TestEnvironment;
import ua.zefir.servercosmetics.config.ItemSkinsGuiConfig;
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

  private static void setSkinId(ItemStack target, String id) {
    CustomData.update(
        DataComponents.CUSTOM_DATA, target, tag -> tag.putString(NEW_NBT_KEY_CUSTOM_ITEM_ID, id));
  }
}
