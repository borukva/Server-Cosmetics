package ua.zefir.servercosmetics.config;

import static ua.zefir.servercosmetics.ModInit.id;

import blue.endless.jankson.Comment;
import blue.endless.jankson.JsonObject;
import blue.endless.jankson.JsonPrimitive;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.datagen.RuntimeModelManager;
import ua.zefir.servercosmetics.datagen.ui.GuiTextures;
import ua.zefir.servercosmetics.gui.paperdoll.PresetIconRenderer;
import ua.zefir.servercosmetics.util.Utils;

public class CosmeticsGuiConfig extends AbstractGuiConfig {

  private static final float DEFAULT_MINIMUM_SATURATION = 15.0F;
  private static final float DEFAULT_MAXIMUM_SATURATION = 100.0F;
  private static final float DEFAULT_MINIMUM_BRIGHTNESS = 0.1F;
  private static final float DEFAULT_MAXIMUM_BRIGHTNESS = 1.0F;
  private static final int DEFAULT_COLOR = 0xFFFFFF;
  private static final int DEFAULT_COLOR_PICKER_ROWS = 5;

  @Comment("Permissions used by the cosmetics GUI.")
  public Permissions permissions = new Permissions();

  @Comment("Messages displayed by the cosmetics GUI.")
  public Messages messages = new Messages();

  @Comment("Use the player's inventory as additional GUI space.")
  public boolean replaceInventory = true;

  @Comment("Fixed cosmetic equipment slots.")
  public EquipmentSlots equipmentSlots = new EquipmentSlots();

  public List<Integer> presetSlots = new ArrayList<>(List.of(8, 17, 26, 35, 44, 53));
  public List<Integer> gridSlots =
      new ArrayList<>(
          List.of(55, 56, 57, 58, 59, 60, 64, 65, 66, 67, 68, 69, 73, 74, 75, 76, 77, 78));
  public int selectedSlotIndex = 54;
  public int unequipAllButtonIndex = 79;
  public int typeFilterButtonIndex = 71;
  public int availableFilterButtonIndex = 80;
  public int sortByButtonIndex = 81;
  public int previousPageSlot = 82;
  public int nextPageSlot = 87;

  @Comment("Color picker slot configuration.")
  public Slots slots = new Slots();

  @Comment("Custom model used by the color picker paint item.")
  public String paintItemModelPath = "paint_button";

  @Comment("Color picker behavior and appearance.")
  public ColorPickerSettings colorPicker = new ColorPickerSettings();

  @Comment("Sign-based color input configuration.")
  public ColorInput colorInput = new ColorInput();

  @Comment("Cosmetics GUI button configuration.")
  public Buttons buttons = new Buttons();

  public transient List<EquipmentSlot> equipmentSlotList = new ArrayList<>();
  public transient ItemStack paintItemStack;

  public CosmeticsGuiConfig() {
    super("CosmeticsGUI.json5");
    guiName = "<lang 'servercosmetics.gui.cosmetics_title'>";
  }

  @Override
  protected AbstractGuiConfig loadConfig() {
    return Json5ConfigStore.load(configFilePath, CosmeticsGuiConfig.class, CosmeticsGuiConfig::new);
  }

  static boolean migrateLegacyMessages(JsonObject config) {
    if (!(config.get("messages") instanceof JsonObject messages)) return false;
    var arguments =
        Map.of(
            "selectedSlot", List.of("slot"),
            "presetSlotNone", List.of("slot"),
            "presetSlotCosmetic", List.of("slot", "cosmetic"),
            "presetSlotUnknown", List.of("slot"),
            "typeFilterSpecific", List.of("type"));
    var pattern = Pattern.compile("%%|%s");
    boolean changed = false;
    for (var entry : arguments.entrySet()) {
      String template = messages.get(String.class, entry.getKey());
      if (template == null || template.contains("${") || template.contains("<lang")) continue;
      var matcher = pattern.matcher(template);
      var migrated = new StringBuilder();
      int argument = 0;
      while (matcher.find()) {
        String replacement = matcher.group();
        if (replacement.equals("%s")) {
          if (argument < entry.getValue().size()) {
            replacement = "${" + entry.getValue().get(argument) + "}";
          }
          argument++;
        }
        matcher.appendReplacement(migrated, Matcher.quoteReplacement(replacement));
      }
      if (argument == 0 || argument > entry.getValue().size()) continue;
      matcher.appendTail(migrated);
      messages.put(entry.getKey(), new JsonPrimitive(migrated.toString()));
      changed = true;
    }
    return changed;
  }

