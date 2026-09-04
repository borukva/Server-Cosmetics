package ua.zefir.servercosmetics.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.data.EquipmentSlotConfig;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.datagen.ui.GuiTextures;
import ua.zefir.servercosmetics.util.Utils;

public class CosmeticsGuiConfig extends AbstractGuiConfig {

  private static final List<ButtonDefinition> COSMETICS_BUTTONS =
      List.of(
          new ButtonDefinition(
              "toggleColorView",
              "Toggle view",
              "minecraft:diamond_chestplate",
              null,
              10,
              List.of()),
          new ButtonDefinition(
              "enterColor",
              "Enter custom color",
              "minecraft:oak_sign",
              null,
              9,
              List.of("§eEnter the color in HEX format", "§ein the first line of the sign")),
          new ButtonDefinition(
              "decreaseBrightness",
              "Decrease brightness",
              "minecraft:paper",
              "previous",
              15,
              List.of()),
          new ButtonDefinition(
              "increaseBrightness",
              "Increase brightness",
              "minecraft:paper",
              "next",
              16,
              List.of()));

  public Map<String, EquipmentSlotData> equipmentSlots = defaultEquipmentSlots();
  public List<Integer> presetSlots = new ArrayList<>(List.of(8, 17, 26, 35, 44, 53));
  public List<Integer> gridSlots =
      new ArrayList<>(
          List.of(55, 56, 57, 58, 59, 60, 64, 65, 66, 67, 68, 69, 73, 74, 75, 76, 77, 78));
  public int selectedSlotIndex = 54;
  public int removeButtonIndex = 72;
  public int unequipAllButtonIndex = 79;
  public int typeFilterButtonIndex = 71;
  public int availableFilterButtonIndex = 80;
  public int sortByButtonIndex = 81;
  public int previousPageSlot = 82;
  public int nextPageSlot = 87;
  public Slots slots = new Slots();
  public String paintItemModelPath = "paint_button";
  public ColorPickerSettings colorPicker = new ColorPickerSettings();
  public ColorInput colorInput = new ColorInput();

  private final transient ColorPickerConfig colorPickerConfig = new ColorPickerConfig();

  public CosmeticsGuiConfig() {
    super("CosmeticsGUI.json5");
    permissions.openGui = "servercosmetics.gui.cosmetics";
    replaceInventory = true;
    addButtonDefaults(COSMETICS_BUTTONS);
    addMessageDefaults();
  }

  @Override
  protected List<ButtonDefinition> getButtonDefinitions() {
    return Stream.concat(super.getButtonDefinitions().stream(), COSMETICS_BUTTONS.stream())
        .toList();
  }

  @Override
  protected AbstractGuiConfig loadConfig() {
    return Json5ConfigStore.load(configFilePath, CosmeticsGuiConfig.class, CosmeticsGuiConfig::new);
  }

  @Override
  protected void copySpecificConfig(AbstractGuiConfig loadedConfig) {
    CosmeticsGuiConfig loaded = (CosmeticsGuiConfig) loadedConfig;
    equipmentSlots = loaded.equipmentSlots;
    presetSlots = loaded.presetSlots;
    gridSlots = loaded.gridSlots;
    selectedSlotIndex = loaded.selectedSlotIndex;
    removeButtonIndex = loaded.removeButtonIndex;
    unequipAllButtonIndex = loaded.unequipAllButtonIndex;
    typeFilterButtonIndex = loaded.typeFilterButtonIndex;
    availableFilterButtonIndex = loaded.availableFilterButtonIndex;
    sortByButtonIndex = loaded.sortByButtonIndex;
    previousPageSlot = loaded.previousPageSlot;
    nextPageSlot = loaded.nextPageSlot;
    slots = loaded.slots;
    paintItemModelPath = loaded.paintItemModelPath;
    colorPicker = loaded.colorPicker;
    colorInput = loaded.colorInput;
    colorPickerConfig.load(this);
  }

  private void addMessageDefaults() {
    Map<String, String> defaults = new LinkedHashMap<>();
    defaults.put("selected", "&a&lSelected");
    defaults.put("presetLoad", "&7Left-click to load");
    defaults.put("presetReset", "&7Shift+Left-click to reset");
    defaults.put("presetOverwrite", "&7Right-click to overwrite");
    defaults.put("presetSave", "&7Right-click to save");
    defaults.put("selectedSlot", "&eSelected: %s");
    defaults.put("removeCosmetic", "&cRemove Cosmetic");
    defaults.put("removeCosmeticLore", "&7Click to remove from %s");
    defaults.put("unequipAll", "&cUnequip All");
    defaults.put("unequipAllLore", "&7Click to remove all cosmetics");
    defaults.put("selectSlotPrompt", "&eSelect a slot");
    defaults.put("previousPage", "&7← Previous Page");
    defaults.put("nextPage", "&7Next Page →");
    defaults.put("presetSlotNone", "&8%s: None");
    defaults.put("presetSlotCosmetic", "&7%s: &f%s");
    defaults.put("presetSlotUnknown", "&8%s: Unknown");
    defaults.put("typeFilterAll", "&bType: &fAll");
    defaults.put("typeFilterSpecific", "&bType: &f%s");
    defaults.put("typeFilterLore", "&7Click to cycle type filter");
    defaults.put("availableOnlyEnabled", "&bAvailable Only: &aYes");
    defaults.put("availableOnlyDisabled", "&bAvailable Only: &7No");
    defaults.put("sortByDefault", "&bSort By: &fDefault");
    defaults.put("sortByName", "&bSort By: &fName");
    defaults.put("sortByRecent", "&bSort By: &fRecently Weared");
    defaults.forEach(this::addMessageDefault);
    for (ItemType type : ItemType.values()) {
      addMessageDefault("type." + type, defaultTypeName(type));
    }
  }

