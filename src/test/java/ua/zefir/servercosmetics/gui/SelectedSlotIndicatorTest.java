package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import blue.endless.jankson.JsonObject;
import blue.endless.jankson.JsonPrimitive;
import java.nio.file.Path;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig;
import ua.zefir.servercosmetics.config.Json5ConfigStore;

class SelectedSlotIndicatorTest {
  @BeforeAll
  static void configureLoader() throws Exception {
    var configDir = FabricLoaderImpl.class.getDeclaredField("configDir");
    configDir.setAccessible(true);
    configDir.set(FabricLoaderImpl.INSTANCE, Path.of("build", "test-config"));
  }

  @Test
  void noSelectionUsesNoneWithExistingConfiguration() {
    CosmeticsGuiConfig config = new CosmeticsGuiConfig();
    config.messages =
        Json5ConfigStore.fromObject(new JsonObject(), CosmeticsGuiConfig.Messages.class);

    assertEquals("§eSelected: None", config.selectedSlotMessage(null).getString());
    assertEquals("§eSelected: Hat", config.selectedSlotMessage("Hat").getString());
    assertEquals("§eSelected: None", config.selectedSlotMessage(null).getString());
  }

  @Test
  void noSelectionTextAndPromptAreConfigurable() {
    JsonObject json = new JsonObject();
    json.put("selectedSlot", new JsonPrimitive("Slot: %s"));
    json.put("selectedSlotNone", new JsonPrimitive("Not selected"));
    json.put("selectSlotPrompt", new JsonPrimitive("Choose equipment"));
    CosmeticsGuiConfig config = new CosmeticsGuiConfig();
    config.messages = Json5ConfigStore.fromObject(json, CosmeticsGuiConfig.Messages.class);
    config.messages.initialize();

    assertEquals("Slot: Not selected", config.selectedSlotMessage(null).getString());
    assertEquals("Choose equipment", config.messages.selectSlotPromptComponent.getString());
    assertEquals("Slot: Boots", config.selectedSlotMessage("Boots").getString());
  }
}
