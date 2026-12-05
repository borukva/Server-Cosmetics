package ua.zefir.servercosmetics.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import blue.endless.jankson.JsonObject;
import blue.endless.jankson.JsonPrimitive;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig.EquipmentSlot;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.datagen.RuntimeModelManager;
import ua.zefir.servercosmetics.util.Utils;

class EquipmentSlotConfigTest {

  @org.junit.jupiter.api.BeforeAll
  static void initializeLoader() {
    if (net.fabricmc.loader.impl.launch.FabricLauncherBase.getLauncher() == null)
      new net.fabricmc.loader.impl.launch.knot.Knot(net.fabricmc.api.EnvType.SERVER);
  }

  @AfterEach
  void clearRequestedModels() {
    RuntimeModelManager.clearRequestedModels();
  }

  @Test
  void convertsPositionToInventoryIndex() {
    EquipmentSlot slot = new EquipmentSlot(List.of(2, 4), ItemType.HAT.name(), true, "Head");

    slot.initialize("head");

    assertEquals(22, slot.slotIndex);
    assertEquals(ItemType.HAT, slot.itemType);
  }

  @Test
  void equipmentSlotTooltipUsesConfigurableRightClickHint() {
    CosmeticsGuiConfig.Messages defaults = new CosmeticsGuiConfig.Messages();
    JsonObject json = Json5ConfigStore.toObject(defaults, Path.of("CosmeticsGUI.json5"));

    assertEquals(
        "<lang 'servercosmetics.gui.unequip_hint'>", json.get(String.class, "unequipCosmeticLore"));
    assertFalse(json.containsKey("removeCosmetic"));
    assertFalse(json.containsKey("removeCosmeticLore"));
    assertFalse(json.containsKey("unequipCosmeticLoreComponent"));

    json.put("unequipCosmeticLore", new JsonPrimitive("&eRight-click to remove this cosmetic"));
    CosmeticsGuiConfig.Messages configured =
        Json5ConfigStore.fromObject(json, CosmeticsGuiConfig.Messages.class);

    assertEquals("&eRight-click to remove this cosmetic", configured.unequipCosmeticLore);
  }

  @Test
  void defaultSlotModelsReferenceBundledTextures() throws Exception {
    List<EquipmentSlot> slots = new CosmeticsGuiConfig.EquipmentSlots().initialize();
    Map<String, String> expectedModels =
        Map.of(
            "head", "paperdoll_head",
            "body", "paperdoll_body",
            "chest", "paperdoll_chest",
            "legs", "paperdoll_legs",
            "feet", "paperdoll_feet");
    Map<String, byte[]> generated = new HashMap<>();
    RuntimeModelManager.generateAndProvideModels(generated::put);

    for (EquipmentSlot slot : slots) {
      String model = expectedModels.get(slot.key);
      assertEquals(model, slot.textureName);
      assertEquals("minecraft:paper", slot.item);
      assertEquals("servercosmetics:" + model, slot.modelPath.toString());
      byte[] definition = generated.get("assets/servercosmetics/items/" + model + ".json");
      assertNotNull(definition);
      assertTrue(
          new String(definition, StandardCharsets.UTF_8).contains("servercosmetics:item/" + model));
      byte[] itemModel = generated.get("assets/servercosmetics/models/item/" + model + ".json");
      assertNotNull(itemModel);
      assertTrue(
          new String(itemModel, StandardCharsets.UTF_8).contains("servercosmetics:item/" + model));
      try (var texture =
          getClass()
              .getResourceAsStream("/assets/servercosmetics/textures/item/" + model + ".png")) {
        assertNotNull(texture);
        assertNotNull(ImageIO.read(texture));
      }
    }
  }

  @Test
  void placeholderTextureCanBeCustomizedAndDisabledOnReload() {
    EquipmentSlot slot =
        new EquipmentSlot(List.of(1, 3), ItemType.HAT.name(), true, "Hat", "custom_head");

    slot.initialize("head");

    assertEquals("servercosmetics:custom_head", slot.modelPath.toString());
    slot.textureName = "";

    slot.initialize("head");

    assertNull(slot.modelPath);
  }

  @Test
  void placeholderAppearanceComesFromConfiguration() {
    JsonObject json = new JsonObject();
    json.put("type", new JsonPrimitive("BOOTS"));
    json.put("item", new JsonPrimitive("DIAMOND"));
    json.put("displayName", new JsonPrimitive("&bCustom feet slot"));
    EquipmentSlot slot = Json5ConfigStore.fromObject(json, EquipmentSlot.class);
    slot.lore = List.of("&7Custom description");

    slot.initialize("feet");

    assertEquals("minecraft:diamond", slot.itemId.toString());
    assertEquals(Utils.formatDisplayName("&bCustom feet slot"), slot.displayNameComponent);
    assertEquals(List.of(Utils.formatDisplayName("&7Custom description")), slot.loreComponents);
    assertNull(slot.modelPath);
    JsonObject saved = Json5ConfigStore.toObject(slot, Path.of("CosmeticsGUI.json5"));
    assertEquals("DIAMOND", saved.get(String.class, "item"));
    assertEquals("&bCustom feet slot", saved.get(String.class, "displayName"));
    assertFalse(saved.containsKey("itemId"));
    assertFalse(saved.containsKey("displayNameComponent"));
    assertFalse(saved.containsKey("loreComponents"));
  }

  @Test
  void placeholderAppearanceRefreshesOnReload() {
    EquipmentSlot slot = new EquipmentSlot();
    slot.initialize("head");
    slot.item = "minecraft:emerald";
    slot.displayName = "Updated name";
    slot.lore = List.of("Updated lore");

    slot.initialize("head");

    assertEquals("minecraft:emerald", slot.itemId.toString());
    assertEquals("Updated name", slot.displayNameComponent.getString());
    assertEquals("Updated lore", slot.loreComponents.getFirst().getString());
  }

  @Test
  void invalidPlaceholderItemUsesDefault() {
    EquipmentSlot slot = new EquipmentSlot();
    slot.item = "invalid item";

    slot.initialize("head");

    assertEquals("minecraft:paper", slot.itemId.toString());
  }
}
