package ua.zefir.servercosmetics.migration;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.yaml.snakeyaml.Yaml;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.config.Json5ConfigStore;

final class V1ConfigMigration {

  private static final String YAML_EXTENSION = ".yml";
  private static final String JSON5_EXTENSION = ".json5";
  private static final List<String> ROOT_CONFIGS =
      List.of("config.yml", "CosmeticsGUI.yml", "ItemSkinsGUI.yml");

  private V1ConfigMigration() {}

  static void migrate(Path configDirectory) {
    Path backupDirectory = configDirectory.resolve("backups/v1");
    Path manifestPath = backupDirectory.resolve("migration-complete.json");
    if (Files.exists(manifestPath)) {
      return;
    }

    try {
      List<Path> sources = findSources(configDirectory);
      if (sources.isEmpty()) {
        return;
      }

      Map<String, String> hashes = backup(configDirectory, backupDirectory, sources);
      convert(configDirectory, sources);
      writeManifest(manifestPath, hashes);
      ModInit.LOGGER.info(
          "Migrated {} YAML configurations to JSON5. Backups are stored in {}.",
          sources.size(),
          backupDirectory);
    } catch (Exception exception) {
      throw new IllegalStateException(
          "Failed to migrate YAML configurations in " + configDirectory, exception);
    }
  }

  private static List<Path> findSources(Path configDirectory) throws IOException {
    List<Path> result = new ArrayList<>();
    for (String name : ROOT_CONFIGS) {
      Path path = configDirectory.resolve(name);
      if (Files.isRegularFile(path)) {
        result.add(path);
      }
    }
    addDefinitions(configDirectory.resolve("Cosmetics"), result);
    addDefinitions(configDirectory.resolve("ItemSkins"), result);
    result.sort(Comparator.comparing(Path::toString));
    return result;
  }

  private static void addDefinitions(Path directory, List<Path> result) throws IOException {
    if (!Files.isDirectory(directory)) {
      return;
    }
    try (var paths = Files.walk(directory)) {
      paths
          .filter(Files::isRegularFile)
          .filter(path -> path.getFileName().toString().toLowerCase().endsWith(YAML_EXTENSION))
          .forEach(result::add);
    }
  }

  private static Map<String, String> backup(
      Path configDirectory, Path backupDirectory, List<Path> sources) throws IOException {
    Map<String, String> hashes = new LinkedHashMap<>();
    for (Path source : sources) {
      Path relative = configDirectory.relativize(source);
      Path backup = backupDirectory.resolve(relative);
      String sourceHash = sha256(source);
      if (Files.exists(backup) && !sourceHash.equals(sha256(backup))) {
        backup = backupDirectory.resolve("retries").resolve(sourceHash).resolve(relative);
      }
      if (Files.notExists(backup)) {
        Files.createDirectories(backup.getParent());
        Files.copy(source, backup, StandardCopyOption.COPY_ATTRIBUTES);
      }
      if (Files.size(source) != Files.size(backup) || !sourceHash.equals(sha256(backup))) {
        throw new IOException("Backup verification failed for " + source + " at " + backup);
      }
      hashes.put(relative.toString().replace('\\', '/'), sourceHash);
    }
    return hashes;
  }

  private static void convert(Path configDirectory, List<Path> sources) throws Exception {
    Yaml yaml = new Yaml();
    Path mainConfig = configDirectory.resolve("config.yml");
    boolean legacyMode =
        Files.isRegularFile(mainConfig)
            && Boolean.TRUE.equals(readYaml(yaml, mainConfig).get("legacyMode"));
    for (Path source : sources) {
      Path target = json5Target(source);
      if (Files.exists(target)) {
        Json5ConfigStore.loadObject(target);
        continue;
      }

      Map<String, Object> normalized = normalizeMap(readYaml(yaml, source), source);
      if (source.equals(mainConfig)) {
        normalized.remove("legacyMode");
      }
      if (source.startsWith(configDirectory.resolve("Cosmetics"))
          || source.startsWith(configDirectory.resolve("ItemSkins"))) {
        normalizeDefinition(normalized, legacyMode);
      }
      Json5ConfigStore.write(target, Json5ConfigStore.toObject(normalized, target));
      Json5ConfigStore.loadObject(target);
      if (!target.normalize().startsWith(configDirectory.normalize())) {
        throw new IOException("Migration target escaped the configuration directory: " + target);
      }
    }
  }

