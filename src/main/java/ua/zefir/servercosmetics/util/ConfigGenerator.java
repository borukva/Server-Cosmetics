package ua.zefir.servercosmetics.util;

import static ua.zefir.servercosmetics.config.MainConfig.SERVER_COSMETICS_DIR;

import com.mojang.brigadier.context.CommandContext;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.config.Json5ConfigStore;
import ua.zefir.servercosmetics.data.CustomItemDefinition;
import ua.zefir.servercosmetics.data.CustomItemRegistry;
import ua.zefir.servercosmetics.data.ItemType;

public class ConfigGenerator {

  public static int generateCosmeticDefinitions(CommandContext<CommandSourceStack> context) {
    Path assetsDir = SERVER_COSMETICS_DIR.resolve("Assets");
    if (!Files.isDirectory(assetsDir)) {
      context
          .getSource()
          .sendFailure(
              Component.literal("Assets directory not found at " + assetsDir.toAbsolutePath()));
      return 0;
    }

    long generatedCount;
    try (Stream<Path> pathStream = Files.walk(assetsDir)) {
      generatedCount =
          pathStream
              .filter(
                  path ->
                      Files.isRegularFile(path)
                          && path.getFileName().toString().toLowerCase().endsWith(".json"))
              .filter(ConfigGenerator::processSingleModelFile)
              .count();
    } catch (IOException e) {
      ModInit.LOGGER.error("Error walking assets directory for config generation", e);
      context
          .getSource()
          .sendFailure(
              Component.literal("An error occurred while scanning models. Check console."));
      return 0;
    }

    if (generatedCount > 0) {
      context
          .getSource()
          .sendSuccess(
              () ->
                  Component.literal(
                      "Successfully generated "
                          + generatedCount
                          + " new cosmetic definitions in 'Cosmetics/generated'. Use '/sc reload' to load them."),
              true);
    } else {
      context
          .getSource()
          .sendSuccess(
              () -> Component.literal("No new models found to generate definitions for."), false);
    }

    return (int) generatedCount;
  }

  private static boolean processSingleModelFile(Path jsonFilePath) {
    String fileName = jsonFilePath.getFileName().toString();
    String cosmeticId = fileName.substring(0, fileName.lastIndexOf('.')).toLowerCase(Locale.ROOT);

    if (CustomItemRegistry.getCosmetic(cosmeticId) != null) {
      return false;
    }

    Path outputDir = SERVER_COSMETICS_DIR.resolve("Cosmetics/generated");
    ensureDirectoryExists(outputDir);

    Path configFile = outputDir.resolve(cosmeticId + ".json5");
    if (Files.exists(configFile)) {
      return false;
    }

    ItemType inferredType = inferTypeFromFileName(cosmeticId);
    String displayName = prettifyName(cosmeticId);
    String permission = String.format("%s.cosmetics.%s", ModInit.MOD_ID, cosmeticId);

    try {
      CustomItemDefinition definition = new CustomItemDefinition();
      definition.type = inferredType.toString();
      definition.displayName = displayName;
      definition.lore = List.of("");
      definition.permission = permission;
      Json5ConfigStore.write(configFile, Json5ConfigStore.toObject(definition, configFile));
      ModInit.LOGGER.info("Generated new cosmetic definition: " + configFile.getFileName());
      return true;
    } catch (IOException e) {
      ModInit.LOGGER.error("Failed to create or save cosmetic definition for " + cosmeticId, e);
      return false;
    }
  }

  private static void ensureDirectoryExists(Path path) {
    try {
      Files.createDirectories(path);
    } catch (IOException e) {
      ModInit.LOGGER.error("Failed to create generated cosmetics directory", e);
    }
  }

  private static ItemType inferTypeFromFileName(String cosmeticId) {
    if (cosmeticId.contains("helmet")) return ItemType.HELMET;
    if (cosmeticId.contains("chestplate")) return ItemType.CHESTPLATE;
    if (cosmeticId.contains("leggings")) return ItemType.LEGGINGS;
    if (cosmeticId.contains("boots")) return ItemType.BOOTS;
    if (cosmeticId.contains("hat")) return ItemType.HAT;
    if (cosmeticId.contains("body")) return ItemType.BODY_COSMETIC;
    return ItemType.HAT;
  }

  private static String prettifyName(String rawName) {
    rawName = rawName.replace("_", " ").replace("-", " ");
    String[] words = rawName.split(" ");
    StringBuilder pretty = new StringBuilder();
    for (String word : words) {
      if (!word.isEmpty()) {
        pretty.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1)).append(" ");
      }
    }
    return pretty.toString().trim();
  }
}
