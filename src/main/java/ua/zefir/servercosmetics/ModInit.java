package ua.zefir.servercosmetics;

import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.zefir.servercosmetics.command.CosmeticCommands;
import ua.zefir.servercosmetics.config.ConfigManager;
import ua.zefir.servercosmetics.data.CosmeticComponents;
import ua.zefir.servercosmetics.database.DatabaseManager;
import ua.zefir.servercosmetics.datafixer.NbtDataFixer;
import ua.zefir.servercosmetics.datagen.ui.UiResourceCreator;

public class ModInit implements ModInitializer {
  public static final String MOD_ID = "servercosmetics";
  public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

  @Override
  public void onInitialize() {
    String version =
        FabricLoader.getInstance()
            .getModContainer(MOD_ID)
            .orElseThrow()
            .getMetadata()
            .getVersion()
            .getFriendlyString();
    if (version.contains("-dev.")) {
      LOGGER.warn("=====================================================");
      LOGGER.warn("You are using development version of ServerCosmetics!");
      LOGGER.warn("Support is limited, as features might be unfinished!");
      LOGGER.warn("You are on your own!");
      LOGGER.warn("=====================================================");
    }

    CosmeticComponents.initialize();
    PolymerItemUtils.CONTEXT_ITEM_CHECK.register(
        (stack, context) -> NbtDataFixer.readCosmeticComponent(stack) != null);
    ConfigManager.registerConfigs();
    DatabaseManager.init();

    CosmeticCommands.registerCommands();
    UiResourceCreator.setup();

    PolymerResourcePackUtils.addModAssets(MOD_ID);
    PolymerResourcePackUtils.markAsRequired();
  }

  public static Identifier id(String path) {
    return Identifier.fromNamespaceAndPath(MOD_ID, path);
  }
}