  private static String defaultTypeName(ItemType type) {
    return switch (type) {
      case HAT -> "Hat";
      case HELMET -> "Helmet";
      case CHESTPLATE -> "Chestplate";
      case LEGGINGS -> "Leggings";
      case BOOTS -> "Boots";
      case BODY_COSMETIC -> "Body Cosmetic";
      case ITEM_SKIN -> "Item Skin";
      case HAT_BODY_COSMETIC -> "Hat/Body";
      case CHESTPLATE_BODY_COSMETIC -> "Chestplate/Body";
      case LEGGINGS_BODY_COSMETIC -> "Leggings/Body";
      case BOOTS_BODY_COSMETIC -> "Boots/Body";
    };
  }

  private static Map<String, EquipmentSlotData> defaultEquipmentSlots() {
    Map<String, EquipmentSlotData> slots = new LinkedHashMap<>();
    slots.put("head", new EquipmentSlotData(1, 3, ItemType.HAT, "Hat"));
    slots.put("body", new EquipmentSlotData(2, 2, ItemType.BODY_COSMETIC, "Body Cosmetic"));
    slots.put("chest", new EquipmentSlotData(2, 3, ItemType.CHESTPLATE, "Chestplate"));
    slots.put("legs", new EquipmentSlotData(3, 3, ItemType.LEGGINGS, "Leggings"));
    slots.put("feet", new EquipmentSlotData(4, 3, ItemType.BOOTS, "Boots"));
    return slots;
  }

  @Override
  public Component getGuiName() {
    return GuiTextures.COSMETICS_MENU.apply(Utils.formatDisplayName(guiName));
  }

  public ColorPickerConfig getColorPickerConfig() {
    return colorPickerConfig;
  }

  public List<EquipmentSlotConfig> getEquipmentSlots() {
    List<EquipmentSlotConfig> result = new ArrayList<>();
    equipmentSlots.forEach(
        (key, data) -> {
          int row = data.position.size() > 0 ? data.position.get(0) : 0;
          int column = data.position.size() > 1 ? data.position.get(1) : 0;
          ItemType type;
          try {
            type = data.type == null ? ItemType.HAT : ItemType.valueOf(data.type);
          } catch (IllegalArgumentException exception) {
            ModInit.LOGGER.warn(
                "Unknown ItemType '{}' in equipment slot config '{}', defaulting to HAT",
                data.type,
                key);
            type = ItemType.HAT;
          }
          result.add(
              new EquipmentSlotConfig(
                  key,
                  row,
                  column,
                  type,
                  data.visible,
                  data.displayName == null ? key : data.displayName));
        });
    return result;
  }

  public int[] getPresetSlots() {
    return presetSlots.stream().mapToInt(Integer::intValue).toArray();
  }

  public int[] getGridSlots() {
    return gridSlots.stream().mapToInt(Integer::intValue).toArray();
  }

  public int getSelectedSlotIndex() {
    return selectedSlotIndex;
  }

  public int getRemoveButtonIndex() {
    return removeButtonIndex;
  }

  public int getUnequipAllButtonIndex() {
    return unequipAllButtonIndex;
  }

  public int getTypeFilterButtonIndex() {
    return typeFilterButtonIndex;
  }

  public int getAvailableFilterButtonIndex() {
    return availableFilterButtonIndex;
  }

  public int getSortByButtonIndex() {
    return sortByButtonIndex;
  }

  public int getPreviousPageSlot() {
    return previousPageSlot;
  }

  public int getNextPageSlot() {
    return nextPageSlot;
  }

  public String getTypeDisplayName(ItemType type) {
    return getMessage("type." + type, type.name());
  }

  public Component getMessageSelected() {
    return message("selected", "&a&lSelected");
  }

  public Component getMessagePresetLoad() {
    return message("presetLoad", "&7Left-click to load");
  }

  public Component getMessagePresetReset() {
    return message("presetReset", "&7Shift+Left-click to reset");
  }

  public Component getMessagePresetOverwrite() {
    return message("presetOverwrite", "&7Right-click to overwrite");
  }

