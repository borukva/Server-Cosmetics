package ua.zefir.servercosmetics.data;

import static ua.zefir.servercosmetics.ModInit.id;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.NEW_NBT_KEY_CUSTOM_ITEM_ID;

import java.nio.file.Path;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.config.ConfigManager;
import ua.zefir.servercosmetics.config.Json5ConfigStore;
import ua.zefir.servercosmetics.config.MainConfig;
import ua.zefir.servercosmetics.util.ItemBuilder;
import ua.zefir.servercosmetics.util.Utils;

public class CustomItemRegistry {

  private static final CustomItemCatalog catalog = new CustomItemCatalog();

  public static void initialize() {
    loadAllCosmetics();
    loadAllItemSkins();
  }

  public static void reloadAll() {
    catalog.clear();
    initialize();
    materializeAll();
  }

  public static void reloadCosmetics() {
    catalog.removeIf(entry -> entry.type() != ItemType.ITEM_SKIN);
    loadAllCosmetics();
    materializeAll();
  }

  public static void reloadItemSkins() {
    catalog.removeIf(entry -> entry.type() == ItemType.ITEM_SKIN);
    loadAllItemSkins();
    materializeAll();
  }

  private static void loadAllCosmetics() {
    Path cosmeticsDir = MainConfig.SERVER_COSMETICS_DIR.resolve("Cosmetics");
    loadItemsFromDirectory(cosmeticsDir);
  }

  private static void loadAllItemSkins() {
    Path itemSkinsDir = MainConfig.SERVER_COSMETICS_DIR.resolve("ItemSkins");
    loadItemsFromDirectory(itemSkinsDir);
  }

  private static int getDefaultDyeColor() {
    return ConfigManager.COSMETICS_GUI_CONFIG.colorPicker.defaultColorValue;
  }

  private static void loadItemsFromDirectory(Path directory) {
    CustomItemDefinitionLoader.load(directory, CustomItemRegistry::processItemFile);
  }

  private static void processItemFile(Path filePath) throws Exception {
    CustomItemDefinition definition =
        Json5ConfigStore.fromObject(
            Json5ConfigStore.loadObject(filePath), CustomItemDefinition.class);

    String fileName = filePath.getFileName().toString();
    String itemId = fileName.substring(0, fileName.lastIndexOf('.'));
    itemId =
        itemId
            .replace("_helmet", "_head")
            .replace("_chestplate", "_chest")
            .replace("_leggings", "_legs")
            .replace("_boots", "_feet");

    String typeStr = definition.type;
    boolean isItemSkin =
        typeStr == null || ItemType.valueOf(typeStr.toUpperCase()) == ItemType.ITEM_SKIN;

    String permission = definition.permission;
    if (permission == null || permission.isEmpty()) {
      //            ModInit.LOGGER.error("Error loading {}: 'permission' not defined.", fileName);
      if (isItemSkin) {
        permission = ModInit.MOD_ID + ".item_skin." + itemId;
      } else {
        permission = ModInit.MOD_ID + "." + typeStr.toLowerCase() + "." + itemId;
      }
    }

    if (isItemSkin) {
      loadItemSkin(definition, itemId, permission, fileName);
    } else {
      loadCosmetic(definition, itemId, permission, fileName, typeStr);
    }
  }

  private static void loadItemSkin(
      CustomItemDefinition definition, String itemId, String permission, String fileName) {
    Component displayName = parseDisplayName(definition, fileName);
    List<Component> lore = parseLore(definition);
    boolean dyeable = definition.isDyeable();
    int sortingPriority = definition.sortingPriority;
    List<String> targetMaterials = definition.materials();

    if (targetMaterials.isEmpty()) {
      ModInit.LOGGER.error(
          "Error loading item skin {}: 'material' (list or string) not defined.", fileName);
      return;
    }

    for (String materialKey : targetMaterials) {
      String formattedMaterial = formatMaterialId(materialKey);

      Supplier<ItemStack> itemStack =
          () ->
              ItemBuilder.fromId(formattedMaterial)
                  .applyCosmeticLogic(itemId, dyeable, getDefaultDyeColor())
                  .name(displayName)
                  .lore(lore)
                  .customData(NEW_NBT_KEY_CUSTOM_ITEM_ID, itemId + "_" + formattedMaterial)
                  .build();

      CustomItemEntry entry =
          new CustomItemEntry(
              itemId + "_" + formattedMaterial,
              permission,
              displayName,
              itemStack,
              ItemType.ITEM_SKIN,
              formattedMaterial,
              sortingPriority,
              null,
              dyeable,
              null);
      catalog.add(entry);
    }
  }

