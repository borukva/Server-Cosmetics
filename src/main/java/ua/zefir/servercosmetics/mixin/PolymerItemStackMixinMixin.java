package ua.zefir.servercosmetics.mixin;

import com.bawnorton.mixinsquared.TargetHandler;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import ua.zefir.servercosmetics.cosmetic.ItemSkinPacketStack;
import ua.zefir.servercosmetics.util.Utils;

@Mixin(value = ItemStack.class, priority = 1500)
public class PolymerItemStackMixinMixin implements ItemSkinPacketStack {
  @Unique private boolean servercosmetics$hideSkin;

  @Override
  public void servercosmetics$hideSkin() {
    servercosmetics$hideSkin = true;
  }

  @Override
  public boolean servercosmetics$isSkinHidden() {
    return servercosmetics$hideSkin;
  }

  @TargetHandler(
      mixin = "eu.pb4.polymer.core.mixin.item.ItemStackMixin",
      name = "lambda$patchCodec$2")
  @WrapOperation(
      method = {"@MixinSquared:Handler"},
      at =
          @At(
              value = "INVOKE",
              target =
                  "Leu/pb4/polymer/core/api/item/PolymerItemUtils;getPolymerItemStack(Lnet/minecraft/world/item/ItemStack;Lnet/fabricmc/fabric/api/networking/v1/context/PacketContext;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"))
  private static ItemStack filterSerializedStack(
      ItemStack itemStack,
      PacketContext context,
      HolderLookup.Provider lookup,
      Operation<ItemStack> original) {
    return Utils.filterItemStack(itemStack, original.call(itemStack, context, lookup));
  }
}