  public Component getMessagePresetSave() {
    return message("presetSave", "&7Right-click to save");
  }

  public Component getMessageSelectedSlot(String name) {
    return formattedMessage("selectedSlot", "&eSelected: %s", name);
  }

  public Component getMessageRemoveCosmetic() {
    return message("removeCosmetic", "&cRemove Cosmetic");
  }

  public Component getMessageRemoveCosmeticLore(String name) {
    return formattedMessage("removeCosmeticLore", "&7Click to remove from %s", name);
  }

  public Component getMessageUnequipAll() {
    return message("unequipAll", "&cUnequip All");
  }

  public Component getMessageUnequipAllLore() {
    return message("unequipAllLore", "&7Click to remove all cosmetics");
  }

  public Component getMessageSelectSlotPrompt() {
    return message("selectSlotPrompt", "&eSelect a slot");
  }

  public Component getMessagePreviousPage() {
    return message("previousPage", "&7← Previous Page");
  }

  public Component getMessageNextPage() {
    return message("nextPage", "&7Next Page →");
  }

  public Component getMessagePresetSlotNone(String name) {
    return formattedMessage("presetSlotNone", "&8%s: None", name);
  }

  public Component getMessagePresetSlotCosmetic(String slotName, String cosmeticName) {
    return formattedMessage("presetSlotCosmetic", "&7%s: &f%s", slotName, cosmeticName);
  }

  public Component getMessagePresetSlotUnknown(String name) {
    return formattedMessage("presetSlotUnknown", "&8%s: Unknown", name);
  }

  public Component getMessageTypeFilterAll() {
    return message("typeFilterAll", "&bType: &fAll");
  }

  public Component getMessageTypeFilterSpecific(String typeName) {
    return formattedMessage("typeFilterSpecific", "&bType: &f%s", typeName);
  }

  public Component getMessageTypeFilterLore() {
    return message("typeFilterLore", "&7Click to cycle type filter");
  }

  public Component getMessageAvailableOnlyEnabled() {
    return message("availableOnlyEnabled", "&bAvailable Only: &aYes");
  }

  public Component getMessageAvailableOnlyDisabled() {
    return message("availableOnlyDisabled", "&bAvailable Only: &7No");
  }

  public Component getMessageSortByDefault() {
    return message("sortByDefault", "&bSort By: &fDefault");
  }

  public Component getMessageSortByName() {
    return message("sortByName", "&bSort By: &fName");
  }

  public Component getMessageSortByRecent() {
    return message("sortByRecent", "&bSort By: &fRecently Weared");
  }

  private Component message(String path, String fallback) {
    return Utils.formatDisplayName(getMessage(path, fallback));
  }

  private Component formattedMessage(String path, String fallback, Object... values) {
    return Utils.formatDisplayName(String.format(getMessage(path, fallback), values));
  }

  public static class EquipmentSlotData {
    public List<Integer> position = new ArrayList<>(List.of(0, 0));
    public String type = ItemType.HAT.name();
    public boolean visible = true;
    public String displayName;

    public EquipmentSlotData() {}

    private EquipmentSlotData(int row, int column, ItemType type, String displayName) {
      position = new ArrayList<>(List.of(row, column));
      this.type = type.name();
      this.displayName = displayName;
    }
  }

  public static class Slots {
    public int colorInput = 28;
    public int colorOutput = 34;
    public List<Integer> color = new ArrayList<>(List.of(21, 22, 23, 30, 31, 32, 39, 40, 41));
    public List<Integer> colorGradient = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6, 7));
  }

  public static class ColorPickerSettings {
    public List<String> hexValues =
        new ArrayList<>(
            List.of(
                "ff0000", "ff7700", "ffff00", "ff0099", "ffffff", "09ff00", "8800ff", "0000ff",
                "00ffff"));
    public String name = "Color Picker";
    public int guiRows = 5;
    public boolean replaceInventory = true;
    public String carrierItem = "minecraft:leather_horse_armor";
    public String defaultColor = "FFFFFF";
    public float saturationAdjustmentValue = 20.0F;
    public Saturation saturation = new Saturation();
    public Brightness brightness = new Brightness();
    public ConfirmMessages messages = new ConfirmMessages();
  }

  public static class Saturation {
    public float initial = 100.0F;
    public float minimum = 15.0F;
    public float maximum = 100.0F;
  }

  public static class Brightness {
    public float minimum = 0.1F;
    public float maximum = 1.0F;
  }

  public static class ConfirmMessages {
    public String confirm = "Click to Confirm";
  }

  public static class ColorInput {
    public String signType = "minecraft:acacia_wall_sign";
    public String signColor = "WHITE";
    public List<String> textLines =
        new ArrayList<>(List.of("Enter the color in", "HEX format", "Example: #FFFFFF"));
    public ColorInputMessages messages = new ColorInputMessages();
  }

  public static class ColorInputMessages {
    public String success = "&aColor successfully changed!";
    public String error = "&cIncorrect color format!";
  }
}
