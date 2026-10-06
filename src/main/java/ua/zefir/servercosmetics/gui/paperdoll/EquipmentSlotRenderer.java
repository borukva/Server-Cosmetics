package ua.zefir.servercosmetics.gui.paperdoll;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig.EquipmentSlot;
import ua.zefir.servercosmetics.util.ItemBuilder;

public class EquipmentSlotRenderer {

  public static ItemStack getPlaceholderItem(EquipmentSlot slot) {
    ItemStack stack =
        ItemBuilder.fromId(slot.itemId.toString())
            .name(slot.displayNameComponent)
            .lore(slot.loreComponents)
            .build();
    if (slot.modelPath != null) {
      stack.set(DataComponents.ITEM_MODEL, slot.modelPath);
    }
    return stack;
  }
}
