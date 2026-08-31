package ua.zefir.servercosmetics.datagen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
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
        (path, data) -> {
          if (path.equals("assets/servercosmetics/items/changed_model.json")) {
            definitions.incrementAndGet();
          }
        });

    assertEquals(1, definitions.get());
  }
}
