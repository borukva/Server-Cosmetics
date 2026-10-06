package ua.zefir.servercosmetics.config;

import blue.endless.jankson.Comment;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.datagen.RuntimeModelManager;
import ua.zefir.servercosmetics.util.Utils;

public class ButtonConfig {

  @Comment("Button display name.")
  public String name = "Button";

  @Comment("Vanilla item used by the button.")
  public String item = "minecraft:barrier";

  @Comment("Optional custom item model path.")
  public String textureName;

  @Comment("Inventory slot occupied by the button.")
  public int slotIndex = -1;

  @Comment("Additional lines shown below the button name.")
  public List<String> lore = new ArrayList<>();

  public transient Component nameComponent;
  public transient Item resolvedItem;
  public transient Identifier modelPath;
  public transient List<Component> loreComponents = new ArrayList<>();

  public ButtonConfig() {}

  public ButtonConfig(
      String name, String item, String textureName, int slotIndex, List<String> lore) {
    this.name = name;
    this.item = item;
    this.textureName = textureName;
    this.slotIndex = slotIndex;
    this.lore = new ArrayList<>(lore);
  }

  public void initialize(String key, String fileName) {
    nameComponent = Utils.formatDisplayName(name == null ? "Button " + key : name);
    lore = lore == null ? new ArrayList<>() : lore;
    loreComponents = lore.stream().map(Utils::formatDisplayName).toList();

    if (item == null || item.isEmpty()) {
      ModInit.LOGGER.error("Button '{}' in {} is missing 'item' field.", key, fileName);
      item = "minecraft:barrier";
    }
    String itemId = item.contains(":") ? item : "minecraft:" + item.toLowerCase();
    resolvedItem = BuiltInRegistries.ITEM.getValue(Identifier.parse(itemId));
    modelPath = null;
    if (textureName == null || textureName.isEmpty()) {
      return;
    }

    try {
      RuntimeModelManager.requestItemModel(textureName, false, 0);
      modelPath = ModInit.id(textureName);
    } catch (Exception exception) {
      ModInit.LOGGER.error(
          "Failed to request model for button '{}' (item: {}, texture: {}).",
          key,
          itemId,
          textureName,
          exception);
    }
  }
}
