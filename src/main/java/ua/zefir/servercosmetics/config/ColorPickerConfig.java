package ua.zefir.servercosmetics.config;

import static ua.zefir.servercosmetics.ModInit.id;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import org.simpleyaml.configuration.file.YamlFile;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.datagen.RuntimeModelManager;
import ua.zefir.servercosmetics.util.Utils;

public class ColorPickerConfig {

  private static final float DEFAULT_INITIAL_SATURATION = 100.0F;
  private static final float DEFAULT_MINIMUM_SATURATION = 15.0F;
  private static final float DEFAULT_MAXIMUM_SATURATION = 100.0F;
  private static final float DEFAULT_MINIMUM_BRIGHTNESS = 0.1F;
  private static final float DEFAULT_MAXIMUM_BRIGHTNESS = 1.0F;
  private static final int DEFAULT_COLOR = 0xFFFFFF;
  private static final int DEFAULT_GUI_ROWS = 5;

  private int[] colorSlots;
  private int[] colorGradientSlots;
  private int colorInputSlot;
  private int colorOutputSlot;
  private String[] colorHexValues;
  private String colorPickerGUINameString;
  private float saturationAdjustmentValue;
  private String signType;
  private String paintItemModelPath;
  private ItemStack paintItemStack;
  private DyeColor signColor;
  private List<String> textLines;
  private String successMessageString;
  private String errorMessageString;
  private String confirmMessageString;
  private float initialSaturation;
  private float minimumSaturation;
  private float maximumSaturation;
  private float minimumBrightness;
  private float maximumBrightness;
  private int defaultColor;
  private int guiRows;
  private boolean replaceInventory;
  private Item carrierItem;

  public void addDefaults(YamlFile file) {
    file.addDefault("slots.colorInput", 28);
    file.addDefault("slots.colorOutput", 34);
    file.addDefault("paintItemModelPath", "paint_button");
    file.addDefault("slots.color", new int[] {21, 22, 23, 30, 31, 32, 39, 40, 41});
    file.addDefault("slots.colorGradient", new int[] {1, 2, 3, 4, 5, 6, 7});
    file.addDefault(
        "colorPicker.hexValues",
        new String[] {
          "ff0000", "ff7700", "ffff00", "ff0099", "ffffff", "09ff00", "8800ff", "0000ff", "00ffff"
        });
    file.addDefault("colorPicker.name", "Color Picker");
    file.addDefault("colorPicker.guiRows", DEFAULT_GUI_ROWS);
    file.addDefault("colorPicker.replaceInventory", true);
    file.addDefault("colorPicker.carrierItem", "minecraft:leather_horse_armor");
    file.addDefault("colorPicker.defaultColor", "FFFFFF");
    file.addDefault("colorPicker.saturationAdjustmentValue", 20.0F);
    file.addDefault("colorPicker.saturation.initial", DEFAULT_INITIAL_SATURATION);
    file.addDefault("colorPicker.saturation.minimum", DEFAULT_MINIMUM_SATURATION);
    file.addDefault("colorPicker.saturation.maximum", DEFAULT_MAXIMUM_SATURATION);
    file.addDefault("colorPicker.brightness.minimum", DEFAULT_MINIMUM_BRIGHTNESS);
    file.addDefault("colorPicker.brightness.maximum", DEFAULT_MAXIMUM_BRIGHTNESS);
    file.addDefault("colorPicker.messages.confirm", "Click to Confirm");
    file.addDefault("colorInput.signType", "minecraft:acacia_wall_sign");
    file.addDefault("colorInput.signColor", "WHITE");
    file.addDefault(
        "colorInput.textLines", List.of("Enter the color in", "HEX format", "Example: #FFFFFF"));
    file.addDefault("colorInput.messages.success", "&aColor successfully changed!");
    file.addDefault("colorInput.messages.error", "&cIncorrect color format!");
  }

