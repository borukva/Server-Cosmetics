package ua.zefir.servercosmetics.config;

import blue.endless.jankson.Jankson;
import blue.endless.jankson.JsonElement;
import blue.endless.jankson.JsonGrammar;
import blue.endless.jankson.JsonObject;
import blue.endless.jankson.api.SyntaxError;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.function.Supplier;
import ua.zefir.servercosmetics.migration.CosmeticsGuiConfigMigration;

public final class Json5ConfigStore {

  private static final Jankson JANKSON = Jankson.builder().build();

  private Json5ConfigStore() {}

  public static <T> T load(Path path, Class<T> type, Supplier<T> defaultsFactory) {
    T defaults = defaultsFactory.get();
    JsonObject defaultJson = toObject(defaults, path);

    try {
      Files.createDirectories(path.getParent());
      JsonObject json;
      boolean changed;
      if (Files.notExists(path)) {
        json = defaultJson;
        changed = true;
      } else {
        json = JANKSON.load(path.toFile());
        changed = type == CosmeticsGuiConfig.class && CosmeticsGuiConfigMigration.migrate(json);
        changed |= mergeMissing(json, defaultJson);
      }

      if (changed) {
        write(path, json);
      }
      return JANKSON.fromJson(json, type);
    } catch (SyntaxError exception) {
      throw new IllegalStateException(
          "Invalid JSON5 configuration " + path + ": " + exception.getCompleteMessage(), exception);
    } catch (Exception exception) {
      throw new IllegalStateException("Failed to load JSON5 configuration " + path, exception);
    }
  }

  public static JsonObject loadObject(Path path) throws IOException, SyntaxError {
    return JANKSON.load(path.toFile());
  }

  public static <T> T fromObject(JsonObject object, Class<T> type) {
    try {
      return JANKSON.fromJson(object, type);
    } catch (Exception exception) {
      throw new IllegalArgumentException(
          "Failed to deserialize JSON5 object as " + type.getName(), exception);
    }
  }

  public static JsonObject toObject(Object value, Path path) {
    JsonElement json = JANKSON.toJson(value);
    if (json instanceof JsonObject object) {
      return object;
    }
    throw new IllegalArgumentException("Configuration root must be an object: " + path);
  }

  public static void write(Path path, JsonObject object) throws IOException {
    Files.createDirectories(path.getParent());
    Path temporary = Files.createTempFile(path.getParent(), path.getFileName().toString(), ".tmp");
    try {
      Files.writeString(
          temporary,
          object.toJson(JsonGrammar.JSON5, 0) + System.lineSeparator(),
          StandardCharsets.UTF_8);
      try {
        Files.move(
            temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } catch (AtomicMoveNotSupportedException exception) {
        Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
      }
    } finally {
      Files.deleteIfExists(temporary);
    }
  }

  private static boolean mergeMissing(JsonObject target, JsonObject defaults) {
    boolean changed = false;
    for (Map.Entry<String, JsonElement> entry : defaults.entrySet()) {
      String key = entry.getKey();
      JsonElement current = target.get(key);
      if (current == null) {
        target.put(key, entry.getValue().clone(), defaults.getComment(key));
        changed = true;
        continue;
      }
      if (current instanceof JsonObject currentObject
          && entry.getValue() instanceof JsonObject defaultObject) {
        changed |= mergeMissing(currentObject, defaultObject);
      }
    }
    return changed;
  }
}
