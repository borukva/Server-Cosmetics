package ua.zefir.servercosmetics.gui.paperdoll;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.datagen.RuntimeModelManager;

public class PresetIconRenderer {
  private static final int PRESET_COUNT = 6;

  public static void registerModels() {
    RuntimeModelManager.requestItemModel(createModelId(0, false).getPath(), false, 0);
    for (int i = 0; i < PRESET_COUNT; i++) {
      RuntimeModelManager.requestItemModel(createModelId(i, true).getPath(), false, 0);
    }
  }

  public static @Nullable Identifier getModelId(int presetIndex, boolean saved) {
    if (presetIndex < 0 || presetIndex >= PRESET_COUNT) {
      return null;
    }
    return createModelId(presetIndex, saved);
  }

  private static Identifier createModelId(int presetIndex, boolean saved) {
    return Identifier.fromNamespaceAndPath(
        ModInit.MOD_ID, saved ? "preset_icon_saved" + (presetIndex + 1) : "preset_icon_none");
  }

  public static ItemStack getDisplayItem(int presetIndex, boolean saved) {
    ItemStack stack = new ItemStack(Items.PAPER);
    Identifier model = getModelId(presetIndex, saved);
    if (model != null) {
      stack.set(DataComponents.ITEM_MODEL, model);
    }
    return stack;
  }
}