  private static Map<?, ?> readYaml(Yaml yaml, Path source) throws IOException {
    Object value;
    try (Reader reader = Files.newBufferedReader(source, StandardCharsets.UTF_8)) {
      value = yaml.load(reader);
    }
    if (value == null) {
      return Map.of();
    }
    if (value instanceof Map<?, ?> map) {
      return map;
    }
    throw new IOException("YAML configuration root must be a mapping: " + source);
  }

  private static void normalizeDefinition(Map<String, Object> definition, boolean legacyMode) {
    Object type = definition.get("type");
    boolean itemSkin = type == null || "ITEM_SKIN".equalsIgnoreCase(type.toString());
    Object availableItem = definition.remove("availableItem");
    Object cosmeticItem = definition.remove("cosmeticItem");
    Object legacyItem = itemSkin ? (legacyMode ? availableItem : null) : cosmeticItem;
    if (!(legacyItem instanceof Map<?, ?> legacy)) {
      return;
    }

    if (definition.get("displayName") == null) {
      copyLegacyField(definition, legacy, "displayName");
    }
    Object lore = definition.get("lore");
    if (lore == null || lore instanceof List<?> lines && lines.isEmpty()) {
      copyLegacyField(definition, legacy, "lore");
    }
    if (!itemSkin && definition.get("material") == null) {
      copyLegacyField(definition, legacy, "material");
    }
  }

  private static void copyLegacyField(
      Map<String, Object> definition, Map<?, ?> legacy, String field) {
    Object value = legacy.get(field);
    if (value != null) {
      definition.put(field, value);
    }
  }

  private static Map<String, Object> normalizeMap(Map<?, ?> source, Path path) throws IOException {
    Map<String, Object> result = new LinkedHashMap<>();
    for (Map.Entry<?, ?> entry : source.entrySet()) {
      if (!(entry.getKey() instanceof String key)) {
        throw new IOException("Configuration contains a non-string key in " + path);
      }
      String normalizedKey = normalizeKey(key);
      Object value = normalizeValue(entry.getValue(), path);
      if (key.equals(normalizedKey)) {
        result.put(normalizedKey, value);
      } else {
        result.putIfAbsent(normalizedKey, value);
      }
    }
    return result;
  }

  private static Object normalizeValue(Object value, Path path) throws IOException {
    if (value instanceof Map<?, ?> map) {
      return normalizeMap(map, path);
    }
    if (value instanceof List<?> list) {
      List<Object> result = new ArrayList<>(list.size());
      for (Object element : list) {
        result.add(normalizeValue(element, path));
      }
      return result;
    }
    return value;
  }

  private static String normalizeKey(String key) {
    return switch (key) {
      case "display-name" -> "displayName";
      case "available-item" -> "availableItem";
      case "cosmetic-item" -> "cosmeticItem";
      case "dyable" -> "dyeable";
      case "show-owned-skins-enabled" -> "showOwnedSkinsEnabled";
      case "show-owned-skins-disabled" -> "showOwnedSkinsDisabled";
      default -> key;
    };
  }

  private static Path json5Target(Path source) {
    String fileName = source.getFileName().toString();
    return source.resolveSibling(
        fileName.substring(0, fileName.length() - YAML_EXTENSION.length()) + JSON5_EXTENSION);
  }

  private static void writeManifest(Path path, Map<String, String> hashes) throws IOException {
    MigrationManifest manifest = new MigrationManifest();
    manifest.completedAt = Instant.now().toString();
    manifest.files = hashes;
    Json5ConfigStore.write(path, Json5ConfigStore.toObject(manifest, path));
  }

  private static String sha256(Path path) throws IOException {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      try (var input = Files.newInputStream(path)) {
        byte[] buffer = new byte[8192];
        int read;
        while ((read = input.read(buffer)) >= 0) {
          digest.update(buffer, 0, read);
        }
      }
      return HexFormat.of().formatHex(digest.digest());
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 is unavailable", exception);
    }
  }

  private static class MigrationManifest {
    public int version = 1;
    public String completedAt;
    public Map<String, String> files = new LinkedHashMap<>();
  }
}