  @Override
  protected void copySpecificConfig(AbstractGuiConfig loadedConfig) {
    CosmeticsGuiConfig loaded = (CosmeticsGuiConfig) loadedConfig;
    permissions = loaded.permissions == null ? new Permissions() : loaded.permissions;
    messages = loaded.messages == null ? new Messages() : loaded.messages;
    replaceInventory = loaded.replaceInventory;
    equipmentSlots = loaded.equipmentSlots == null ? new EquipmentSlots() : loaded.equipmentSlots;
    presetSlots = loaded.presetSlots == null ? new ArrayList<>() : loaded.presetSlots;
    gridSlots = loaded.gridSlots == null ? new ArrayList<>() : loaded.gridSlots;
    selectedSlotIndex = loaded.selectedSlotIndex;
    unequipAllButtonIndex = loaded.unequipAllButtonIndex;
    typeFilterButtonIndex = loaded.typeFilterButtonIndex;
    availableFilterButtonIndex = loaded.availableFilterButtonIndex;
    sortByButtonIndex = loaded.sortByButtonIndex;
    previousPageSlot = loaded.previousPageSlot;
    nextPageSlot = loaded.nextPageSlot;
    slots = loaded.slots == null ? new Slots() : loaded.slots;
    paintItemModelPath = loaded.paintItemModelPath;
    colorPicker = loaded.colorPicker == null ? new ColorPickerSettings() : loaded.colorPicker;
    colorInput = loaded.colorInput == null ? new ColorInput() : loaded.colorInput;
    buttons = loaded.buttons == null ? new Buttons() : loaded.buttons;
  }

  @Override
  protected void initializeSpecific() {
    usesPlayerInventory = replaceInventory;
    commonMessages = messages;
    commonButtons = buttons;
    title = GuiTextures.COSMETICS_MENU.apply(Utils.formatDisplayName(guiName));
    messages.initialize();
    buttons.initialize(configFilePath.getFileName().toString());
    equipmentSlotList = equipmentSlots.initialize();
    PresetIconRenderer.registerModels();
    initializeColorPicker();
  }

  private void initializeColorPicker() {
    slots.initialize();
    colorPicker.initialize();
    colorInput.initialize();
    paintItemStack = null;
    if (paintItemModelPath != null && !paintItemModelPath.isEmpty()) {
      RuntimeModelManager.requestItemModel(paintItemModelPath, true, colorPicker.defaultColorValue);
    }
  }

  public synchronized ItemStack paintItemStack() {
    if (paintItemStack != null || paintItemModelPath == null || paintItemModelPath.isEmpty()) {
      return paintItemStack;
    }
    try {
      ItemStack stack = colorPicker.resolvedCarrierItem.getDefaultInstance();
      stack.set(DataComponents.ITEM_MODEL, id(paintItemModelPath));
      stack.set(DataComponents.DYED_COLOR, new DyedItemColor(colorPicker.defaultColorValue));
      paintItemStack = stack;
    } catch (Exception exception) {
      ModInit.LOGGER.error(
          "Failed to create color picker carrier for model '{}'.", paintItemModelPath, exception);
    }
    return paintItemStack;
  }

  public Component selectedSlotMessage(Component name) {
    return Utils.formatDisplayName(
        messages.selectedSlot,
        Map.of("slot", name == null ? Utils.formatDisplayName(messages.selectedSlotNone) : name));
  }

  public Component presetSlotNoneMessage(Component name) {
    return Utils.formatDisplayName(messages.presetSlotNone, Map.of("slot", name));
  }

  public Component presetSlotCosmeticMessage(Component slotName, Component cosmeticName) {
    return Utils.formatDisplayName(
        messages.presetSlotCosmetic, Map.of("slot", slotName, "cosmetic", cosmeticName));
  }

  public Component presetSlotUnknownMessage(Component name) {
    return Utils.formatDisplayName(messages.presetSlotUnknown, Map.of("slot", name));
  }

  public Component typeFilterSpecificMessage(Component typeName) {
    return Utils.formatDisplayName(messages.typeFilterSpecific, Map.of("type", typeName));
  }

  public Component typeDisplayComponent(ItemType type) {
    return Utils.formatDisplayName(messages.type.getOrDefault(type.name(), type.name()));
  }

