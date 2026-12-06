package ua.zefir.servercosmetics.gui.actions;

import eu.pb4.sgui.api.gui.SimpleGui;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.gui.ColorPickerComponent;
import ua.zefir.servercosmetics.gui.CosmeticsGui;
import ua.zefir.servercosmetics.gui.core.ItemAction;

public class OpenColorPickerAction implements ItemAction {
  private final ItemType targetType;

  public OpenColorPickerAction(ItemType targetType) {
    this.targetType = targetType;
  }

  @Override
  public void execute(ServerPlayer player, CustomItemEntry entry, SimpleGui gui) {
    if (!Permissions.check(player, entry.permission(), PermissionLevel.OWNERS)) {
      return;
    }
    new ColorPickerComponent(
            player,
            entry.itemStack(),
            coloredStack -> {
              new EquipCosmeticAction().execute(player, entry, coloredStack, targetType);
              if (gui instanceof CosmeticsGui cosmeticsGui) {
                cosmeticsGui.reopenAfterColorSelection();
              } else {
                gui.open();
              }
            })
        .open();
  }
}
