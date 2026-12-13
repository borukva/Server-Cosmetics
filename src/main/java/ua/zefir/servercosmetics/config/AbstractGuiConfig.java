package ua.zefir.servercosmetics.config;

import blue.endless.jankson.Comment;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.util.Utils;

public abstract class AbstractGuiConfig {

  @Comment("Title displayed at the top of the GUI.")
  public String guiName = "Default GUI Name";

  @Comment("Slots used to display cosmetics or item skins.")
  public List<Integer> displaySlots =
      new ArrayList<>(
          List.of(
              19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43));

  @Comment("Number of GUI rows, from 1 to 6.")
  public int guiRows = 6;

  @Comment("Filter identifiers that should not be available in this GUI.")
  public List<String> disabledFilters = new ArrayList<>();

  public transient Path configFilePath;
  public transient Component title;
  public transient MenuType<ChestMenu> menuType;
  public transient boolean usesPlayerInventory;
  public transient CommonMessages commonMessages;
  public transient CommonButtons commonButtons;

  protected AbstractGuiConfig(String configFileName) {
    configFilePath = MainConfig.SERVER_COSMETICS_DIR.resolve(configFileName);
  }

  public final void init() {
    AbstractGuiConfig loaded = loadConfig();
    guiName = loaded.guiName;
    displaySlots = loaded.displaySlots == null ? new ArrayList<>() : loaded.displaySlots;
    guiRows = loaded.guiRows;
    disabledFilters = loaded.disabledFilters == null ? new ArrayList<>() : loaded.disabledFilters;
    copySpecificConfig(loaded);
    initializeCommon();
    initializeSpecific();
  }

  private void initializeCommon() {
    if (guiRows < 1 || guiRows > 6) {
      ModInit.LOGGER.warn(
          "Invalid guiRows value '{}' in {}. Must be between 1 and 6. Defaulting to 6.",
          guiRows,
          configFilePath.getFileName());
      guiRows = 6;
    }
    menuType = menuType(guiRows);
    title = Utils.formatDisplayName(guiName);
  }

  protected static MenuType<ChestMenu> menuType(int rows) {
    return switch (rows) {
      case 1 -> MenuType.GENERIC_9x1;
      case 2 -> MenuType.GENERIC_9x2;
      case 3 -> MenuType.GENERIC_9x3;
      case 4 -> MenuType.GENERIC_9x4;
      case 5 -> MenuType.GENERIC_9x5;
      default -> MenuType.GENERIC_9x6;
    };
  }

  protected abstract AbstractGuiConfig loadConfig();

  protected abstract void copySpecificConfig(AbstractGuiConfig loaded);

  protected abstract void initializeSpecific();

  public static class CommonMessages {
    @Comment("Text shown for cosmetics the player can use.")
    public String unlocked = "<lang 'servercosmetics.gui.unlocked'>";

    @Comment("Text shown for cosmetics the player cannot use.")
    public String locked = "<lang 'servercosmetics.gui.locked'>";

    public transient Component unlockedComponent;
    public transient Component lockedComponent;

    public void initialize() {
      unlockedComponent = Utils.formatDisplayName(unlocked);
      lockedComponent = Utils.formatDisplayName(locked);
    }
  }

  public static class CommonButtons {
    public ButtonConfig next =
        new ButtonConfig(
            "<lang 'servercosmetics.gui.next'>", "minecraft:paper", "next", 51, List.of());
    public ButtonConfig previous =
        new ButtonConfig(
            "<lang 'servercosmetics.gui.back'>", "minecraft:paper", "previous", 47, List.of());
    public ButtonConfig removeSkin =
        new ButtonConfig(
            "<lang 'servercosmetics.gui.remove_skin'>", "minecraft:paper", "remove", 49, List.of());
    public ButtonConfig noCosmeticsAvailable =
        new ButtonConfig(
            "<lang 'servercosmetics.gui.no_cosmetics'>", "minecraft:barrier", null, -1, List.of());
    public FilterButtons filter = new FilterButtons();

    public void initialize(String fileName) {
      next.initialize("next", fileName);
      previous.initialize("previous", fileName);
      removeSkin.initialize("removeSkin", fileName);
      noCosmeticsAvailable.initialize("noCosmeticsAvailable", fileName);
      filter.initialize(fileName);
    }
  }

  public static class FilterButtons {
    public ButtonConfig showOwnedSkinsEnabled =
        new ButtonConfig(
            "&bOwned Cosmetics Filter",
            "minecraft:diamond_chestplate",
            null,
            10,
            List.of(
                "&aShow owned cosmetics only <green>(Enabled)",
                "",
                "&aClick to change the mode!",
                ""));
    public ButtonConfig showOwnedSkinsDisabled =
        new ButtonConfig(
            "&bOwned Cosmetics Filter",
            "minecraft:golden_chestplate",
            null,
            10,
            List.of(
                "&7Show owned cosmetics only <blue>(Disabled)",
                "",
                "&aClick to change the mode!",
                ""));

    public void initialize(String fileName) {
      showOwnedSkinsEnabled.initialize("filter.showOwnedSkinsEnabled", fileName);
      showOwnedSkinsDisabled.initialize("filter.showOwnedSkinsDisabled", fileName);
    }
  }
}
