package ua.zefir.servercosmetics.cosmetic;

import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.datafixer.NbtDataFixer;
import ua.zefir.servercosmetics.util.Utils;

/** Transport-only state on a packet's private stack, never a data component. */
public interface ItemSkinPacketStack {
  void servercosmetics$hideSkin();

  boolean servercosmetics$isSkinHidden();

  static boolean isHeld(Inventory inventory, int slot) {
    return slot == inventory.getSelectedSlot() || slot == Inventory.SLOT_OFFHAND;
  }

  static boolean isHeld(Inventory inventory, AbstractContainerMenu menu, int index) {
    if (index < 0 || index >= menu.slots.size()) return false;
    var slot = menu.getSlot(index);
    return slot.container == inventory && isHeld(inventory, slot.getContainerSlot());
  }

  static boolean shouldHide(ServerPlayer player, ItemStack stack) {
    if (stack.isEmpty()) return false;
    var component = NbtDataFixer.readCosmeticComponent(stack);
    if (component == null) return false;
    var entry = Utils.getStackCosmetic(stack, component.id());
    return entry != null
        && entry.type() == ItemType.ITEM_SKIN
        && !Permissions.check(player, entry.permission(), PermissionLevel.OWNERS);
  }

  static void hide(ItemStack packetCopy) {
    ((ItemSkinPacketStack) (Object) packetCopy).servercosmetics$hideSkin();
  }

  static boolean shouldHide(ServerPlayer player, EquipmentSlot slot, ItemStack stack) {
    return (slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND)
        && shouldHide(player, stack);
  }
}
