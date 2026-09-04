package ua.zefir.servercosmetics.config;

import blue.endless.jankson.Comment;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import ua.zefir.servercosmetics.util.Utils;

public class MainConfig {

  public static final Path SERVER_COSMETICS_DIR =
      FabricLoader.getInstance().getConfigDir().resolve("ServerCosmetics");

  private Permissions permissions = new Permissions();
  private ConfigReload configReload = new ConfigReload();

  @Comment("Recommended: false for new setups.")
  private boolean legacyMode;

  public void load() {
    MainConfig loaded =
        Json5ConfigStore.load(
            SERVER_COSMETICS_DIR.resolve("config.json5"), MainConfig.class, MainConfig::new);
    permissions = loaded.permissions;
    configReload = loaded.configReload;
    legacyMode = loaded.legacyMode;
  }

  public String getConfigReloadPermission() {
    return permissions.reloadAllConfigs;
  }

  public String getItemSkinsReloadPermission() {
    return permissions.reloadItemSkins;
  }

  public String getCosmeticsReloadPermission() {
    return permissions.reloadCosmetics;
  }

  public Component getSuccessConfigReloadMessage() {
    return Utils.formatDisplayName(configReload.message.success);
  }

  public Component getErrorConfigReloadMessage() {
    return Utils.formatDisplayName(configReload.message.error);
  }

  public boolean isLegacyMode() {
    return legacyMode;
  }

  public static class Permissions {
    private String reloadAllConfigs = "servercosmetics.reload";
    private String reloadItemSkins = "servercosmetics.reload.itemskins";
    private String reloadCosmetics = "servercosmetics.reload.cosmetics";
  }

  public static class ConfigReload {
    private Messages message = new Messages();
  }

  public static class Messages {
    private String success = "&aConfig successfully reload!";
    private String error = "&cAn error occurred during configs reload!";
  }
}
