package ua.zefir.servercosmetics.cosmetic;

import com.google.common.collect.Lists;
import com.mojang.datafixers.util.Pair;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.database.DatabaseManager;
import ua.zefir.servercosmetics.util.Utils;

public class ArmorCosmetic implements Cosmetic {

  private final ServerPlayer player;
  private final ItemType slotType;
  private ItemStack cosmeticItemStack = ItemStack.EMPTY;
  private final BodyCosmetic bodyCosmeticDelegate;

  public ArmorCosmetic(ServerPlayer player, ItemType itemType) {
    this.player = player;
    this.slotType = itemType;
    this.bodyCosmeticDelegate = new BodyCosmetic(player, itemType.bodyCosmeticType());
  }

  @Override
  public void equip(ItemStack newCosmeticStack, ItemType newType) {
    if (!bodyCosmeticDelegate.getCosmeticItemStack().isEmpty()) {
      this.bodyCosmeticDelegate.unequip();
    }

    if (newType.isArmorBodyCosmetic()) {
      this.cosmeticItemStack = ItemStack.EMPTY;
      this.bodyCosmeticDelegate.equip(newCosmeticStack.copy(), newType);
      DatabaseManager.setCosmetic(player, slotType, ItemStack.EMPTY);
    } else {
      this.cosmeticItemStack = newCosmeticStack.copy();
      DatabaseManager.setCosmetic(this.player, slotType, this.cosmeticItemStack);
      DatabaseManager.setCosmetic(player, slotType.bodyCosmeticType(), ItemStack.EMPTY);
    }

    updateArmorView();
  }

  @Override
  public void init() {
    ItemStack stackFromDb = DatabaseManager.getCosmeticItemStack(player, slotType);
    if (stackFromDb.isEmpty()) {
      stackFromDb = DatabaseManager.getCosmeticItemStack(player, slotType.bodyCosmeticType());
      equip(stackFromDb, slotType.bodyCosmeticType());
    } else {
      equip(stackFromDb, slotType);
    }
  }

  @Override
  public void tick() {
    if (cosmeticItemStack.isEmpty() && bodyCosmeticDelegate.getCosmeticItemStack().isEmpty()) {
      return;
    }

    if (!bodyCosmeticDelegate.getCosmeticItemStack().isEmpty()) {
      bodyCosmeticDelegate.tick();
    } else {
      updateArmorView();
    }
  }

  @Override
  public ItemType getItemType() {
    return slotType;
  }

  @Override
  public void onUnload() {
    if (!bodyCosmeticDelegate.getCosmeticItemStack().isEmpty()) {
      this.bodyCosmeticDelegate.unequip();
    }
    updateArmorView();
  }

  @Nullable
  public Entity getBodyCosmeticModel() {
    if (!bodyCosmeticDelegate.getCosmeticItemStack().isEmpty()) {
      return bodyCosmeticDelegate.getBodyCosmeticsModel();
    }
    return null;
  }

  private void updateArmorView() {
    if (player.isRemoved()) {
      return;
    }

    EquipmentSlot slot = getEquipmentSlotFor(this.slotType);
    ItemStack cosmeticStack = this.cosmeticItemStack;
    ItemStack realStack = player.getItemBySlot(slot);

    ItemStack stackForDisplay =
        cosmeticStack.isEmpty()
            ? realStack
            : Utils.reflectRealDurability(cosmeticStack.copy(), realStack);

    sendInventorySlotPacket(player, getSlotFor(this.slotType), stackForDisplay);

    List<Pair<EquipmentSlot, ItemStack>> equipmentList =
        Lists.newArrayList(Pair.of(slot, stackForDisplay.copy()));
    player
        .level()
        .getChunkSource()
        .sendToTrackingPlayersAndSelf(
            player, new ClientboundSetEquipmentPacket(player.getId(), equipmentList));
  }

  public static int getSlotFor(ItemType type) {
    return type.armorInventoryMenuSlot();
  }

  public static ItemType getItemTypeForSlot(EquipmentSlot slot) {
    return ItemType.fromEquipmentSlot(slot);
  }

  public static EquipmentSlot getEquipmentSlotFor(ItemType type) {
    return type.equipmentSlot();
  }

  public static void sendInventorySlotPacket(
      ServerPlayer player, int slot, ItemStack targetItemStack) {
    player.connection.send(
        new ClientboundContainerSetSlotPacket(
            player.inventoryMenu.containerId,
            player.inventoryMenu.incrementStateId(),
            slot,
            targetItemStack));
  }

  @Override
  public ItemStack getCosmeticItemStack() {
    return bodyCosmeticDelegate.getCosmeticItemStack().isEmpty()
        ? cosmeticItemStack
        : bodyCosmeticDelegate.getCosmeticItemStack();
  }
}
