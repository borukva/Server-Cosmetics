package ua.zefir.servercosmetics.mixin;

import com.mojang.datafixers.util.Pair;
import eu.pb4.polymer.core.impl.interfaces.EntityAttachedPacket;
import java.util.ArrayList;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import ua.zefir.servercosmetics.cosmetic.ItemSkinPacketStack;

@Mixin(value = EntityAttachedPacket.class, remap = false)
public interface PolymerEntityAttachedPacketMixin {
  // Polymer attaches the wearer for both pairing and equipment broadcasts.
  @ModifyVariable(method = "setIfEmpty", at = @At("HEAD"), argsOnly = true)
  private static Object servercosmetics$prepareHandSkins(
      Object packet, Object original, Entity wearer) {
    if (!(packet instanceof ClientboundSetEquipmentPacket equipment)
        || !(wearer instanceof ServerPlayer player)
        || equipment.getEntity() != player.getId()
        || EntityAttachedPacket.get(packet) != null) return packet;

    var slots = equipment.getSlots();
    var prepared = slots;
    for (int i = 0; i < slots.size(); i++) {
      var pair = slots.get(i);
      if (!ItemSkinPacketStack.shouldHide(player, pair.getFirst(), pair.getSecond())) continue;
      if (prepared == slots) prepared = new ArrayList<>(slots);
      var copy = pair.getSecond().copy();
      ItemSkinPacketStack.hide(copy);
      prepared.set(i, Pair.of(pair.getFirst(), copy));
    }
    return prepared == slots ? packet : new ClientboundSetEquipmentPacket(player.getId(), prepared);
  }
}
