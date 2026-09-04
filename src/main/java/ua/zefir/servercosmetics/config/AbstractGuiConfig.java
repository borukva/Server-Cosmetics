package ua.zefir.servercosmetics.config;

import static ua.zefir.servercosmetics.ModInit.id;

import blue.endless.jankson.JsonObject;
import blue.endless.jankson.JsonPrimitive;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.datagen.RuntimeModelManager;
import ua.zefir.servercosmetics.util.Utils;

public abstract class AbstractGuiConfig {

  private static final List<Integer> DEFAULT_DISPLAY_SLOTS =
      List.of(19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43);

  private static final List<ButtonDefinition> COMMON_BUTTONS =
      List.of(
          new ButtonDefinition("next", "Next", "minecraft:paper", "next", 51, List.of()),
          new ButtonDefinition("previous", "Back", "minecraft:paper", "previous", 47, List.of()),
          new ButtonDefinition(
              "removeSkin", "Remove skin", "minecraft:paper", "remove", 49, List.of()),
          new ButtonDefinition(
              "filter.show-owned-skins-enabled",
              "&bOwned Cosmetics Filter",
              "minecraft:diamond_chestplate",
              null,
              10,
              List.of(
                  "&aShow owned cosmetics only <green>(Enabled)",
                  "",
                  "&aClick to change the mode!",
                  "")),
          new ButtonDefinition(
              "filter.show-owned-skins-disabled",
              "&bOwned Cosmetics Filter",
              "minecraft:golden_chestplate",
              null,
              10,
              List.of(
                  "&7Show owned cosmetics only <blue>(Disabled)",
                  "",
                  "&aClick to change the mode!",
                  "")),
          new ButtonDefinition(
              "noCosmeticsAvailable",
              "No cosmetics available",
              "minecraft:barrier",
              null,
              -1,
              List.of()));

  public String guiName = "Default GUI Name";
  public List<Integer> displaySlots = new ArrayList<>(DEFAULT_DISPLAY_SLOTS);
  public Permissions permissions = new Permissions();
  public JsonObject messages = new JsonObject();
  public boolean replaceInventory;
  public List<String> disabledFilters = new ArrayList<>();
  public int guiRows = 6;
  public JsonObject buttons = new JsonObject();

  protected transient Path configFilePath;
  protected transient MenuType<ChestMenu> screenHandlerType;
  protected final transient Map<String, ButtonConfig> navigationButtons = new HashMap<>();

  protected AbstractGuiConfig(String configFileName) {
    configFilePath = MainConfig.SERVER_COSMETICS_DIR.resolve(configFileName);
    messages.put("unlocked", new JsonPrimitive("&a(Unlocked)"));
    messages.put("locked", new JsonPrimitive("&c(Locked)"));
    addButtonDefaults(COMMON_BUTTONS);
  }

  public final void init() {
    AbstractGuiConfig loaded = loadConfig();
    copyCommonConfig(loaded);
    copySpecificConfig(loaded);
    loadGuiSize(guiRows);
    navigationButtons.clear();
    loadAllNavigationButtons();
  }

  protected final void addButtonDefaults(List<ButtonDefinition> definitions) {
    for (ButtonDefinition definition : definitions) {
      JsonObject parent = buttons;
      String[] path = definition.key().split("\\.");
      for (int index = 0; index < path.length - 1; index++) {
        JsonObject child = parent.getObject(path[index]);
        if (child == null) {
          child = new JsonObject();
          parent.put(path[index], child);
        }
        parent = child;
      }
      parent.put(
          path[path.length - 1],
          Json5ConfigStore.toObject(ButtonData.from(definition), configFilePath));
    }
  }

  protected final void addMessageDefault(String path, String value) {
    String[] parts = path.split("\\.");
    JsonObject parent = messages;
    for (int index = 0; index < parts.length - 1; index++) {
      JsonObject child = parent.getObject(parts[index]);
      if (child == null) {
        child = new JsonObject();
        parent.put(parts[index], child);
      }
      parent = child;
    }
    parent.put(parts[parts.length - 1], new JsonPrimitive(value));
  }

  protected final String getMessage(String path, String fallback) {
    String value = messages.recursiveGet(String.class, path);
    return value == null ? fallback : value;
  }

  protected List<ButtonDefinition> getButtonDefinitions() {
    return COMMON_BUTTONS;
  }

  private void copyCommonConfig(AbstractGuiConfig loaded) {
    guiName = loaded.guiName;
    displaySlots = loaded.displaySlots;
    permissions = loaded.permissions;
    messages = loaded.messages;
    replaceInventory = loaded.replaceInventory;
    disabledFilters = loaded.disabledFilters;
    guiRows = loaded.guiRows;
    buttons = loaded.buttons;
  }