  private static void loadCosmetic(
      CustomItemDefinition definition,
      String itemId,
      String permission,
      String fileName,
      String typeStr) {
    ItemType type = ItemType.valueOf(typeStr.toUpperCase());
    Component displayName = parseDisplayName(definition, fileName);
    List<Component> lore = parseLore(definition);
    boolean dyeable = definition.isDyeable();
    int sortingPriority = definition.sortingPriority;

    String baseItemMaterial = parseBaseMaterial(definition, type);
    if (baseItemMaterial == null) {
      ModInit.LOGGER.debug(
          "'material' not defined in cosmetic {}, using paper as fallback", fileName);
      baseItemMaterial = "minecraft:paper";
    }

    String formattedMaterial = formatMaterialId(baseItemMaterial);

    Supplier<ItemStack> itemStack =
        () ->
            ItemBuilder.fromId(formattedMaterial)
                .applyCosmeticLogic(itemId, dyeable, getDefaultDyeColor())
                .name(displayName)
                .lore(lore)
                .customData(NEW_NBT_KEY_CUSTOM_ITEM_ID, itemId)
                .build();

    CustomItemEntry entry =
        createCosmeticEntry(
            definition,
            itemId,
            permission,
            displayName,
            itemStack,
            type,
            formattedMaterial,
            sortingPriority,
            dyeable);
    catalog.add(entry);
  }

  private static CustomItemEntry createCosmeticEntry(
      CustomItemDefinition definition,
      String itemId,
      String permission,
      Component displayName,
      Supplier<ItemStack> itemStack,
      ItemType type,
      String baseItemMaterial,
      int sortingPriority,
      boolean dyeable) {
    BodyCosmeticsData bodyData;
    return switch (type) {
      case BODY_COSMETIC -> {
        bodyData = createBodyCosmeticsData(definition, itemId, type);
        yield new CustomItemEntry(
            itemId,
            permission,
            displayName,
            itemStack,
            type,
            baseItemMaterial,
            sortingPriority,
            definition.sortGroup,
            dyeable,
            bodyData);
      }
      case HAT_BODY_COSMETIC,
          CHESTPLATE_BODY_COSMETIC,
          LEGGINGS_BODY_COSMETIC,
          BOOTS_BODY_COSMETIC -> {
        bodyData = createBodyCosmeticsData(definition, itemId, type);
        yield new CustomItemEntry(
            itemId,
            permission,
            displayName,
            itemStack,
            type,
            baseItemMaterial,
            sortingPriority,
            definition.sortGroup,
            dyeable,
            bodyData);
      }
      case HELMET, CHESTPLATE, LEGGINGS, BOOTS ->
          new CustomItemEntry(
              itemId,
              permission,
              displayName,
              itemStack,
              type,
              baseItemMaterial,
              sortingPriority,
              definition.sortGroup,
              dyeable,
              null);
      default -> // HAT and other types
          new CustomItemEntry(
              itemId,
              permission,
              displayName,
              itemStack,
              type,
              baseItemMaterial,
              sortingPriority,
              definition.sortGroup,
              dyeable,
              null);
    };
  }

  /** Creates a BodyCosmeticsData object from configuration properties. */
  private static BodyCosmeticsData createBodyCosmeticsData(
      CustomItemDefinition definition, String itemId, ItemType type) {
    boolean mirrored = definition.isMirrored;
    boolean autoAlignment = definition.autoAlignment;
    boolean autoscale = definition.autoscale;
    return new BodyCosmeticsData(
        id("item/" + itemId + "_sneaking"),
        definition.offsetWhenSneaking,
        loadVector(
            definition, "rendering.normal.rotation", mirrored ? List.of(0, -180, 0) : null, itemId),
        loadVector(
            definition,
            "rendering.normal.translation",
            autoAlignment ? getDefaultNormalTranslation(type) : null,
            itemId),
        loadVector(
            definition,
            "rendering.sneaking.rotation",
            mirrored ? List.of(-28, -180, 0) : List.of(-28, 0, 0),
            itemId),
        loadVector(
            definition,
            "rendering.sneaking.translation",
            autoAlignment ? getDefaultSneakingTranslation(type) : null,
            itemId),
        loadVector(
            definition, "rendering.scale", autoscale ? List.of(1.45, 1.45, 1.45) : null, itemId));
  }

