package ua.zefir.servercosmetics.datagen;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import net.minecraft.world.entity.EquipmentSlot;
import ua.zefir.servercosmetics.ModInit;

public class RuntimeModelManager {
  private static final Map<String, Map<EquipmentSlot, ArmorModelSettings>> requestedArmorModels =
      new ConcurrentHashMap<>();

  private record ArmorModelSettings(boolean dyeable, int defaultColor) {}

  private static final Set<String> requestedItemModels = ConcurrentHashMap.newKeySet();
  private static final Map<String, Integer> requestedDyeableItemModels = new ConcurrentHashMap<>();

  public static void requestArmorModel(
      String cosmeticId, EquipmentSlot slot, boolean dyeable, int defaultColor) {
    requestedArmorModels
        .computeIfAbsent(cosmeticId, _ -> new ConcurrentHashMap<>())
        .put(slot, new ArmorModelSettings(dyeable, defaultColor));
  }

  public static void requestItemModel(String modelId, boolean dyeable, int defaultColor) {
    if (dyeable) {
      requestedItemModels.remove(modelId);
      requestedDyeableItemModels.put(modelId, defaultColor);
    } else {
      requestedDyeableItemModels.remove(modelId);
      requestedItemModels.add(modelId);
    }
  }

  public static void clearRequestedModels() {
    requestedArmorModels.clear();
    requestedItemModels.clear();
    requestedDyeableItemModels.clear();
  }

  public static void generateAndProvideModels(BiConsumer<String, byte[]> provider) {
    if (requestedArmorModels.isEmpty()
        && requestedItemModels.isEmpty()
        && requestedDyeableItemModels.isEmpty()) {
      return;
    }

    ModInit.LOGGER.info(
        "Generating runtime models: {} armor sets, {} simple items.",
        requestedArmorModels.size(),
        requestedItemModels.size());

    for (String modelId : requestedItemModels) {
      Map<String, byte[]> models = CustomItemModelGenerator.generateSimpleItemModel(modelId);
      provideModels(models, provider);
    }

    for (Map.Entry<String, Integer> entry : requestedDyeableItemModels.entrySet()) {
      Map<String, byte[]> models =
          CustomItemModelGenerator.generateDyeableItemModel(entry.getKey(), entry.getValue());
      provideModels(models, provider);
    }

    for (var model : requestedArmorModels.entrySet()) {
      for (var equipment : model.getValue().entrySet()) {
        ArmorModelSettings settings = equipment.getValue();
        Map<String, byte[]> models =
            CustomItemModelGenerator.generateArmorModels(
                model.getKey(), equipment.getKey(), settings.dyeable(), settings.defaultColor());
        provideModels(models, provider);
      }
    }
  }

  private static void provideModels(
      Map<String, byte[]> models, BiConsumer<String, byte[]> provider) {
    if (provider == null) return;
    models.forEach(provider);
  }
}
