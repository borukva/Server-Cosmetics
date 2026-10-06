package ua.zefir.servercosmetics.config;

import blue.endless.jankson.Comment;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import ua.zefir.servercosmetics.util.Utils;

public class MainConfig {

  public static final Path SERVER_COSMETICS_DIR =
      FabricLoader.getInstance().getConfigDir().resolve("ServerCosmetics");

  @Comment("Permissions used by ServerCosmetics commands.")
  public Permissions permissions = new Permissions();

  @Comment("Messages sent after configuration reloads.")
  public ConfigReload configReload = new ConfigReload();

  @Comment("Recommended: false for new setups.")
  public boolean legacyMode = false;

  public transient Component successReloadMessage;
  public transient Component errorReloadMessage;

  public void load() {
    MainConfig loaded =
        Json5ConfigStore.load(
            SERVER_COSMETICS_DIR.resolve("config.json5"), MainConfig.class, MainConfig::new);
    permissions = loaded.permissions == null ? new Permissions() : loaded.permissions;
    configReload = loaded.configReload == null ? new ConfigReload() : loaded.configReload;
    configReload.message = configReload.message == null ? new Messages() : configReload.message;
    legacyMode = loaded.legacyMode;
    successReloadMessage = Utils.formatDisplayName(configReload.message.success);
    errorReloadMessage = Utils.formatDisplayName(configReload.message.error);
  }

  public static class Permissions {
    @Comment("Permission required to reload all configuration files.")
    public String reloadAllConfigs = "servercosmetics.reload";

    @Comment("Permission required to reload item skin configuration files.")
    public String reloadItemSkins = "servercosmetics.reload.itemskins";

    @Comment("Permission required to reload cosmetic configuration files.")
    public String reloadCosmetics = "servercosmetics.reload.cosmetics";
  }

  public static class ConfigReload {
    public Messages message = new Messages();
  }

  public static class Messages {
    public String success = "&aConfig successfully reload!";
    public String error = "&cAn error occurred during configs reload!";
  }
}
