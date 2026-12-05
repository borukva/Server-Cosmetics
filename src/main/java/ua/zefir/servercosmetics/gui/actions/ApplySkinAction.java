package ua.zefir.servercosmetics.gui.actions;

import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.ITEM_SKIN_DISABLED_KEY;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.NEW_NBT_KEY_CUSTOM_ITEM_ID;

import eu.pb4.sgui.api.gui.SimpleGui;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.gui.ColorPickerComponent;
import ua.zefir.servercosmetics.gui.ItemSkinsGui;
import ua.zefir.servercosmetics.gui.PagedItemDisplayGui;
import ua.zefir.servercosmetics.gui.core.ItemAction;

public class ApplySkinAction implements ItemAction {
  private final ItemStack targetItemStack;
  private final int itemDisplaySlot;

  public ApplySkinAction(ItemStack targetItemStack, int itemDisplaySlot) {
    this.targetItemStack = targetItemStack;
    this.itemDisplaySlot = itemDisplaySlot;
  }

  @Override
  public void execute(ServerPlayer player, CustomItemEntry entry, SimpleGui gui) {
    if (targetItemStack.isEmpty()) return;
    if (entry.dyeable()) {
      ColorPickerComponent.openForItemSkin(
          player, entry, targetItemStack, (PagedItemDisplayGui) gui);
      return;
    }
    applySkin(targetItemStack, entry, null);
    if (gui instanceof PagedItemDisplayGui itemGui) {
      ItemSkinsGui.refreshSelectedItem(itemGui, targetItemStack);
    } else {
      gui.setSlot(itemDisplaySlot, targetItemStack.copy());
    }
  }

  public static void applySkin(ItemStack target, CustomItemEntry entry, ItemStack coloredStack) {
    if (target.isEmpty()) {
      return;
    }

    CustomData.update(
        DataComponents.CUSTOM_DATA,
        target,
        nbt -> {
          nbt.putString(NEW_NBT_KEY_CUSTOM_ITEM_ID, entry.id());
          nbt.remove(ITEM_SKIN_DISABLED_KEY);
        });

    if (coloredStack != null && coloredStack.has(DataComponents.DYED_COLOR)) {
      target.set(DataComponents.DYED_COLOR, coloredStack.get(DataComponents.DYED_COLOR));
    }
  }
}
