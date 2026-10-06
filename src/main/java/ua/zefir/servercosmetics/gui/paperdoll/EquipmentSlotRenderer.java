package ua.zefir.servercosmetics.gui.paperdoll;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ua.zefir.servercosmetics.data.ItemType;

public class EquipmentSlotRenderer {

  public static ItemStack getPlaceholderItem(ItemType type, Identifier modelPath) {
    ItemStack stack =
        switch (type) {
          case HAT, HAT_BODY_COSMETIC -> new ItemStack(Items.LEATHER_HELMET);
          case HELMET -> new ItemStack(Items.IRON_HELMET);
          case CHESTPLATE, CHESTPLATE_BODY_COSMETIC -> new ItemStack(Items.IRON_CHESTPLATE);
          case LEGGINGS, LEGGINGS_BODY_COSMETIC -> new ItemStack(Items.IRON_LEGGINGS);
          case BOOTS, BOOTS_BODY_COSMETIC -> new ItemStack(Items.IRON_BOOTS);
          case BODY_COSMETIC -> new ItemStack(Items.ARMOR_STAND);
          case ITEM_SKIN -> new ItemStack(Items.PAPER);
        };
    if (modelPath != null) {
      stack.set(DataComponents.ITEM_MODEL, modelPath);
    }
    return stack;
  }
}
