package ua.zefir.servercosmetics.gui.paperdoll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.datagen.RuntimeModelManager;

class PresetIconRendererTest {
  @AfterEach
  void clearModels() {
    RuntimeModelManager.clearRequestedModels();
  }

  @Test
  void selectsSharedEmptyIconAndNumberedSavedIcons() {
    List<String> saved =
        List.of(
            "preset_icon_saved1",
            "preset_icon_saved2",
            "preset_icon_saved3",
            "preset_icon_saved4",
            "preset_icon_saved5",
            "preset_icon_saved6");
    for (int i = 0; i < 6; i++) {
      assertEquals(
          Identifier.parse("servercosmetics:preset_icon_none"),
          PresetIconRenderer.getModelId(i, false));
      assertEquals(
          Identifier.parse("servercosmetics:" + saved.get(i)),
          PresetIconRenderer.getModelId(i, true));
    }
  }

  @Test
  void unsupportedIndicesHaveNoCustomModel() {
    for (boolean saved : List.of(false, true)) {
      assertNull(PresetIconRenderer.getModelId(-1, saved));
      assertNull(PresetIconRenderer.getModelId(6, saved));
      assertNull(PresetIconRenderer.getModelId(Integer.MAX_VALUE, saved));
    }
  }

  @Test
  void registersModelsWithEditableDemoAssetsAfterEachReload() throws Exception {
    for (int reload = 0; reload < 2; reload++) {
      RuntimeModelManager.clearRequestedModels();
      PresetIconRenderer.registerModels();
      Map<String, byte[]> generated = new HashMap<>();
      RuntimeModelManager.generateAndProvideModels(generated::put);
      assertEquals(14, generated.size());
      for (String name :
          List.of(
              "preset_icon_none",
              "preset_icon_saved1",
              "preset_icon_saved2",
              "preset_icon_saved3",
              "preset_icon_saved4",
              "preset_icon_saved5",
              "preset_icon_saved6")) {
        var definition = json(generated, "assets/servercosmetics/items/" + name + ".json");
        assertEquals(
            "servercosmetics:item/" + name,
            definition.getAsJsonObject("model").get("model").getAsString());
        var model = json(generated, "assets/servercosmetics/models/item/" + name + ".json");
        assertEquals(
            "servercosmetics:item/" + name,
            model.getAsJsonObject("textures").get("layer0").getAsString());
        try (var demoModel =
            getClass()
                .getResourceAsStream(
                    "/assets/servercosmetics/demo-configs/Assets/models/ui/" + name + ".json")) {
          assertNotNull(demoModel, name);
          var customModel =
              JsonParser.parseReader(new InputStreamReader(demoModel, StandardCharsets.UTF_8))
                  .getAsJsonObject();
          assertEquals("item/generated", customModel.get("parent").getAsString());
          assertEquals(
              "servercosmetics:item/" + name,
              customModel.getAsJsonObject("textures").get("layer0").getAsString());
        }
        try (var texture =
            getClass()
                .getResourceAsStream(
                    "/assets/servercosmetics/demo-configs/Assets/textures/ui/buttons/"
                        + name
                        + ".png")) {
          assertNotNull(texture, name);
          assertNotNull(ImageIO.read(texture), name);
        }
        assertNull(
            getClass().getResource("/assets/servercosmetics/textures/item/" + name + ".png"), name);
      }
    }
  }

  private static com.google.gson.JsonObject json(Map<String, byte[]> generated, String path) {
    byte[] bytes = generated.get(path);
    assertNotNull(bytes, path);
    return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
  }
}
