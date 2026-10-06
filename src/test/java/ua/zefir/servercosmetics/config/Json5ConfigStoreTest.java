package ua.zefir.servercosmetics.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import blue.endless.jankson.Comment;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class Json5ConfigStoreTest {

  @TempDir Path directory;

  @Test
  void mergesDefaultsWithoutRemovingCommentsOrUnknownKeys() throws Exception {
    Path path = directory.resolve("config.json5");
    Files.writeString(
        path,
        """
        {
          // User value
          enabled: false,
          unknown: "preserved",
        }
        """);

    TestConfig config = Json5ConfigStore.load(path, TestConfig.class, TestConfig::new);

    assertEquals(false, config.enabled);
    assertEquals(3, config.nested.count);
    String saved = Files.readString(path);
    assertTrue(saved.contains("User value"));
    assertTrue(saved.contains("unknown"));
    assertTrue(saved.contains("nested"));
  }

  @Test
  void omitsTransientRuntimeFields() {
    TestConfig config = new TestConfig();
    config.runtimeValue = "initialized";

    assertFalse(
        Json5ConfigStore.toObject(config, directory.resolve("config.json5"))
            .containsKey("runtimeValue"));
  }

  public static class TestConfig {
    @Comment("Whether the feature is enabled.")
    public boolean enabled = true;

    public Nested nested = new Nested();
    public transient String runtimeValue;
  }

  public static class Nested {
    public int count = 3;
  }
}
