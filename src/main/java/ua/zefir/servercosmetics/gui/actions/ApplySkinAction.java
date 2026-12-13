package ua.zefir.servercosmetics.gui.actions;

import eu.pb4.sgui.api.gui.SimpleGui;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import ua.zefir.servercosmetics.data.CosmeticComponent;
import ua.zefir.servercosmetics.data.CosmeticComponents;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.datafixer.NbtDataFixer;
import ua.zefir.servercosmetics.gui.ItemSkinsGui;
import ua.zefir.servercosmetics.gui.PagedItemDisplayGui;
import ua.zefir.servercosmetics.gui.core.ItemAction;

public record ApplySkinAction(ItemStack targetItemStack) implements ItemAction {
  @Override
  public void execute(ServerPlayer player, CustomItemEntry entry, SimpleGui gui) {
    if (targetItemStack.isEmpty()) return;
    var itemGui = (PagedItemDisplayGui) gui;
    applySkin(targetItemStack, entry);
    ItemSkinsGui.refreshSelectedItem(itemGui, targetItemStack);
  }

  public static void applySkin(ItemStack target, CustomItemEntry entry) {
    if (target.isEmpty()) {
      return;
    }

    target.set(CosmeticComponents.COSMETIC, new CosmeticComponent(entry.id(), Optional.empty()));
    NbtDataFixer.removeLegacyCosmeticIds(target);
  }
}
