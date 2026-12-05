package ua.zefir.servercosmetics.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.entity.EquipmentSlot;
import ua.zefir.servercosmetics.ModInit;

public class CustomItemModelGenerator {

  public static Map<String, byte[]> generateSimpleItemModel(String itemId) {
    Map<String, byte[]> models = new HashMap<>();
    String texturePath = ModInit.MOD_ID + ":item/" + itemId;

    JsonObject textureModel = createBaseModelJson(texturePath);
    models.put(
        "assets/servercosmetics/models/item/" + itemId + ".json",
        textureModel.toString().getBytes(StandardCharsets.UTF_8));

    JsonObject itemDefinition = createSimpleModelDefinition(itemId);
    models.put(
        "assets/servercosmetics/items/" + itemId + ".json",
        itemDefinition.toString().getBytes(StandardCharsets.UTF_8));

    return models;
  }

  public static Map<String, byte[]> generateDyeableItemModel(String itemId, int defaultColor) {
    Map<String, byte[]> models = new HashMap<>();
    String texturePath = ModInit.MOD_ID + ":item/" + itemId;
    String modelLocation = ModInit.MOD_ID + ":item/" + itemId;

    JsonObject textureModel = createBaseModelJson(texturePath);
    models.put(
        "assets/servercosmetics/models/item/" + itemId + ".json",
        textureModel.toString().getBytes(StandardCharsets.UTF_8));

    JsonObject itemDefinition = createDyeableModelDefinition(modelLocation, defaultColor);
    models.put(
        "assets/servercosmetics/items/" + itemId + ".json",
        itemDefinition.toString().getBytes(StandardCharsets.UTF_8));

    return models;
  }

  public static Map<String, byte[]> generateArmorModels(
      String cosmeticId, EquipmentSlot slot, boolean dyeable, int defaultColor) {
    Map<String, byte[]> generatedModels = new HashMap<>();

    String slotName = slot.getName().toLowerCase();
    String modelName = cosmeticId + "_" + slotName;

    JsonObject equipmentJson = generateEquipmentDefinition(cosmeticId, dyeable, defaultColor);
    generatedModels.put(
        "assets/servercosmetics/equipment/" + modelName + ".json",
        equipmentJson.toString().getBytes(StandardCharsets.UTF_8));

    String baseTexturePath = ModInit.MOD_ID + ":item/" + modelName;

    JsonObject baseModelJson = createBaseModelJson(baseTexturePath);
    generatedModels.put(
        "assets/servercosmetics/models/item/" + modelName + ".json",
        baseModelJson.toString().getBytes(StandardCharsets.UTF_8));

    JsonObject itemDefinition =
        dyeable
            ? createDyeableModelDefinition(ModInit.MOD_ID + ":item/" + modelName, defaultColor)
            : createSimpleModelDefinition(modelName);
    generatedModels.put(
        "assets/servercosmetics/items/" + modelName + ".json",
        itemDefinition.toString().getBytes(StandardCharsets.UTF_8));

    return generatedModels;
  }

  // --- JSON Construction Helpers ---

  private static JsonObject generateEquipmentDefinition(
      String cosmeticId, boolean dyeable, int defaultColor) {
    JsonObject root = new JsonObject();
    JsonObject layers = new JsonObject();

    String textureId = ModInit.MOD_ID + ":" + cosmeticId;

    layers.add("humanoid", createLayerList(textureId, dyeable, defaultColor));

    layers.add("humanoid_leggings", createLayerList(textureId, dyeable, defaultColor));

    root.add("layers", layers);
    return root;
  }

  private static JsonArray createLayerList(String textureId, boolean dyeable, int defaultColor) {
    JsonArray list = new JsonArray();
    JsonObject layerEntry = new JsonObject();

    layerEntry.addProperty("texture", textureId);
    if (dyeable) {
      JsonObject dye = new JsonObject();
      dye.addProperty("color_when_undyed", defaultColor);
      layerEntry.add("dyeable", dye);
    }

    list.add(layerEntry);
    return list;
  }

  private static JsonObject createSimpleModelDefinition(String modelId) {
    String modelLocation = ModInit.MOD_ID + ":item/" + modelId;
    JsonObject root = new JsonObject();
    JsonObject model = new JsonObject();
    model.addProperty("type", "minecraft:model");
    model.addProperty("model", modelLocation);
    root.add("model", model);
    return root;
  }

  private static JsonObject createDyeableModelDefinition(String modelId, int defaultColor) {
    JsonObject root = new JsonObject();
    JsonObject model = new JsonObject();
    model.addProperty("type", "minecraft:model");
    model.addProperty("model", modelId);

    JsonArray tintsArray = new JsonArray();
    JsonObject tintObject = new JsonObject();
    tintObject.addProperty("type", "minecraft:dye");
    tintObject.addProperty("default", defaultColor);
    tintsArray.add(tintObject);

    model.add("tints", tintsArray);
    root.add("model", model);
    return root;
  }

  private static JsonObject createBaseModelJson(String layer0) {
    JsonObject root = new JsonObject();
    root.addProperty("parent", "minecraft:item/generated");
    JsonObject textures = new JsonObject();
    textures.addProperty("layer0", layer0);
    root.add("textures", textures);
    return root;
  }
}
