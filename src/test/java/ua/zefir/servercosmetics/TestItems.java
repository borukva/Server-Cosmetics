package ua.zefir.servercosmetics;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.Equippable;

public final class TestItems {
  public static ItemStack decorated(Item item) {
    var stack = new ItemStack(item, 2);
    stack.set(DataComponents.CUSTOM_NAME, Component.literal("Original item"));
    stack.set(DataComponents.ITEM_MODEL, Identifier.parse("othermod:original"));
    stack.set(
        DataComponents.CUSTOM_MODEL_DATA,
        new CustomModelData(List.of(17f), List.of(true), List.of("othermod"), List.of(0x123456)));
    stack.set(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.HEAD).build());
    stack.set(DataComponents.DAMAGE, 17);
    stack.set(DataComponents.DYED_COLOR, new DyedItemColor(0x123456));
    CustomData.update(
        DataComponents.CUSTOM_DATA,
        stack,
        tag -> {
          tag.putString("unrelated", "preserved");
          tag.putBoolean("cosmeticSkinDisabled", true);
        });
    return stack;
  }
}
