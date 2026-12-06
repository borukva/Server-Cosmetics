package ua.zefir.servercosmetics.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import eu.pb4.polymer.resourcepack.api.ResourcePackBuilder;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.data.BodyCosmeticsData;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.CustomItemRegistry;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.datagen.RuntimeModelManager;

public class ResourcePackAssetProcessor {

  private static final String TARGET_TEXTURE_PATH = "assets/servercosmetics/textures/";
  private static final String TARGET_MODEL_PATH = "assets/servercosmetics/models/item/";
  private static final String TARGET_ARMOR_TEXTURE_PATH =
      "assets/servercosmetics/textures/entity/equipment/";

  private record PathResolveResult(String fullPath, String correctedFileName) {}

  public static void registerListener() {
    PolymerResourcePackUtils.RESOURCE_PACK_CREATION_EVENT.register(
        builder -> {
          CustomItemRegistry.materializeAll();
          RuntimeModelManager.generateAndProvideModels(builder::addData);
        });
    // Apply local assets after Polymer copies bundled mod assets.
    PolymerResourcePackUtils.RESOURCE_PACK_AFTER_INITIAL_CREATION_EVENT.register(
        ResourcePackAssetProcessor::processResourcePackAssets);
  }

  private static void processResourcePackAssets(ResourcePackBuilder builder) {
    Path resourcePackSourceDir = MainConfig.SERVER_COSMETICS_DIR.resolve("Assets");
    processResourcePackAssets(resourcePackSourceDir, builder);
  }

  static void processResourcePackAssets(Path resourcePackSourceDir, ResourcePackBuilder writer) {
    processLanguageAssets(resourcePackSourceDir.resolve("lang"), writer);
    if (!ensureDirectoryExists(resourcePackSourceDir)) {
      return;
    }

    ModInit.LOGGER.info("Scanning for resources in: {}", resourcePackSourceDir.toAbsolutePath());
    try (Stream<Path> pathStream = Files.walk(resourcePackSourceDir)) {
      pathStream
          .filter(Files::isRegularFile)
          .filter(path -> !path.startsWith(resourcePackSourceDir.resolve("lang")))
          .forEach(path -> processAssetFile(path, writer));
    } catch (IOException e) {
      ModInit.LOGGER.error(
          "Error walking directory {} for resource pack generation",
          resourcePackSourceDir.toAbsolutePath(),
          e);
    }
  }

