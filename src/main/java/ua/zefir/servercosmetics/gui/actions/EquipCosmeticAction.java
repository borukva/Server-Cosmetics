package ua.zefir.servercosmetics.gui.actions;

import eu.pb4.sgui.api.gui.SimpleGui;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import ua.zefir.servercosmetics.cosmetic.CosmeticHolder;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.database.DatabaseManager;
import ua.zefir.servercosmetics.gui.core.ItemAction;

public class EquipCosmeticAction implements ItemAction {
  @Override
  public void execute(ServerPlayer player, CustomItemEntry entry, SimpleGui gui) {
    execute(player, entry, entry.itemStack(), entry.type());
  }

  public void execute(ServerPlayer player, CustomItemEntry entry, ItemType type) {
    execute(player, entry, entry.itemStack(), type);
  }

  public void execute(
      ServerPlayer player, CustomItemEntry entry, ItemStack cosmeticStack, ItemType type) {
    if (!Permissions.check(player, entry.permission(), 4)) {
      return;
    }
    equip(player, cosmeticStack, type, entry.type());
  }

  public void execute(ServerPlayer player, ItemStack cosmeticStack, ItemType type) {
    equip(player, cosmeticStack, type, type);
  }

  private void equip(
      ServerPlayer player, ItemStack cosmeticStack, ItemType slotType, ItemType cosmeticType) {
    ((CosmeticHolder) player).getCosmeticFor(slotType).equip(cosmeticStack, cosmeticType);
    if (cosmeticStack != null && !cosmeticStack.isEmpty()) {
      String cosmeticId = DatabaseManager.getCosmeticIdFromStack(cosmeticStack);
      if (cosmeticId != null) {
        DatabaseManager.recordRecentCosmetic(player, cosmeticId);
      }
    }
  }
}