  public static class Permissions {
    @Comment("Permission required to open the cosmetics GUI.")
    public String openGui = "servercosmetics.gui.cosmetics";
  }

  public static class Messages extends CommonMessages {
    public String selected = "<lang 'servercosmetics.gui.selected'>";
    public String presetLoad = "<lang 'servercosmetics.gui.preset.load'>";
    public String presetReset = "<lang 'servercosmetics.gui.preset.reset'>";
    public String presetOverwrite = "<lang 'servercosmetics.gui.preset.overwrite'>";
    public String presetSave = "<lang 'servercosmetics.gui.preset.save'>";

    @Comment("Line between the preset cosmetics and actions; empty for a blank line.")
    public String presetLoreSeparator = "";

    public String selectedSlot = "<yellow><lang 'servercosmetics.gui.selected_slot' '${slot}'>";
    public String selectedSlotNone = "<lang 'servercosmetics.gui.none'>";
    public String unequipCosmeticLore = "<lang 'servercosmetics.gui.unequip_hint'>";
    public String recolorCosmeticLore = "<lang 'servercosmetics.gui.recolor_hint'>";
    public String unequipAll = "<lang 'servercosmetics.gui.unequip_all'>";
    public String unequipAllLore = "<lang 'servercosmetics.gui.unequip_all_hint'>";
    public String selectSlotPrompt = "<lang 'servercosmetics.gui.select_slot'>";
    public String presetSlotNone =
        "<dark_gray><lang 'servercosmetics.gui.preset.slot_none' '${slot}'>";
    public String presetSlotCosmetic =
        "<gray><lang 'servercosmetics.gui.preset.slot_cosmetic' '${slot}' '<white>${cosmetic}'>";
    public String presetSlotUnknown =
        "<dark_gray><lang 'servercosmetics.gui.preset.slot_unknown' '${slot}'>";
    public String typeFilterAll = "<lang 'servercosmetics.gui.type_all'>";
    public String typeFilterDyeable = "<lang 'servercosmetics.gui.type_dyeable'>";
    public String typeFilterSpecific =
        "<aqua><lang 'servercosmetics.gui.type_specific' '<white>${type}'>";
    public String typeFilterLore = "<lang 'servercosmetics.gui.type_hint'>";
    public String availableOnlyEnabled = "<lang 'servercosmetics.gui.show_unlocked'>";
    public String availableOnlyDisabled = "<lang 'servercosmetics.gui.show_all'>";
    public String sortByDefault = "<lang 'servercosmetics.gui.sort_default'>";
    public String sortByName = "<lang 'servercosmetics.gui.sort_name'>";
    public String sortByRecent = "<lang 'servercosmetics.gui.sort_recent'>";
    public Map<String, String> type =
        new LinkedHashMap<>(
            Map.ofEntries(
                Map.entry("HAT", "<lang 'servercosmetics.type.hat'>"),
                Map.entry("HELMET", "<lang 'servercosmetics.type.helmet'>"),
                Map.entry("CHESTPLATE", "<lang 'servercosmetics.type.chestplate'>"),
                Map.entry("LEGGINGS", "<lang 'servercosmetics.type.leggings'>"),
                Map.entry("BOOTS", "<lang 'servercosmetics.type.boots'>"),
                Map.entry("BODY_COSMETIC", "<lang 'servercosmetics.type.body'>"),
                Map.entry("ITEM_SKIN", "<lang 'servercosmetics.type.item_skin'>"),
                Map.entry("HAT_BODY_COSMETIC", "<lang 'servercosmetics.type.hat_body'>"),
                Map.entry(
                    "CHESTPLATE_BODY_COSMETIC", "<lang 'servercosmetics.type.chestplate_body'>"),
                Map.entry("LEGGINGS_BODY_COSMETIC", "<lang 'servercosmetics.type.leggings_body'>"),
                Map.entry("BOOTS_BODY_COSMETIC", "<lang 'servercosmetics.type.boots_body'>")));

    public transient Component selectedComponent;
    public transient Component presetLoadComponent;
    public transient Component presetResetComponent;
    public transient Component presetOverwriteComponent;
    public transient Component presetSaveComponent;
    public transient Component presetLoreSeparatorComponent;
    public transient Component unequipCosmeticLoreComponent;
    public transient Component recolorCosmeticLoreComponent;
    public transient Component unequipAllComponent;
    public transient Component unequipAllLoreComponent;
    public transient Component selectSlotPromptComponent;
    public transient Component typeFilterAllComponent;
    public transient Component typeFilterDyeableComponent;
    public transient Component typeFilterLoreComponent;
    public transient Component availableOnlyEnabledComponent;
    public transient Component availableOnlyDisabledComponent;
    public transient Component sortByDefaultComponent;
    public transient Component sortByNameComponent;
    public transient Component sortByRecentComponent;

