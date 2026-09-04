package ua.zefir.servercosmetics.config;

import java.util.List;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import ua.zefir.servercosmetics.datagen.ui.GuiTextures;
import ua.zefir.servercosmetics.util.Utils;

public class ItemSkinsGuiConfig extends AbstractGuiConfig {

  private static final List<ButtonDefinition> ITEM_SKINS_BUTTONS =
      List.of(
          new ButtonDefinition(
              "selectItem",
              "<red>Select item",
              "minecraft:barrier",
              null,
              4,
              List.of("<dark_red>Click on the item in your inventory below.", "", "", "")));

  public Slots slots = new Slots();

  public ItemSkinsGuiConfig() {
    super("ItemSkinsGUI.json5");
    permissions.openGui = "servercosmetics.gui.itemskins";
    addButtonDefaults(ITEM_SKINS_BUTTONS);
  }

  @Override
  protected List<ButtonDefinition> getButtonDefinitions() {
    return Stream.concat(super.getButtonDefinitions().stream(), ITEM_SKINS_BUTTONS.stream())
        .toList();
  }

  @Override
  protected AbstractGuiConfig loadConfig() {
    return Json5ConfigStore.load(configFilePath, ItemSkinsGuiConfig.class, ItemSkinsGuiConfig::new);
  }

  @Override
  protected void copySpecificConfig(AbstractGuiConfig loaded) {
    slots = ((ItemSkinsGuiConfig) loaded).slots;
  }

  @Override
  public Component getGuiName() {
    return GuiTextures.ITEM_SKINS_MENU.apply(Utils.formatDisplayName(guiName));
  }

  public int getItemSlot() {
    return slots.itemSlot;
  }

  public static class Slots {
    public int itemSlot = 4;
  }
}
