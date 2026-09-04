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
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.datagen.RuntimeModelManager;
import ua.zefir.servercosmetics.util.Utils;

public class ColorPickerConfig {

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
  private String colorPickerGuiName;
  private float saturationAdjustmentValue;
  private String signType;
  private String paintItemModelPath;
  private ItemStack paintItemStack;
  private DyeColor signColor;
  private List<String> textLines;
  private String successMessage;
  private String errorMessage;
  private String confirmMessage;
  private float initialSaturation;
  private float minimumSaturation;
  private float maximumSaturation;
  private float minimumBrightness;
  private float maximumBrightness;
  private int defaultColor;
  private int guiRows;
  private boolean replaceInventory;
  private Item carrierItem;

  public void load(CosmeticsGuiConfig config) {
    colorSlots = config.slots.color.stream().mapToInt(Integer::intValue).toArray();
    colorGradientSlots = config.slots.colorGradient.stream().mapToInt(Integer::intValue).toArray();
    colorInputSlot = config.slots.colorInput;
    colorOutputSlot = config.slots.colorOutput;
    colorHexValues = config.colorPicker.hexValues.toArray(new String[0]);
    colorPickerGuiName = config.colorPicker.name;
    saturationAdjustmentValue = config.colorPicker.saturationAdjustmentValue;

    minimumSaturation = config.colorPicker.saturation.minimum;
    maximumSaturation = config.colorPicker.saturation.maximum;
    if (minimumSaturation < 0.0F
        || maximumSaturation > 100.0F
        || minimumSaturation > maximumSaturation) {
      ModInit.LOGGER.warn("Color picker saturation bounds are invalid; using defaults.");
      minimumSaturation = DEFAULT_MINIMUM_SATURATION;
      maximumSaturation = DEFAULT_MAXIMUM_SATURATION;
    }
    initialSaturation =
        Math.min(
            Math.max(config.colorPicker.saturation.initial, minimumSaturation), maximumSaturation);

    minimumBrightness = config.colorPicker.brightness.minimum;
    maximumBrightness = config.colorPicker.brightness.maximum;
    if (minimumBrightness < 0.0F
        || maximumBrightness > 1.0F
        || minimumBrightness > maximumBrightness) {
      ModInit.LOGGER.warn("Color picker brightness bounds are invalid; using defaults.");
      minimumBrightness = DEFAULT_MINIMUM_BRIGHTNESS;
      maximumBrightness = DEFAULT_MAXIMUM_BRIGHTNESS;
    }

    defaultColor = parseDefaultColor(config.colorPicker.defaultColor);
    guiRows = config.colorPicker.guiRows;
    if (guiRows < 1 || guiRows > 6) {
      ModInit.LOGGER.warn("Invalid color picker guiRows '{}'; defaulting to 5.", guiRows);
      guiRows = DEFAULT_GUI_ROWS;
    }
    replaceInventory = config.colorPicker.replaceInventory;
    carrierItem = parseCarrierItem(config.colorPicker.carrierItem);
    confirmMessage = config.colorPicker.messages.confirm;
    paintItemModelPath = config.paintItemModelPath;
    paintItemStack = null;
    if (paintItemModelPath != null && !paintItemModelPath.isEmpty()) {
      RuntimeModelManager.requestItemModel(paintItemModelPath, true, defaultColor);
    }

    signType = config.colorInput.signType;
    signColor = parseSignColor(config.colorInput.signColor);
    textLines = config.colorInput.textLines;
    successMessage = config.colorInput.messages.success;
    errorMessage = config.colorInput.messages.error;
  }

  private ItemStack createPaintItemStack(String modelPath) {
    try {
      ItemStack stack = carrierItem.getDefaultInstance();
      stack.set(DataComponents.ITEM_MODEL, id(modelPath));
      stack.set(DataComponents.DYED_COLOR, new DyedItemColor(defaultColor));
      return stack;
    } catch (Exception exception) {
      ModInit.LOGGER.error(
          "Failed to create color picker carrier for model '{}'.", modelPath, exception);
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
    if (item != Items.AIR) {
      return item;
    }
    ModInit.LOGGER.warn(
        "Invalid color picker carrierItem '{}'; defaulting to minecraft:leather_horse_armor.",
        itemId);
    return Items.LEATHER_HORSE_ARMOR;
  }

  private static DyeColor parseSignColor(String colorName) {
    if (colorName == null) {
      ModInit.LOGGER.warn("Missing signColor, defaulting to WHITE.");
      return DyeColor.WHITE;
    }
    try {
      return DyeColor.valueOf(colorName.toUpperCase());
    } catch (IllegalArgumentException exception) {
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
    return Utils.formatDisplayName(colorPickerGuiName);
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
    return Utils.formatDisplayName(confirmMessage);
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
    return Utils.formatDisplayName(successMessage);
  }

  public Component getErrorColorChangeMessage() {
    return Utils.formatDisplayName(errorMessage);
  }
}