    @Override
    public void initialize() {
      super.initialize();
      type = type == null ? new LinkedHashMap<>() : type;
      selectedComponent = Utils.formatDisplayName(selected);
      presetLoadComponent = Utils.formatDisplayName(presetLoad);
      presetResetComponent = Utils.formatDisplayName(presetReset);
      presetOverwriteComponent = Utils.formatDisplayName(presetOverwrite);
      presetSaveComponent = Utils.formatDisplayName(presetSave);
      presetLoreSeparatorComponent = Utils.formatDisplayName(presetLoreSeparator);
      unequipCosmeticLoreComponent = Utils.formatDisplayName(unequipCosmeticLore);
      recolorCosmeticLoreComponent = Utils.formatDisplayName(recolorCosmeticLore);
      unequipAllComponent = Utils.formatDisplayName(unequipAll);
      unequipAllLoreComponent = Utils.formatDisplayName(unequipAllLore);
      selectSlotPromptComponent = Utils.formatDisplayName(selectSlotPrompt);
      typeFilterAllComponent = Utils.formatDisplayName(typeFilterAll);
      typeFilterDyeableComponent = Utils.formatDisplayName(typeFilterDyeable);
      typeFilterLoreComponent = Utils.formatDisplayName(typeFilterLore);
      availableOnlyEnabledComponent = Utils.formatDisplayName(availableOnlyEnabled);
      availableOnlyDisabledComponent = Utils.formatDisplayName(availableOnlyDisabled);
      sortByDefaultComponent = Utils.formatDisplayName(sortByDefault);
      sortByNameComponent = Utils.formatDisplayName(sortByName);
      sortByRecentComponent = Utils.formatDisplayName(sortByRecent);
    }
  }

  public static class Buttons extends CommonButtons {
    public ButtonConfig toggleColorView =
        new ButtonConfig(
            "<lang 'servercosmetics.gui.color.toggle_view'>",
            "minecraft:diamond_chestplate",
            null,
            10,
            List.of());
    public ButtonConfig enterColor =
        new ButtonConfig(
            "<lang 'servercosmetics.gui.color.enter'>",
            "minecraft:oak_sign",
            null,
            9,
            List.of(
                "<lang 'servercosmetics.gui.color.enter_hint.0'>",
                "<lang 'servercosmetics.gui.color.enter_hint.1'>"));

    @Comment("Legacy field name: this control decreases color saturation.")
    public ButtonConfig decreaseBrightness =
        new ButtonConfig(
            "<lang 'servercosmetics.gui.color.decrease'>",
            "minecraft:paper",
            "previous",
            15,
            List.of());

    @Comment("Legacy field name: this control increases color saturation.")
    public ButtonConfig increaseBrightness =
        new ButtonConfig(
            "<lang 'servercosmetics.gui.color.increase'>",
            "minecraft:paper",
            "next",
            16,
            List.of());

    @Override
    public void initialize(String fileName) {
      super.initialize(fileName);
      toggleColorView.initialize("toggleColorView", fileName);
      enterColor.initialize("enterColor", fileName);
      decreaseBrightness.initialize("decreaseBrightness", fileName);
      increaseBrightness.initialize("increaseBrightness", fileName);
    }
  }

  public static class EquipmentSlots {
    public EquipmentSlot head =
        new EquipmentSlot(
            List.of(1, 3),
            ItemType.HAT.name(),
            true,
            "<lang 'servercosmetics.type.hat'>",
            "paperdoll_head");
    public EquipmentSlot body =
        new EquipmentSlot(
            List.of(2, 2),
            ItemType.BODY_COSMETIC.name(),
            true,
            "<lang 'servercosmetics.type.body'>",
            "paperdoll_body");
    public EquipmentSlot chest =
        new EquipmentSlot(
            List.of(2, 3),
            ItemType.CHESTPLATE.name(),
            true,
            "<lang 'servercosmetics.type.chestplate'>",
            "paperdoll_chest");
    public EquipmentSlot legs =
        new EquipmentSlot(
            List.of(3, 3),
            ItemType.LEGGINGS.name(),
            true,
            "<lang 'servercosmetics.type.leggings'>",
            "paperdoll_legs");
    public EquipmentSlot feet =
        new EquipmentSlot(
            List.of(4, 3),
            ItemType.BOOTS.name(),
            true,
            "<lang 'servercosmetics.type.boots'>",
            "paperdoll_feet");

