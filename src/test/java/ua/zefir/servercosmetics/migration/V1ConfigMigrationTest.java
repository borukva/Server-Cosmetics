package ua.zefir.servercosmetics.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.zefir.servercosmetics.config.Json5ConfigStore;

class V1ConfigMigrationTest {

  @TempDir Path directory;

  @Test
  void backsUpAndConvertsAllYamlWhileLeavingSourcesInPlace() throws Exception {
    write("config.yml", "legacyMode: true\n");
    write("Cosmetics/hats/example.yml", "type: HAT\nmaterial: paper\ndisplay-name: Example\n");

    V1ConfigMigration.migrate(directory);

    assertTrue(Files.exists(directory.resolve("config.yml")));
    assertTrue(Files.exists(directory.resolve("Cosmetics/hats/example.yml")));
    assertTrue(Files.exists(directory.resolve("backups/v1/config.yml")));
    assertTrue(Files.exists(directory.resolve("backups/v1/Cosmetics/hats/example.yml")));
    assertTrue(Files.exists(directory.resolve("config.json5")));
    assertTrue(Files.exists(directory.resolve("Cosmetics/hats/example.json5")));
    assertTrue(Files.exists(directory.resolve("backups/v1/migration-complete.json")));
    assertTrue(
        Json5ConfigStore.loadObject(directory.resolve("config.json5"))
            .getBoolean("legacyMode", false));
    assertEquals(
        "Example",
        Json5ConfigStore.loadObject(directory.resolve("Cosmetics/hats/example.json5"))
            .get(String.class, "display-name"));
  }

  @Test
  void completedMigrationIsIdempotent() throws Exception {
    write("config.yml", "legacyMode: false\n");
    V1ConfigMigration.migrate(directory);
    String target = Files.readString(directory.resolve("config.json5"));
    Files.writeString(directory.resolve("config.yml"), "legacyMode: true\n");

    V1ConfigMigration.migrate(directory);

    assertEquals(target, Files.readString(directory.resolve("config.json5")));
  }

  @Test
  void conflictingBackupStopsBeforeConversion() throws Exception {
    write("config.yml", "legacyMode: false\n");
    write("backups/v1/config.yml", "legacyMode: true\n");

    assertThrows(IllegalStateException.class, () -> V1ConfigMigration.migrate(directory));
    assertTrue(Files.notExists(directory.resolve("config.json5")));
  }

  private void write(String relativePath, String content) throws Exception {
    Path path = directory.resolve(relativePath);
    Files.createDirectories(path.getParent());
    Files.writeString(path, content);
  }
}
