package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.gui.actions.OpenColorPickerAction;
import ua.zefir.servercosmetics.gui.core.ItemAction;

class ItemSkinActionRoutingTest {
  private final ItemAction apply = (player, entry, gui) -> {};

  @Test
  void dyeableItemSkinUsesItemApplicationInsteadOfPlayerEquipment() {
    assertSame(apply, PagedItemDisplayGui.determineAction(entry(ItemType.ITEM_SKIN, true), apply));
  }

  @Test
  void ordinaryItemSkinUsesItemApplication() {
    assertSame(apply, PagedItemDisplayGui.determineAction(entry(ItemType.ITEM_SKIN, false), apply));
  }

  @Test
  void dyeableHatStillUsesCosmeticColorPicker() {
    assertInstanceOf(
        OpenColorPickerAction.class,
        PagedItemDisplayGui.determineAction(entry(ItemType.HAT, true), apply));
  }

  private static CustomItemEntry entry(ItemType type, boolean dyeable) {
    return new CustomItemEntry("skin", "", null, () -> null, type, "paper", 0, null, dyeable, null);
  }
}
