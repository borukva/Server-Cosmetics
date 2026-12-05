package ua.zefir.servercosmetics.datafixer;

import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

public class NbtDataFixer {
  public static final String OLD_NBT_KEY_ITEM_SKIN_ID = "itemSkinsID";
  public static final String NEW_NBT_KEY_CUSTOM_ITEM_ID = "cosmeticItemId";
  public static final String ITEM_SKIN_DISABLED_KEY = "cosmeticSkinDisabled";

  public static @Nullable String getCosmeticItemId(CompoundTag tag) {
    if (tag.contains(NEW_NBT_KEY_CUSTOM_ITEM_ID)) {
      return tag.getStringOr(NEW_NBT_KEY_CUSTOM_ITEM_ID, "unknown");
    }
    return tag.getString(OLD_NBT_KEY_ITEM_SKIN_ID).orElse(null);
  }

  public static boolean migrateLegacyId(CompoundTag tag) {
    if (!tag.contains(OLD_NBT_KEY_ITEM_SKIN_ID)) {
      return false;
    }

    if (!tag.contains(NEW_NBT_KEY_CUSTOM_ITEM_ID)) {
      String legacyId = tag.getStringOr(OLD_NBT_KEY_ITEM_SKIN_ID, "unknown");
      tag.putString(NEW_NBT_KEY_CUSTOM_ITEM_ID, legacyId);
    }
    tag.remove(OLD_NBT_KEY_ITEM_SKIN_ID);
    return true;
  }
}
