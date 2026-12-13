package ua.zefir.servercosmetics.mixin;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ua.zefir.servercosmetics.cosmetic.ItemSkinPacketStack;

@Mixin(ServerCommonPacketListenerImpl.class)
public class ServerCommonPacketListenerMixin {
  // Polymer also sends hand corrections directly, bypassing the container synchronizer.
  @ModifyVariable(
      method = "send(Lnet/minecraft/network/protocol/Packet;)V",
      at = @At("HEAD"),
      argsOnly = true)
  private Packet<?> servercosmetics$prepareSlot(Packet<?> packet) {
    if (!((Object) this instanceof ServerGamePacketListenerImpl handler)) return packet;
    var player = handler.player;
    if (packet instanceof ClientboundSetPlayerInventoryPacket direct
        && ItemSkinPacketStack.isHeld(player.getInventory(), direct.slot())
        && ItemSkinPacketStack.shouldHide(player, direct.contents())) {
      var copy = direct.contents().copy();
      ItemSkinPacketStack.hide(copy);
      return new ClientboundSetPlayerInventoryPacket(direct.slot(), copy);
    }
    if (!(packet instanceof ClientboundContainerSetSlotPacket update)) return packet;
    var menu =
        update.getContainerId() == player.inventoryMenu.containerId
            ? player.inventoryMenu
            : player.containerMenu;
    int slot = update.getSlot();
    if (menu.containerId != update.getContainerId()
        || !ItemSkinPacketStack.isHeld(player.getInventory(), menu, slot)
        || !ItemSkinPacketStack.shouldHide(player, update.getItem())) return packet;

    var copy =
        new ClientboundContainerSetSlotPacket(
            menu.containerId, update.getStateId(), slot, update.getItem());
    ItemSkinPacketStack.hide(copy.getItem());
    return copy;
  }
}
