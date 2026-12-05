package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import blue.endless.jankson.JsonObject;
import blue.endless.jankson.JsonPrimitive;
import java.nio.file.Path;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig;
import ua.zefir.servercosmetics.config.Json5ConfigStore;

class SelectedSlotIndicatorTest {
  @BeforeAll
  static void configureLoader() throws Exception {
    if (net.fabricmc.loader.impl.launch.FabricLauncherBase.getLauncher() == null)
      new net.fabricmc.loader.impl.launch.knot.Knot(net.fabricmc.api.EnvType.SERVER);
    var configDir = FabricLoaderImpl.class.getDeclaredField("configDir");
    configDir.setAccessible(true);
    configDir.set(FabricLoaderImpl.INSTANCE, Path.of("build", "test-config"));
  }

  @Test
  void noSelectionUsesNoneWithExistingConfiguration() {
    CosmeticsGuiConfig config = new CosmeticsGuiConfig();
    config.messages =
        Json5ConfigStore.fromObject(new JsonObject(), CosmeticsGuiConfig.Messages.class);
    config.messages.selectedSlot = "<yellow>Selected: ${slot}";
    config.messages.selectedSlotNone = "None";

    assertEquals("Selected: None", config.selectedSlotMessage(null).getString());
    assertEquals("Selected: Hat", config.selectedSlotMessage(Component.literal("Hat")).getString());
    assertEquals("Selected: None", config.selectedSlotMessage(null).getString());
  }

  @Test
  void noSelectionTextAndPromptAreConfigurable() {
    JsonObject json = new JsonObject();
    json.put("selectedSlot", new JsonPrimitive("Slot: ${slot}"));
    json.put("selectedSlotNone", new JsonPrimitive("Not selected"));
    json.put("selectSlotPrompt", new JsonPrimitive("Choose equipment"));
    CosmeticsGuiConfig config = new CosmeticsGuiConfig();
    config.messages = Json5ConfigStore.fromObject(json, CosmeticsGuiConfig.Messages.class);
    config.messages.initialize();

    assertEquals("Slot: Not selected", config.selectedSlotMessage(null).getString());
    assertEquals("Choose equipment", config.messages.selectSlotPromptComponent.getString());
    assertEquals("Slot: Boots", config.selectedSlotMessage(Component.literal("Boots")).getString());
  }
}