  public void load(YamlFile file) {
    colorSlots = file.getIntegerList("slots.color").stream().mapToInt(Integer::intValue).toArray();
    colorGradientSlots =
        file.getIntegerList("slots.colorGradient").stream().mapToInt(Integer::intValue).toArray();
    colorInputSlot = file.getInt("slots.colorInput");
    colorOutputSlot = file.getInt("slots.colorOutput");
    colorHexValues = file.getStringList("colorPicker.hexValues").toArray(new String[0]);
    colorPickerGUINameString = file.getString("colorPicker.name");
    saturationAdjustmentValue =
        (float) file.getDouble("colorPicker.saturationAdjustmentValue", 20.0);
    minimumSaturation =
        (float) file.getDouble("colorPicker.saturation.minimum", DEFAULT_MINIMUM_SATURATION);
    maximumSaturation =
        (float) file.getDouble("colorPicker.saturation.maximum", DEFAULT_MAXIMUM_SATURATION);
    if (minimumSaturation < 0.0F
        || maximumSaturation > 100.0F
        || minimumSaturation > maximumSaturation) {
      ModInit.LOGGER.warn("Color picker saturation bounds are invalid; using defaults.");
      minimumSaturation = DEFAULT_MINIMUM_SATURATION;
      maximumSaturation = DEFAULT_MAXIMUM_SATURATION;
    }
    float configuredInitialSaturation =
        (float) file.getDouble("colorPicker.saturation.initial", DEFAULT_INITIAL_SATURATION);
    initialSaturation =
        Math.min(Math.max(configuredInitialSaturation, minimumSaturation), maximumSaturation);
    minimumBrightness =
        (float) file.getDouble("colorPicker.brightness.minimum", DEFAULT_MINIMUM_BRIGHTNESS);
    maximumBrightness =
        (float) file.getDouble("colorPicker.brightness.maximum", DEFAULT_MAXIMUM_BRIGHTNESS);
    if (minimumBrightness < 0.0F
        || maximumBrightness > 1.0F
        || minimumBrightness > maximumBrightness) {
      ModInit.LOGGER.warn("Color picker brightness bounds are invalid; using defaults.");
      minimumBrightness = DEFAULT_MINIMUM_BRIGHTNESS;
      maximumBrightness = DEFAULT_MAXIMUM_BRIGHTNESS;
    }
    defaultColor = parseDefaultColor(file.getString("colorPicker.defaultColor", "FFFFFF"));
    guiRows = file.getInt("colorPicker.guiRows", DEFAULT_GUI_ROWS);
    if (guiRows < 1 || guiRows > 6) {
      ModInit.LOGGER.warn("Invalid color picker guiRows '{}'; defaulting to 5.", guiRows);
      guiRows = DEFAULT_GUI_ROWS;
    }
    replaceInventory = file.getBoolean("colorPicker.replaceInventory", true);
    carrierItem = parseCarrierItem(file.getString("colorPicker.carrierItem"));
    confirmMessageString = file.getString("colorPicker.messages.confirm", "Click to Confirm");

    paintItemModelPath = file.getString("paintItemModelPath");
    if (paintItemModelPath != null && !paintItemModelPath.isEmpty()) {
      RuntimeModelManager.requestItemModel(paintItemModelPath, true, defaultColor);
      paintItemStack = null;
    } else {
      paintItemStack = null;
    }

    signType = file.getString("colorInput.signType");
    signColor = parseSignColor(file.getString("colorInput.signColor", "WHITE"));
    textLines = file.getStringList("colorInput.textLines");
    successMessageString = file.getString("colorInput.messages.success");
    errorMessageString = file.getString("colorInput.messages.error");
  }

  private ItemStack createPaintItemStack(String modelPath) {
    try {
      ItemStack stack = carrierItem.getDefaultInstance();
      stack.set(DataComponents.ITEM_MODEL, id(modelPath));
      stack.set(DataComponents.DYED_COLOR, new DyedItemColor(defaultColor));
      return stack;
    } catch (Exception e) {
      ModInit.LOGGER.error("Failed to create color picker carrier for model '{}'.", modelPath, e);
      return null;
    }
  }