  private static void processLanguageAssets(Path directory, ResourcePackBuilder writer) {
    String target = "assets/servercosmetics/lang/";
    Map<String, JsonObject> languages = new TreeMap<>();
    for (String locale : List.of("en_us", "uk_ua")) {
      try (var stream =
          ResourcePackAssetProcessor.class.getResourceAsStream("/" + target + locale + ".json")) {
        if (stream == null) throw new IOException("Missing bundled language " + locale);
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
          languages.put(locale, JsonParser.parseReader(reader).getAsJsonObject());
        }
      } catch (IOException | RuntimeException exception) {
        ModInit.LOGGER.error("Could not read bundled language {}", locale, exception);
      }
    }
    mergeLocalLanguageAssets(directory, languages);
    JsonObject russian = new JsonObject();
    for (JsonObject entries : languages.values()) {
      for (String key : entries.keySet()) russian.addProperty(key, "СЛАВА УКРАЇНІ");
    }
    languages.put("ru_ru", russian);
    for (var language : languages.entrySet()) {
      String name = language.getKey() + ".json";
      addData(
          writer,
          target + name,
          name,
          language.getValue().toString().getBytes(StandardCharsets.UTF_8));
    }
  }

  private static void mergeLocalLanguageAssets(Path directory, Map<String, JsonObject> languages) {
    if (!Files.isDirectory(directory)) return;
    try (var files = Files.list(directory)) {
      for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
        String name = file.getFileName().toString();
        if (!name.matches("[a-z0-9_]+\\.json") || name.equals("ru_ru.json")) continue;
        mergeLanguageAsset(file, languages);
      }
    } catch (IOException exception) {
      ModInit.LOGGER.warn("Could not scan language assets in {}", directory, exception);
    }
  }

  private static void mergeLanguageAsset(Path file, Map<String, JsonObject> languages) {
    try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
      JsonObject entries = JsonParser.parseReader(reader).getAsJsonObject();
      for (var entry : entries.entrySet()) {
        if (!entry.getValue().isJsonPrimitive()
            || !entry.getValue().getAsJsonPrimitive().isString()) {
          throw new IllegalArgumentException("Expected string translation for " + entry.getKey());
        }
      }
      String name = file.getFileName().toString();
      String locale = name.substring(0, name.length() - 5);
      JsonObject merged = languages.computeIfAbsent(locale, ignored -> new JsonObject());
      for (var entry : entries.entrySet()) merged.add(entry.getKey(), entry.getValue());
    } catch (IOException | RuntimeException exception) {
      ModInit.LOGGER.warn("Ignoring invalid language asset {}", file, exception);
    }
  }

  private static boolean ensureDirectoryExists(Path path) {
    if (Files.isDirectory(path)) {
      return true;
    }
    if (Files.notExists(path)) {
      try {
        Files.createDirectories(path);
        ModInit.LOGGER.info("Created directory: {}", path.toAbsolutePath());
        return true;
      } catch (IOException e) {
        ModInit.LOGGER.error("Failed to create assets directory: {}", path.toAbsolutePath(), e);
        return false;
      }
    }
    ModInit.LOGGER.warn("Path exists but is not a directory: {}", path);
    return false;
  }

  private static void processAssetFile(Path filePath, ResourcePackBuilder builder) {
    String fileName = filePath.getFileName().toString().toLowerCase(Locale.ROOT);

    try {
      byte[] data = Files.readAllBytes(filePath);
      String baseName = filePath.getFileName().toString();

      if (fileName.endsWith(".png")) {
        processPngAsset(builder, baseName, fileName, data);
      } else if (fileName.endsWith(".json")) {
        processJsonAsset(builder, baseName, fileName, data);
      } else if (fileName.endsWith(".mcmeta")) {
        addData(builder, TARGET_TEXTURE_PATH + "item/" + baseName, baseName, data);
      }
    } catch (IOException e) {
      ModInit.LOGGER.error("Failed to read file {} for resource pack", filePath, e);
    }
  }

  private static void processPngAsset(
      ResourcePackBuilder builder, String fileName, String fileNameLower, byte[] data) {
    PathResolveResult result = resolveTexturePath(fileName, fileNameLower);
    addData(builder, result.fullPath(), result.correctedFileName(), data);
  }

  private static PathResolveResult resolveTexturePath(String fileName, String fileNameLower) {
    String targetBaseDir;
    String finalName = fileName;

    if (fileNameLower.endsWith("_helmet.png")
        || fileNameLower.endsWith("_chestplate.png")
        || fileNameLower.endsWith("_leggings.png")
        || fileNameLower.endsWith("_boots.png")) {

      targetBaseDir = TARGET_TEXTURE_PATH + "item/";
      finalName =
          fileName
              .replace("_helmet.png", "_head.png")
              .replace("_chestplate.png", "_chest.png")
              .replace("_leggings.png", "_legs.png")
              .replace("_boots.png", "_feet.png");

    } else if (fileNameLower.endsWith("_head.png")
        || fileNameLower.endsWith("_chest.png")
        || fileNameLower.endsWith("_legs.png")
        || fileNameLower.endsWith("_feet.png")) {
      targetBaseDir = TARGET_TEXTURE_PATH + "item/";
    } else if (fileNameLower.endsWith("_layer_1.png") || fileNameLower.endsWith("_humanoid.png")) {
      targetBaseDir = TARGET_ARMOR_TEXTURE_PATH + "humanoid/";
      finalName =
          fileName.replace("_armor_layer_1", "").replace("_layer_1", "").replace("_humanoid", "");
    } else if (fileNameLower.endsWith("_layer_2.png")
        || fileNameLower.endsWith("_humanoid_leggings.png")) {
      targetBaseDir = TARGET_ARMOR_TEXTURE_PATH + "humanoid_leggings/";
      finalName =
          fileName
              .replace("_armor_layer_2", "")
              .replace("_layer_2", "")
              .replace("_humanoid_leggings", "");
    } else {
      targetBaseDir = TARGET_TEXTURE_PATH + "item/";
    }

    return new PathResolveResult(targetBaseDir + finalName, finalName);
  }

  private static void processJsonAsset(
      ResourcePackBuilder builder, String fileName, String fileNameLower, byte[] data) {
    String cosmeticId = fileNameLower.substring(0, fileNameLower.lastIndexOf('.'));
    CustomItemEntry cosmeticEntry = CustomItemRegistry.getCosmetic(cosmeticId);

    if (cosmeticEntry != null) {
      ItemType type = cosmeticEntry.type();
      if (type.isBodyCosmetic()) {
        String content = new String(data, StandardCharsets.UTF_8);
        handleBodyCosmeticJson(
            builder, JsonParser.parseString(content).getAsJsonObject(), fileName, cosmeticEntry);
        return;
      }
    }

    addData(builder, TARGET_MODEL_PATH + fileName, fileName, data);
  }

  private static void handleBodyCosmeticJson(
      ResourcePackBuilder builder,
      JsonObject originalJson,
      String fileName,
      CustomItemEntry entry) {
    BodyCosmeticsData data = (BodyCosmeticsData) entry.cosmeticData();
    JsonObject jsonSneaking = JsonParser.parseString(originalJson.toString()).getAsJsonObject();

    addHeadDisplay(originalJson, data.normalRotation(), data.normalTranslation(), data.scale());
    addData(
        builder,
        TARGET_MODEL_PATH + fileName,
        fileName,
        originalJson.toString().getBytes(StandardCharsets.UTF_8));

    addHeadDisplay(jsonSneaking, data.sneakingRotation(), data.sneakingTranslation(), data.scale());

    String sneakingFileName = fileName.replace(".json", "_sneaking.json");
    addData(
        builder,
        TARGET_MODEL_PATH + sneakingFileName,
        sneakingFileName,
        jsonSneaking.toString().getBytes(StandardCharsets.UTF_8));
  }

  private static void addHeadDisplay(
      JsonObject parentJson, List<Number> rotation, List<Number> translation, List<Number> scale) {
    JsonObject displayObj =
        parentJson.has("display") ? parentJson.getAsJsonObject("display") : null;
    if (displayObj == null) {
      displayObj = new JsonObject();
      parentJson.add("display", displayObj);
    }

    JsonObject headObj = displayObj.has("head") ? displayObj.getAsJsonObject("head") : null;
    if (headObj == null) {
      headObj = new JsonObject();
      displayObj.add("head", headObj);
    }

    if (rotation != null) headObj.add("rotation", toJsonArray(rotation));
    if (translation != null) headObj.add("translation", toJsonArray(translation));
    if (scale != null) headObj.add("scale", toJsonArray(scale));
  }

  private static JsonArray toJsonArray(List<Number> values) {
    JsonArray array = new JsonArray(values.size());
    for (Number value : values) {
      array.add(value);
    }
    return array;
  }

  private static void addData(
      ResourcePackBuilder builder, String path, String fileName, byte[] data) {
    if (builder.addData(path, data)) {
      ModInit.LOGGER.debug("Added {} -> {}", fileName, path);
    } else {
      ModInit.LOGGER.warn("Could not add {} as {} (maybe duplicate?)", fileName, path);
    }
  }
}