  private static List<Number> loadVector(
      CustomItemDefinition definition, String path, List<Number> fallback, String itemId) {
    List<Double> configured =
        definition.rendering == null
            ? null
            : switch (path) {
              case "rendering.normal.rotation" ->
                  definition.rendering.normal == null ? null : definition.rendering.normal.rotation;
              case "rendering.normal.translation" ->
                  definition.rendering.normal == null
                      ? null
                      : definition.rendering.normal.translation;
              case "rendering.sneaking.rotation" ->
                  definition.rendering.sneaking == null
                      ? null
                      : definition.rendering.sneaking.rotation;
              case "rendering.sneaking.translation" ->
                  definition.rendering.sneaking == null
                      ? null
                      : definition.rendering.sneaking.translation;
              case "rendering.scale" -> definition.rendering.scale;
              default -> null;
            };
    if (configured == null) {
      return fallback;
    }
    if (configured.isEmpty()) {
      return null;
    }
    if (configured.size() != 3) {
      ModInit.LOGGER.warn(
          "Cosmetic {} has invalid '{}'; expected a list of three numbers.", itemId, path);
      return fallback;
    }
    return new ArrayList<>(configured);
  }

  private static List<Number> getDefaultNormalTranslation(ItemType type) {
    return switch (type) {
      case BODY_COSMETIC, HAT_BODY_COSMETIC, CHESTPLATE_BODY_COSMETIC -> List.of(0, -56.5, 2.15);
      case LEGGINGS_BODY_COSMETIC -> List.of(0, -69.25, 2.15);
      case BOOTS_BODY_COSMETIC -> List.of(0, -79.25, 2.15);
      default -> null;
    };
  }

  private static List<Number> getDefaultSneakingTranslation(ItemType type) {
    return switch (type) {
      case BODY_COSMETIC, HAT_BODY_COSMETIC, CHESTPLATE_BODY_COSMETIC -> List.of(0, -56.5, 4.15);
      case LEGGINGS_BODY_COSMETIC -> List.of(0, -65, 8.15);
      case BOOTS_BODY_COSMETIC -> List.of(0, -75, 8.15);
      default -> null;
    };
  }

  private static Component parseDisplayName(CustomItemDefinition definition, String fileName) {
    String name = definition.displayName;
    if (name == null) {
      ModInit.LOGGER.warn(
          "Cosmetic {}: 'displayName' not defined. Using empty display name.", fileName);
      return Utils.formatDisplayName("");
    }
    return Utils.formatDisplayName(name);
  }

  private static List<Component> parseLore(CustomItemDefinition definition) {
    List<String> loreStrings = definition.lore == null ? List.of() : definition.lore;
    return loreStrings.stream()
        .<Component>map(line -> Utils.formatDisplayName(line).copy().withStyle(ChatFormatting.GRAY))
        .toList();
  }

  private static String parseBaseMaterial(CustomItemDefinition definition, ItemType type) {
    return switch (type) {
      case HELMET, CHESTPLATE, LEGGINGS, BOOTS -> "leather_" + type.name().toLowerCase();
      default -> {
        List<String> materials = definition.materials();
        yield materials.isEmpty() ? null : materials.getFirst();
      }
    };
  }

  private static String formatMaterialId(String materialId) {
    if (materialId != null && !materialId.contains(":")) {
      return "minecraft:" + materialId.toLowerCase();
    }
    return materialId;
  }

  // --- Accessor methods ---

  public static CustomItemEntry getCosmetic(String id) {
    return catalog.get(id);
  }

  public static List<CustomItemEntry> getCosmeticsList() {
    return catalog.entries();
  }

  public static void materializeAll() {
    catalog.materializeAll();
  }

  public static List<CustomItemEntry> getAllCosmeticsForType(ItemType type) {
    return catalog.forType(type);
  }
}