  private static int parseDefaultColor(String configuredColor) {
    String normalized = configuredColor == null ? "" : configuredColor.trim().replace("#", "");
    try {
      int color = Integer.parseInt(normalized, 16);
      if (color < 0 || color > 0xFFFFFF) {
        throw new NumberFormatException("RGB value is out of range");
      }
      return color;
    } catch (NumberFormatException exception) {
      ModInit.LOGGER.warn(
          "Invalid color picker defaultColor '{}'; defaulting to FFFFFF.", configuredColor);
      return DEFAULT_COLOR;
    }
  }

  private static Item parseCarrierItem(String itemId) {
    Identifier identifier = itemId == null ? null : Identifier.tryParse(itemId);
    Item item = identifier == null ? Items.AIR : BuiltInRegistries.ITEM.getValue(identifier);
    if (item == Items.AIR) {
      ModInit.LOGGER.warn(
          "Invalid color picker carrierItem '{}'; defaulting to minecraft:leather_horse_armor.",
          itemId);
      return Items.LEATHER_HORSE_ARMOR;
    }
    return item;
  }

  private static DyeColor parseSignColor(String colorName) {
    try {
      return DyeColor.valueOf(colorName.toUpperCase());
    } catch (IllegalArgumentException e) {
      ModInit.LOGGER.warn("Invalid signColor '{}', defaulting to WHITE.", colorName);
      return DyeColor.WHITE;
    }
  }

  public int[] getColorSlots() {
    return colorSlots;
  }

  public int[] getColorGradientSlots() {
    return colorGradientSlots;
  }

  public int getColorInputSlot() {
    return colorInputSlot;
  }

  public int getColorOutputSlot() {
    return colorOutputSlot;
  }

  public String[] getColorHexValues() {
    return colorHexValues;
  }

  public Component getColorPickerGUIName() {
    return Utils.formatDisplayName(colorPickerGUINameString);
  }

  public float getSaturationAdjustmentValue() {
    return saturationAdjustmentValue;
  }

  public float getInitialSaturation() {
    return initialSaturation;
  }

  public float getMinimumSaturation() {
    return minimumSaturation;
  }

  public float getMaximumSaturation() {
    return maximumSaturation;
  }

  public float getMinimumBrightness() {
    return minimumBrightness;
  }

  public float getMaximumBrightness() {
    return maximumBrightness;
  }

  public int getDefaultColor() {
    return defaultColor;
  }

  public Item getCarrierItem() {
    return carrierItem;
  }

  public boolean isReplaceInventory() {
    return replaceInventory;
  }

  public MenuType<ChestMenu> getScreenHandlerType() {
    return switch (guiRows) {
      case 1 -> MenuType.GENERIC_9x1;
      case 2 -> MenuType.GENERIC_9x2;
      case 3 -> MenuType.GENERIC_9x3;
      case 4 -> MenuType.GENERIC_9x4;
      case 6 -> MenuType.GENERIC_9x6;
      default -> MenuType.GENERIC_9x5;
    };
  }

  public Component getConfirmMessage() {
    return Utils.formatDisplayName(confirmMessageString);
  }

  public String getSignType() {
    return signType;
  }

  public synchronized ItemStack getPaintItemStack() {
    if (paintItemStack == null && paintItemModelPath != null && !paintItemModelPath.isEmpty()) {
      paintItemStack = createPaintItemStack(paintItemModelPath);
    }
    return paintItemStack;
  }

  public DyeColor getSignColor() {
    return signColor;
  }

  public List<String> getTextLines() {
    return new ArrayList<>(textLines);
  }

  public Component getSuccessColorChangeMessage() {
    return Utils.formatDisplayName(successMessageString);
  }

  public Component getErrorColorChangeMessage() {
    return Utils.formatDisplayName(errorMessageString);
  }
}
