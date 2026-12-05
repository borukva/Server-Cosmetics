package ua.zefir.servercosmetics.datagen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.world.entity.EquipmentSlot;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RuntimeModelManagerTest {

  @AfterEach
  void clearRequests() {
    RuntimeModelManager.clearRequestedModels();
  }

  @Test
  void generatesDyeableOnlyRequestsWithConfiguredDefaultColor() {
    Map<String, byte[]> generated = new HashMap<>();

    RuntimeModelManager.requestItemModel("test_dyeable", true, 0x123456);
    RuntimeModelManager.generateAndProvideModels(generated::put);

    String definition =
        new String(
            generated.get("assets/servercosmetics/items/test_dyeable.json"),
            StandardCharsets.UTF_8);
    assertTrue(definition.contains("\"default\":1193046"));
  }

  @Test
  void keepsOnlyTheLatestModelKindForAnId() {
    AtomicInteger definitions = new AtomicInteger();

    RuntimeModelManager.requestItemModel("changed_model", false, 0);
    RuntimeModelManager.requestItemModel("changed_model", true, 0xFFFFFF);
    RuntimeModelManager.generateAndProvideModels(
        (path, _) -> {
          if (path.equals("assets/servercosmetics/items/changed_model.json")) {
            definitions.incrementAndGet();
          }
        });

    assertEquals(1, definitions.get());
  }

  @Test
  void armorItemAndEquipmentBothCarryDyeMetadataWithoutChestRequest() {
    Map<String, byte[]> generated = new HashMap<>();
    RuntimeModelManager.requestArmorModel("colored", EquipmentSlot.LEGS, true, 0x123456);
    RuntimeModelManager.generateAndProvideModels(generated::put);
    var item = json(generated, "assets/servercosmetics/items/colored_legs.json");
    var tint = item.getAsJsonObject("model").getAsJsonArray("tints").get(0).getAsJsonObject();
    assertEquals("minecraft:dye", tint.get("type").getAsString());
    assertEquals(0x123456, tint.get("default").getAsInt());
    var equipment = json(generated, "assets/servercosmetics/equipment/colored_legs.json");
    var layer =
        equipment
            .getAsJsonObject("layers")
            .getAsJsonArray("humanoid_leggings")
            .get(0)
            .getAsJsonObject();
    assertEquals(0x123456, layer.getAsJsonObject("dyeable").get("color_when_undyed").getAsInt());
    assertEquals("servercosmetics:colored", layer.get("texture").getAsString());
  }

  @Test
  void mixedArmorSlotsDoNotShareDyeSettingsOrOverwriteDefinitions() {
    Map<String, byte[]> generated = new HashMap<>();
    RuntimeModelManager.requestArmorModel("mixed", EquipmentSlot.HEAD, true, 0x123456);
    RuntimeModelManager.requestArmorModel("mixed", EquipmentSlot.CHEST, false, 0xFFFFFF);
    RuntimeModelManager.generateAndProvideModels(
        (path, bytes) -> {
          assertFalse(generated.containsKey(path), "Duplicate generated path: " + path);
          generated.put(path, bytes);
        });
    var helmet = json(generated, "assets/servercosmetics/equipment/mixed_head.json");
    var chest = json(generated, "assets/servercosmetics/equipment/mixed_chest.json");
    assertTrue(
        helmet
            .getAsJsonObject("layers")
            .getAsJsonArray("humanoid")
            .get(0)
            .getAsJsonObject()
            .has("dyeable"));
    assertFalse(
        chest
            .getAsJsonObject("layers")
            .getAsJsonArray("humanoid")
            .get(0)
            .getAsJsonObject()
            .has("dyeable"));
    assertFalse(
        json(generated, "assets/servercosmetics/items/mixed_chest.json")
            .getAsJsonObject("model")
            .has("tints"));
  }

  private static com.google.gson.JsonObject json(Map<String, byte[]> generated, String path) {
    assertTrue(generated.containsKey(path), "Missing generated asset: " + path);
    return JsonParser.parseString(new String(generated.get(path), StandardCharsets.UTF_8))
        .getAsJsonObject();
  }
}