    public List<EquipmentSlot> initialize() {
      head = initializeSlot(head, new EquipmentSlot(), "head");
      body = initializeSlot(body, new EquipmentSlot(), "body");
      chest = initializeSlot(chest, new EquipmentSlot(), "chest");
      legs = initializeSlot(legs, new EquipmentSlot(), "legs");
      feet = initializeSlot(feet, new EquipmentSlot(), "feet");
      return List.of(head, body, chest, legs, feet);
    }

    private static EquipmentSlot initializeSlot(
        EquipmentSlot slot, EquipmentSlot fallback, String key) {
      EquipmentSlot result = slot == null ? fallback : slot;
      result.initialize(key);
      return result;
    }
  }

  public static class EquipmentSlot {
    private static final String DEFAULT_ITEM = "minecraft:paper";

    public List<Integer> position = new ArrayList<>(List.of(0, 0));
    public String type = ItemType.HAT.name();
    public boolean visible = true;
    public String displayName = "Slot";
    public String item = DEFAULT_ITEM;
    public List<String> lore = new ArrayList<>();
    public String textureName;

    public transient String key;
    public transient int row;
    public transient int column;
    public transient int slotIndex;
    public transient ItemType itemType;
    public transient Identifier itemId;
    public transient Component displayNameComponent;
    public transient List<Component> loreComponents = new ArrayList<>();
    public transient Identifier modelPath;

    public EquipmentSlot() {}

    public EquipmentSlot(List<Integer> position, String type, boolean visible, String displayName) {
      this(position, type, visible, displayName, null);
    }

    public EquipmentSlot(
        List<Integer> position,
        String type,
        boolean visible,
        String displayName,
        String textureName) {
      this.position = new ArrayList<>(position);
      this.type = type;
      this.visible = visible;
      this.displayName = displayName;
      this.textureName = textureName;
    }

    public void initialize(String key) {
      this.key = key;
      position = position == null ? new ArrayList<>() : position;
      row = position.isEmpty() ? 0 : position.get(0);
      column = position.size() < 2 ? 0 : position.get(1);
      slotIndex = row * 9 + column;
      try {
        itemType = type == null ? ItemType.HAT : ItemType.valueOf(type);
      } catch (IllegalArgumentException exception) {
        ModInit.LOGGER.warn(
            "Unknown ItemType '{}' in equipment slot config '{}', defaulting to HAT", type, key);
        itemType = ItemType.HAT;
      }
      displayName = displayName == null ? key : displayName;
      displayNameComponent = Utils.formatDisplayName(displayName);
      lore = lore == null ? new ArrayList<>() : lore;
      loreComponents = lore.stream().map(Utils::formatDisplayName).toList();
      String configuredItem = item;
      if (configuredItem != null && !configuredItem.contains(":")) {
        configuredItem = "minecraft:" + configuredItem.toLowerCase(Locale.ROOT);
      }
      itemId = configuredItem == null ? null : Identifier.tryParse(configuredItem);
      if (itemId == null) {
        ModInit.LOGGER.warn(
            "Invalid placeholder item '{}' for equipment slot '{}'; defaulting to {}.",
            item,
            key,
            DEFAULT_ITEM);
        itemId = Identifier.parse(DEFAULT_ITEM);
      }
      modelPath = null;
      if (textureName == null || textureName.isEmpty()) {
        return;
      }
      try {
        modelPath = id(textureName);
        RuntimeModelManager.requestItemModel(textureName, false, 0);
      } catch (Exception exception) {
        ModInit.LOGGER.error(
            "Failed to request placeholder model '{}' for equipment slot '{}'.",
            textureName,
            key,
            exception);
      }
    }
  }

