package ua.zefir.servercosmetics.gui.actions;


import eu.pb4.sgui.api.gui.SimpleGui;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import ua.zefir.servercosmetics.data.CosmeticComponent;
import ua.zefir.servercosmetics.data.CosmeticComponents;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.datafixer.NbtDataFixer;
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
    targetItemStack.set(CosmeticComponents.COSMETIC, new CosmeticComponent(entry.id(), Optional.empty()));
    NbtDataFixer.removeLegacyCosmeticIds(targetItemStack);

    gui.setSlot(itemDisplaySlot, targetItemStack.copy());
  }
}
