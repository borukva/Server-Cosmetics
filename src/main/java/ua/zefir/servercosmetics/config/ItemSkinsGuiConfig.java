package ua.zefir.servercosmetics.config;

import blue.endless.jankson.Comment;
import java.util.List;
import ua.zefir.servercosmetics.datagen.ui.GuiTextures;
import ua.zefir.servercosmetics.util.Utils;

public class ItemSkinsGuiConfig extends AbstractGuiConfig {

  @Comment("Permissions used by the item skins GUI.")
  public Permissions permissions = new Permissions();

  @Comment("Messages displayed by the item skins GUI.")
  public Messages messages = new Messages();

  @Comment("Use the player's inventory as additional GUI space.")
  public boolean replaceInventory = false;

  @Comment("Item skins GUI slot configuration.")
  public Slots slots = new Slots();

  @Comment("Item skins GUI button configuration.")
  public Buttons buttons = new Buttons();

  public ItemSkinsGuiConfig() {
    super("ItemSkinsGUI.json5");
    guiName = "<lang 'servercosmetics.gui.item_skins_title'>";
  }

  @Override
  protected AbstractGuiConfig loadConfig() {
    return Json5ConfigStore.load(configFilePath, ItemSkinsGuiConfig.class, ItemSkinsGuiConfig::new);
  }

  @Override
  protected void copySpecificConfig(AbstractGuiConfig loadedConfig) {
    ItemSkinsGuiConfig loaded = (ItemSkinsGuiConfig) loadedConfig;
    permissions = loaded.permissions == null ? new Permissions() : loaded.permissions;
    messages = loaded.messages == null ? new Messages() : loaded.messages;
    replaceInventory = loaded.replaceInventory;
    slots = loaded.slots == null ? new Slots() : loaded.slots;
    buttons = loaded.buttons == null ? new Buttons() : loaded.buttons;
  }

  @Override
  protected void initializeSpecific() {
    usesPlayerInventory = replaceInventory;
    commonMessages = messages;
    commonButtons = buttons;
    title = GuiTextures.ITEM_SKINS_MENU.apply(Utils.formatDisplayName(guiName));
    messages.initialize();
    buttons.initialize(configFilePath.getFileName().toString());
  }

  public static class Permissions {
    @Comment("Permission required to open the item skins GUI.")
    public String openGui = "servercosmetics.gui.itemskins";
  }

  public static class Messages extends CommonMessages {}

  public static class Slots {
    @Comment("Slot containing the item selected for skin application.")
    public int itemSlot = 4;
  }

  public static class Buttons extends CommonButtons {
    public ButtonConfig selectItem =
        new ButtonConfig(
            "<lang 'servercosmetics.gui.select_item'>",
            "minecraft:barrier",
            null,
            4,
            List.of("<lang 'servercosmetics.gui.select_item_hint'>", "", "", ""));

    @Override
    public void initialize(String fileName) {
      super.initialize(fileName);
      selectItem.initialize("selectItem", fileName);
    }
  }
}