  private void loadGuiSize(int rows) {
    if (rows < 1 || rows > 6) {
      ModInit.LOGGER.warn(
          "Invalid guiRows value '{}' in {}. Must be between 1 and 6. Defaulting to 6.",
          rows,
          configFilePath.getFileName());
      rows = 6;
    }
    guiRows = rows;
    screenHandlerType =
        switch (rows) {
          case 1 -> MenuType.GENERIC_9x1;
          case 2 -> MenuType.GENERIC_9x2;
          case 3 -> MenuType.GENERIC_9x3;
          case 4 -> MenuType.GENERIC_9x4;
          case 5 -> MenuType.GENERIC_9x5;
          default -> MenuType.GENERIC_9x6;
        };
  }

  private void loadAllNavigationButtons() {
    for (ButtonDefinition definition : getButtonDefinitions()) {
      loadNavigationButton(definition.key());
    }
  }

  private void loadNavigationButton(String buttonKey) {
    JsonObject buttonObject = buttons.recursiveGet(JsonObject.class, buttonKey);
    if (buttonObject == null) {
      ModInit.LOGGER.warn(
          "Button configuration for '{}' not found in {}.",
          buttonKey,
          configFilePath.getFileName());
      return;
    }
    ButtonData button = Json5ConfigStore.fromObject(buttonObject, ButtonData.class);
    if (button.item == null || button.item.isEmpty()) {
      ModInit.LOGGER.error(
          "Button '{}' in {} is missing 'item' field.", buttonKey, configFilePath.getFileName());
      return;
    }

    String itemId =
        button.item.contains(":") ? button.item : "minecraft:" + button.item.toLowerCase();
    Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(itemId));
    Identifier modelPath = null;
    if (button.textureName != null && !button.textureName.isEmpty()) {
      try {
        RuntimeModelManager.requestItemModel(button.textureName, false, 0);
        modelPath = id(button.textureName);
      } catch (Exception exception) {
        ModInit.LOGGER.error(
            "Failed to request model for button '{}' (item: {}, texture: {}).",
            buttonKey,
            itemId,
            button.textureName,
            exception);
      }
    }

    navigationButtons.put(
        buttonKey,
        new ButtonConfig(
            Utils.formatDisplayName(button.name == null ? "Button " + buttonKey : button.name),
            item,
            modelPath,
            button.slotIndex,
            button.lore));
  }

  public Component getGuiName() {
    return Utils.formatDisplayName(guiName);
  }

  public Component getMessageUnlocked() {
    return Utils.formatDisplayName(getMessage("unlocked", "&a(Unlocked)"));
  }

  public Component getMessageLocked() {
    return Utils.formatDisplayName(getMessage("locked", "&c(Locked)"));
  }

  public ButtonConfig getButtonConfig(String buttonKey) {
    ButtonConfig button = navigationButtons.get(buttonKey);
    if (button != null) {
      return button;
    }
    ModInit.LOGGER.warn(
        "Requested non-existent button config: '{}' from {}",
        buttonKey,
        configFilePath.getFileName());
    return new ButtonConfig(
        Component.literal("Error"),
        BuiltInRegistries.ITEM.getValue(Identifier.parse("minecraft:barrier")),
        null,
        0,
        Collections.emptyList());
  }

  public int[] getDisplaySlots() {
    return displaySlots.stream().mapToInt(Integer::intValue).toArray();
  }

  public String getPermissionOpenGui() {
    return permissions.openGui;
  }

  public boolean isReplaceInventory() {
    return replaceInventory;
  }

  public List<String> getDisabledFilters() {
    return disabledFilters;
  }

  public MenuType<ChestMenu> getScreenHandlerType() {
    return screenHandlerType;
  }

  protected abstract AbstractGuiConfig loadConfig();

  protected abstract void copySpecificConfig(AbstractGuiConfig loaded);

  public static class Permissions {
    public String openGui = "";
  }

  public static class ButtonData {
    public String name;
    public String item;
    public String textureName;
    public int slotIndex = -1;
    public List<String> lore = new ArrayList<>();

    private static ButtonData from(ButtonDefinition definition) {
      ButtonData data = new ButtonData();
      data.name = definition.name();
      data.item = definition.item();
      data.textureName = definition.textureName();
      data.slotIndex = definition.slotIndex();
      data.lore = new ArrayList<>(definition.lore());
      return data;
    }
  }
}
