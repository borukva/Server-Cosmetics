package ua.zefir.servercosmetics.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import blue.endless.jankson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ua.zefir.servercosmetics.config.Json5ConfigStore;
import ua.zefir.servercosmetics.data.CustomItemDefinition;

class V1ConfigMigrationTest {

  @TempDir Path directory;

  @Test
  void backsUpAndConvertsAllYamlWhileLeavingSourcesInPlace() throws Exception {
    write("config.yml", "legacyMode: true\n");
    write(
        "Cosmetics/hats/example.yml",
        """
        type: HAT
        material: paper
        display-name: Example
        available-item:
          lore: [Available]
        cosmetic-item:
          lore: [Selected]
        buttons:
          filter:
            show-owned-skins-enabled:
              item: lime_dye
            show-owned-skins-disabled:
              item: gray_dye
        """);

    V1ConfigMigration.migrate(directory);

    assertTrue(Files.exists(directory.resolve("config.yml")));
    assertTrue(Files.exists(directory.resolve("Cosmetics/hats/example.yml")));
    assertTrue(Files.exists(directory.resolve("backups/v1/config.yml")));
    assertTrue(Files.exists(directory.resolve("backups/v1/Cosmetics/hats/example.yml")));
    assertTrue(Files.exists(directory.resolve("config.json5")));
    assertTrue(Files.exists(directory.resolve("Cosmetics/hats/example.json5")));
    assertTrue(Files.exists(directory.resolve("backups/v1/migration-complete.json")));
    assertFalse(
        Json5ConfigStore.loadObject(directory.resolve("config.json5")).containsKey("legacyMode"));
    assertEquals(
        "Example",
        Json5ConfigStore.loadObject(directory.resolve("Cosmetics/hats/example.json5"))
            .get(String.class, "displayName"));
    String migrated = Files.readString(directory.resolve("Cosmetics/hats/example.json5"));
    assertFalse(migrated.contains("availableItem"));
    assertFalse(migrated.contains("cosmeticItem"));
    assertTrue(migrated.contains("Selected"));
    assertTrue(migrated.contains("showOwnedSkinsEnabled"));
    assertTrue(migrated.contains("showOwnedSkinsDisabled"));
    assertFalse(migrated.contains("display-name"));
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

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void convertsLegacyCosmeticsRegardlessOfLegacyMode(boolean legacyMode) throws Exception {
    write("config.yml", "legacyMode: " + legacyMode + "\n");
    write(
        "Cosmetics/legacy.yml",
        """
        type: HAT
        lore: []
        dyable: true
        cosmetic-item:
          material: leather_horse_armor
          display-name: Legacy Hat
          lore: [Legacy lore]
        """);

    V1ConfigMigration.migrate(directory);

    JsonObject json = Json5ConfigStore.loadObject(directory.resolve("Cosmetics/legacy.json5"));
    CustomItemDefinition definition = Json5ConfigStore.fromObject(json, CustomItemDefinition.class);
    assertEquals("Legacy Hat", definition.displayName);
    assertEquals(List.of("Legacy lore"), definition.lore);
    assertEquals(List.of("leather_horse_armor"), definition.materials());
    assertTrue(definition.isDyeable());
    assertFalse(json.containsKey("cosmeticItem"));
    assertFalse(json.containsKey("dyable"));
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void migratesLegacyItemSkinFieldsOnlyWhenEnabledInYaml(boolean legacyMode) throws Exception {
    write("config.yml", "legacyMode: " + legacyMode + "\n");
    write(
        "ItemSkins/legacy.yml",
        """
        material: [diamond_sword, netherite_sword]
        available-item:
          display-name: Legacy Sword
          lore: [Legacy lore]
        """);

    V1ConfigMigration.migrate(directory);

    JsonObject json = Json5ConfigStore.loadObject(directory.resolve("ItemSkins/legacy.json5"));
    assertEquals(legacyMode, json.containsKey("displayName"));
    assertEquals(legacyMode, json.containsKey("lore"));
    if (legacyMode) {
      assertEquals("Legacy Sword", json.get(String.class, "displayName"));
      assertEquals(
          List.of("Legacy lore"),
          Json5ConfigStore.fromObject(json, CustomItemDefinition.class).lore);
    }
    assertEquals(
        List.of("diamond_sword", "netherite_sword"),
        Json5ConfigStore.fromObject(json, CustomItemDefinition.class).materials());
    assertFalse(json.containsKey("availableItem"));
  }

  @Test
  void missingYamlFlagDoesNotEnableLegacyItemSkins() throws Exception {
    write("ItemSkins/legacy.yml", "material: paper\navailable-item:\n  display-name: Legacy\n");

    V1ConfigMigration.migrate(directory);

    JsonObject json = Json5ConfigStore.loadObject(directory.resolve("ItemSkins/legacy.json5"));
    assertFalse(json.containsKey("displayName"));
    assertFalse(json.containsKey("availableItem"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"Cosmetics", "ItemSkins"})
  void modernFieldsTakePrecedenceOverLegacyFields(String folder) throws Exception {
    write("config.yml", "legacyMode: true\n");
    write(
        folder + "/modern.yml",
        (folder.equals("Cosmetics") ? "type: HAT\n" : "type: ITEM_SKIN\n")
            + """
            material: paper
            displayName: Modern
            lore: [Modern lore]
            dyeable: false
            dyable: true
            available-item:
              display-name: Legacy
              lore: [Legacy lore]
            cosmetic-item:
              material: leather_horse_armor
              display-name: Legacy
              lore: [Legacy lore]
            """);

    V1ConfigMigration.migrate(directory);

    JsonObject json = Json5ConfigStore.loadObject(directory.resolve(folder + "/modern.json5"));
    CustomItemDefinition definition = Json5ConfigStore.fromObject(json, CustomItemDefinition.class);
    assertEquals("Modern", definition.displayName);
    assertEquals(List.of("Modern lore"), definition.lore);
    assertEquals(List.of("paper"), definition.materials());
    assertFalse(definition.isDyeable());
    assertFalse(json.containsKey("availableItem"));
    assertFalse(json.containsKey("cosmeticItem"));
  }

  @Test
  void changedSourcePreservesOriginalAndCreatesVerifiedRetryBackup() throws Exception {
    String original = "legacyMode: true\n";
    String corrected = "legacyMode: false\n";
    write("config.yml", corrected);
    write("backups/v1/config.yml", original);

    V1ConfigMigration.migrate(directory);

    assertEquals(original, Files.readString(directory.resolve("backups/v1/config.yml")));
    assertEquals(corrected, Files.readString(retryBackup("config.yml", corrected)));
    assertFalse(
        Json5ConfigStore.loadObject(directory.resolve("config.json5")).containsKey("legacyMode"));
  }

  @Test
  void correctedYamlRecoversAfterFailedMigration() throws Exception {
    String original = "type: [\n";
    String corrected = "type: HAT\nmaterial: paper\ndisplay-name: Corrected\n";
    String relative = "Cosmetics/hats/broken.yml";
    write("Cosmetics/hats/a.yml", "type: HAT\nmaterial: paper\n");
    write(relative, original);

    assertThrows(IllegalStateException.class, () -> V1ConfigMigration.migrate(directory));
    assertTrue(Files.notExists(directory.resolve("backups/v1/migration-complete.json")));
    assertEquals(original, Files.readString(directory.resolve("backups/v1").resolve(relative)));
    String converted = Files.readString(directory.resolve("Cosmetics/hats/a.json5"));
    write(relative, corrected);

    V1ConfigMigration.migrate(directory);

    assertEquals(original, Files.readString(directory.resolve("backups/v1").resolve(relative)));
    assertEquals(corrected, Files.readString(retryBackup(relative, corrected)));
    assertEquals(converted, Files.readString(directory.resolve("Cosmetics/hats/a.json5")));
    assertEquals(
        "Corrected",
        Json5ConfigStore.loadObject(directory.resolve("Cosmetics/hats/broken.json5"))
            .get(String.class, "displayName"));
    assertEquals(
        hash(corrected),
        Json5ConfigStore.loadObject(directory.resolve("backups/v1/migration-complete.json"))
            .getObject("files")
            .get(String.class, relative));
  }

  @Test
  void corruptedRetryBackupStopsBeforeConversion() throws Exception {
    String corrected = "legacyMode: false\n";
    write("config.yml", corrected);
    write("backups/v1/config.yml", "legacyMode: true\n");
    Path retry = retryBackup("config.yml", corrected);
    Files.createDirectories(retry.getParent());
    Files.writeString(retry, "corrupted\n");

    assertThrows(IllegalStateException.class, () -> V1ConfigMigration.migrate(directory));

    assertTrue(Files.notExists(directory.resolve("config.json5")));
    assertTrue(Files.notExists(directory.resolve("backups/v1/migration-complete.json")));
    assertEquals("corrupted\n", Files.readString(retry));
  }

  private Path retryBackup(String relativePath, String content) throws Exception {
    return directory.resolve("backups/v1/retries").resolve(hash(content)).resolve(relativePath);
  }

  private static String hash(String content) throws Exception {
    return HexFormat.of()
        .formatHex(
            MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8)));
  }

  private void write(String relativePath, String content) throws Exception {
    Path path = directory.resolve(relativePath);
    Files.createDirectories(path.getParent());
    Files.writeString(path, content);
  }
}
