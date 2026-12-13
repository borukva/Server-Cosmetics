package ua.zefir.servercosmetics.datafixer;

import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;
import ua.zefir.servercosmetics.data.CosmeticComponent;
import ua.zefir.servercosmetics.data.CosmeticComponents;

public class NbtDataFixer {
  public static final String OLD_NBT_KEY_ITEM_SKIN_ID = "itemSkinsID";
  public static final String NEW_NBT_KEY_CUSTOM_ITEM_ID = "cosmeticItemId";

  public static @Nullable CosmeticComponent readCosmeticComponent(ItemInstance stack) {
    var component = stack.get(CosmeticComponents.COSMETIC);
    if (component != null) return component;
    var data = stack.get(DataComponents.CUSTOM_DATA);
    if (data == null) return null;
    var tag = data.copyTag();
    String key =
        tag.contains(NEW_NBT_KEY_CUSTOM_ITEM_ID)
            ? NEW_NBT_KEY_CUSTOM_ITEM_ID
            : OLD_NBT_KEY_ITEM_SKIN_ID;
    return readLegacyComponent(tag, key);
  }

  public static boolean migrateCosmeticComponent(ItemStack stack) {
    if (stack.isEmpty() || stack.has(CosmeticComponents.COSMETIC)) return false;
    var component = readCosmeticComponent(stack);
    if (component == null) return false;
    stack.set(CosmeticComponents.COSMETIC, component);
    var tag = stack.get(DataComponents.CUSTOM_DATA).copyTag();
    var old = readLegacyComponent(tag, OLD_NBT_KEY_ITEM_SKIN_ID);
    if (tag.contains(NEW_NBT_KEY_CUSTOM_ITEM_ID)
        && tag.contains(OLD_NBT_KEY_ITEM_SKIN_ID)
        && !component.equals(old)) return true;
    tag.remove(NEW_NBT_KEY_CUSTOM_ITEM_ID);
    tag.remove(OLD_NBT_KEY_ITEM_SKIN_ID);
    stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    return true;
  }

  private static @Nullable CosmeticComponent readLegacyComponent(CompoundTag tag, String key) {
    String value = tag.getString(key).orElse(null);
    if (value == null) return null;
    try {
      return new CosmeticComponent(value, Optional.empty());
    } catch (IllegalArgumentException exception) {
      return null;
    }
  }

  public static void removeLegacyCosmeticIds(ItemStack stack) {
    var data = stack.get(DataComponents.CUSTOM_DATA);
    if (data == null) return;
    var tag = data.copyTag();
    boolean changed = false;
    for (String key : new String[] {NEW_NBT_KEY_CUSTOM_ITEM_ID, OLD_NBT_KEY_ITEM_SKIN_ID}) {
      if (readLegacyComponent(tag, key) == null) continue;
      tag.remove(key);
      changed = true;
    }
    if (changed) stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
  }
}