  public static class Slots {
    public int colorInput = 28;
    public int colorOutput = 34;
    public List<Integer> color = new ArrayList<>(List.of(21, 22, 23, 30, 31, 32, 39, 40, 41));
    public List<Integer> colorGradient = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6, 7));

    public void initialize() {
      color = color == null ? new ArrayList<>() : color;
      colorGradient = colorGradient == null ? new ArrayList<>() : colorGradient;
    }
  }

  public static class ColorPickerSettings {
    public List<String> hexValues =
        new ArrayList<>(
            List.of(
                "ff0000", "ff7700", "ffff00", "ff0099", "ffffff", "09ff00", "8800ff", "0000ff",
                "00ffff"));
    public String name = "<lang 'servercosmetics.gui.color.title'>";
    public int guiRows = DEFAULT_COLOR_PICKER_ROWS;
    public boolean replaceInventory = true;
    public String carrierItem = "minecraft:leather_horse_armor";
    public String defaultColor = "FFFFFF";
    public float saturationAdjustmentValue = 20.0F;
    public Saturation saturation = new Saturation();
    public Brightness brightness = new Brightness();
    public ConfirmMessages messages = new ConfirmMessages();

    public transient Component nameComponent;
    public transient MenuType<ChestMenu> menuType;
    public transient Item resolvedCarrierItem;
    public transient int defaultColorValue;

    public void initialize() {
      hexValues = hexValues == null ? new ArrayList<>() : hexValues;
      saturation = saturation == null ? new Saturation() : saturation;
      brightness = brightness == null ? new Brightness() : brightness;
      messages = messages == null ? new ConfirmMessages() : messages;
      saturation.validate();
      brightness.validate();
      if (guiRows < 1 || guiRows > 6) {
        ModInit.LOGGER.warn("Invalid color picker guiRows '{}'; defaulting to 5.", guiRows);
        guiRows = DEFAULT_COLOR_PICKER_ROWS;
      }
      nameComponent = Utils.formatDisplayName(name);
      menuType = AbstractGuiConfig.menuType(guiRows);
      resolvedCarrierItem = parseCarrierItem(carrierItem);
      defaultColorValue = parseDefaultColor(defaultColor);
      messages.confirmComponent = Utils.formatDisplayName(messages.confirm);
    }
  }

  public static class Saturation {
    public float initial = 100.0F;
    public float minimum = DEFAULT_MINIMUM_SATURATION;
    public float maximum = DEFAULT_MAXIMUM_SATURATION;

    public void validate() {
      if (minimum < 0.0F || maximum > 100.0F || minimum > maximum) {
        ModInit.LOGGER.warn("Color picker saturation bounds are invalid; using defaults.");
        minimum = DEFAULT_MINIMUM_SATURATION;
        maximum = DEFAULT_MAXIMUM_SATURATION;
      }
      initial = Math.min(Math.max(initial, minimum), maximum);
    }
  }

  public static class Brightness {
    public float minimum = DEFAULT_MINIMUM_BRIGHTNESS;
    public float maximum = DEFAULT_MAXIMUM_BRIGHTNESS;

    public void validate() {
      if (minimum < 0.0F || maximum > 1.0F || minimum > maximum) {
        ModInit.LOGGER.warn("Color picker brightness bounds are invalid; using defaults.");
        minimum = DEFAULT_MINIMUM_BRIGHTNESS;
        maximum = DEFAULT_MAXIMUM_BRIGHTNESS;
      }
    }
  }

  public static class ConfirmMessages {
    public String confirm = "<lang 'servercosmetics.gui.color.confirm'>";
    public transient Component confirmComponent;
  }

  public static class ColorInput {
    public String signType = "minecraft:acacia_wall_sign";
    public String signColor = "WHITE";
    public List<String> textLines =
        new ArrayList<>(
            List.of(
                "<lang 'servercosmetics.gui.color.sign.0'>",
                "<lang 'servercosmetics.gui.color.sign.1'>",
                "<lang 'servercosmetics.gui.color.sign.2'>"));
    public ColorInputMessages messages = new ColorInputMessages();

    public transient DyeColor resolvedSignColor;

    public void initialize() {
      textLines = textLines == null ? new ArrayList<>() : textLines;
      messages = messages == null ? new ColorInputMessages() : messages;
      resolvedSignColor = parseSignColor(signColor);
      messages.successComponent = Utils.formatDisplayName(messages.success);
      messages.errorComponent = Utils.formatDisplayName(messages.error);
    }
  }

  public static class ColorInputMessages {
    public String success = "<lang 'servercosmetics.gui.color.success'>";
    public String error = "<lang 'servercosmetics.gui.color.error'>";
    public transient Component successComponent;
    public transient Component errorComponent;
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
}
