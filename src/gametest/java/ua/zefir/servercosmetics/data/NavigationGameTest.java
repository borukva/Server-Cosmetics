package ua.zefir.servercosmetics.data;

import com.mojang.authlib.GameProfile;
import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.gui.SimpleGui;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ua.zefir.servercosmetics.config.AbstractGuiConfig;
import ua.zefir.servercosmetics.config.ButtonConfig;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig;
import ua.zefir.servercosmetics.config.ItemSkinsGuiConfig;
import ua.zefir.servercosmetics.config.MainConfig;
import ua.zefir.servercosmetics.cosmetic.GuiStateHolder;
import ua.zefir.servercosmetics.gui.CosmeticsGui;
import ua.zefir.servercosmetics.gui.PagedItemDisplayGui;

public class NavigationGameTest {
  @GameTest
  public void cosmeticsNavigationUsesRealButtonsAndRemembersPages(GameTestHelper helper)
      throws Exception {
    var field = CustomItemRegistry.class.getDeclaredField("catalog");
    field.setAccessible(true);
    var catalog = (CustomItemCatalog) field.get(null);
    var original = List.copyOf(catalog.entries());
    try {
      catalog.clear();
      catalog.add(item("nav0", ItemType.HAT));
      catalog.add(item("nav1", ItemType.BOOTS));
      catalog.add(item("nav2", ItemType.BODY_COSMETIC));
      catalog.add(item("nav3", ItemType.HAT));
      catalog.add(item("nav4", ItemType.HAT));
      catalog.add(item("nav5", ItemType.ITEM_SKIN));
      var config = initialize(new CosmeticsGuiConfig());
      config.equipmentSlotList = List.of();
      config.presetSlots = List.of();
      config.gridSlots = List.of(0, 1);
      config.selectedSlotIndex = 10;
      config.typeFilterButtonIndex = 12;
      config.availableFilterButtonIndex = 13;
      config.sortByButtonIndex = 14;
      config.previousPageSlot = 42;
      config.nextPageSlot = 43;
      var player =
          FakePlayer.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "navigation-test"));
      var state = (GuiStateHolder) player;
      var gui = new CosmeticsGui(player, config);
      gui.populateGui();
      helper.assertTrue(
          gui.getGuiElement(13).getItemStack().is(Items.CHEST), "Show all by default");
      click(gui, 13);
      helper.assertTrue(
          gui.getGuiElement(13).getItemStack().is(Items.ENDER_CHEST), "Unlocked only");
      helper.assertTrue(
          gui.getGuiElement(0) == null && gui.getGuiElement(1) == null,
          "The unlocked filter must hide the locked catalog");
      assertDirections(helper, gui, Set.of());
      click(gui, 13);
      assertFirstItem(helper, gui, "nav0");
      var playerList = helper.getLevel().getServer().getPlayerList();
      var profile = new NameAndId(player.getGameProfile());
      playerList.op(profile, Optional.of(LevelBasedPermissionSet.OWNER), Optional.empty());
      try {
        click(gui, 43);
        assertFirstItem(helper, gui, "nav2");
        click(gui, 13);
        assertFirstItem(helper, gui, "nav0");
        assertDirections(helper, gui, Set.of(43));
        helper.assertValueEqual(
            state.getGuiCurrentPage(), 0, "Filtering must reset the saved page");
        click(gui, 13);
      } finally {
        playerList.deop(profile);
      }
      click(gui, 12);
      assertFirstItem(helper, gui, "nav0");
      click(gui, 12);
      assertFirstItem(helper, gui, "nav1");
      click(gui, 12);
      assertFirstItem(helper, gui, "nav2");
      click(gui, 12);
      assertFirstItem(helper, gui, "nav1");
      click(gui, 12);
      openSecondPageWithDefaultButtons(helper, gui);
      helper.assertValueEqual(state.getGuiCurrentPage(), 1, "Next click must save the page");
      configureButtons(config);
      gui.populateGui();
      assertCustomButtons(helper, gui, config);
      helper.assertTrue(
          gui.getGuiElement(47) == null && gui.getGuiElement(51) == null,
          "Cosmetics navigation must use navigation slots rather than button defaults");
      click(gui, 43);
      assertDirections(helper, gui, Set.of(42));
      assertFirstItem(helper, gui, "nav4");
      helper.assertTrue(gui.getGuiElement(1) == null, "Item skins must not appear in cosmetics");
      var reopened = new CosmeticsGui(player, config);
      reopened.populateGui();
      verifyNavigationFromLastPage(helper, reopened);
      catalog.removeIf(entry -> !entry.id().equals("nav0"));
      reopened.populateGui();
      assertDirections(helper, reopened, Set.of());
      assertFirstItem(helper, reopened, "nav0");
      helper.assertValueEqual(
          state.getGuiCurrentPage(), 0, "Shrinking results must normalize the saved page");
      catalog.clear();
      reopened.populateGui();
      assertDirections(helper, reopened, Set.of());
      catalog.add(item("nav0", ItemType.HAT));
      config.gridSlots = List.of();
      reopened.populateGui();
      assertDirections(helper, reopened, Set.of());
    } finally {
      catalog.clear();
      original.forEach(catalog::add);
    }
    helper.succeed();
  }

  @GameTest
  public void pagedNavigationUsesRealButtonsAndClearsUnavailableDirections(GameTestHelper helper)
      throws Exception {
    var config = initialize(new ItemSkinsGuiConfig());
    config.displaySlots = List.of(0, 1);
    config.buttons.previous.slotIndex = 42;
    config.buttons.next.slotIndex = 43;
    var entries = new ArrayList<CustomItemEntry>();
    for (int i = 0; i < 5; i++) entries.add(item("nav" + i, ItemType.ITEM_SKIN));
    var player =
        FakePlayer.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "paged-navigation"));
    var gui = new PagedItemDisplayGui(player, config, () -> entries, (owner, entry, menu) -> {});
    openSecondPageWithDefaultButtons(helper, gui);
    configureButtons(config);
    gui.populateGui();
    assertCustomButtons(helper, gui, config);
    click(gui, 43);
    verifyNavigationFromLastPage(helper, gui);
    entries.subList(1, entries.size()).clear();
    gui.populateGui();
    assertDirections(helper, gui, Set.of());
    assertFirstItem(helper, gui, "nav0");
    entries.clear();
    gui.populateGui();
    assertDirections(helper, gui, Set.of());
    entries.add(item("nav0", ItemType.ITEM_SKIN));
    config.displaySlots = List.of();
    gui.populateGui();
    assertDirections(helper, gui, Set.of());
    helper.succeed();
  }

  private static void openSecondPageWithDefaultButtons(GameTestHelper helper, SimpleGui gui) {
    assertDirections(helper, gui, Set.of(43));
    assertTranslation(helper, gui, 43, "servercosmetics.gui.next");
    click(gui, 43);
    assertTranslation(helper, gui, 42, "servercosmetics.gui.back");
    assertFirstItem(helper, gui, "nav2");
  }

  private static void verifyNavigationFromLastPage(GameTestHelper helper, SimpleGui gui) {
    assertDirections(helper, gui, Set.of(42));
    assertFirstItem(helper, gui, "nav4");
    click(gui, 42);
    assertDirections(helper, gui, Set.of(42, 43));
    assertFirstItem(helper, gui, "nav2");
    click(gui, 42);
    assertDirections(helper, gui, Set.of(43));
    assertFirstItem(helper, gui, "nav0");
    click(gui, 43);
    click(gui, 43);
  }

  private static <T extends AbstractGuiConfig> T initialize(T config) throws Exception {
    var file = Files.createTempFile(MainConfig.SERVER_COSMETICS_DIR, "navigation_", ".json5");
    try {
      Files.writeString(file, "{}");
      config.configFilePath = file;
      config.init();
      config.usesPlayerInventory = false;
      return config;
    } finally {
      Files.deleteIfExists(file);
    }
  }

  private static CustomItemEntry item(String id, ItemType type) {
    var stack = new ItemStack(Items.PAPER);
    stack.set(DataComponents.CUSTOM_NAME, Component.literal(id));
    return new CustomItemEntry(
        id,
        "test.navigation",
        Component.literal(id),
        () -> stack,
        type,
        "minecraft:paper",
        0,
        null,
        type == ItemType.BOOTS,
        null);
  }

  private static void configureButtons(AbstractGuiConfig config) {
    var previous = config.commonButtons.previous;
    previous.name = "Custom back";
    previous.item = "minecraft:diamond";
    previous.textureName = "custom_back";
    previous.lore = List.of("Back lore");
    previous.initialize("previous", "navigation-test");
    var next = config.commonButtons.next;
    next.name = "Custom next";
    next.item = "minecraft:emerald";
    next.textureName = null;
    next.lore = List.of("Next lore");
    next.initialize("next", "navigation-test");
  }

  private static void assertCustomButtons(
      GameTestHelper helper, SimpleGui gui, AbstractGuiConfig config) {
    assertButton(helper, gui, 42, config.commonButtons.previous);
    assertButton(helper, gui, 43, config.commonButtons.next);
  }

  private static void assertButton(
      GameTestHelper helper, SimpleGui gui, int slot, ButtonConfig expected) {
    var stack = gui.getGuiElement(slot).getItemStack();
    helper.assertValueEqual(stack.getItem(), expected.resolvedItem, "Navigation carrier item");
    helper.assertValueEqual(
        stack.getHoverName().getString(), expected.nameComponent.getString(), "Navigation name");
    helper.assertValueEqual(
        stack.get(DataComponents.LORE).lines().stream().map(Component::getString).toList(),
        expected.lore,
        "Navigation lore");
    var model =
        expected.modelPath == null
            ? expected.resolvedItem.components().get(DataComponents.ITEM_MODEL)
            : expected.modelPath;
    helper.assertValueEqual(
        stack.get(DataComponents.ITEM_MODEL), model, "Optional navigation texture");
  }

  private static void assertDirections(GameTestHelper helper, SimpleGui gui, Set<Integer> visible) {
    for (int slot : List.of(42, 43)) {
      helper.assertValueEqual(
          gui.getGuiElement(slot) != null,
          visible.contains(slot),
          "Navigation presence at slot " + slot);
    }
  }

  private static void assertFirstItem(GameTestHelper helper, SimpleGui gui, String id) {
    helper.assertValueEqual(
        gui.getGuiElement(0).getItemStack().getHoverName().getString(),
        id,
        "Navigation must render the requested page");
  }

  private static void assertTranslation(
      GameTestHelper helper, SimpleGui gui, int slot, String key) {
    helper.assertTrue(
        hasTranslation(gui.getGuiElement(slot).getItemStack().getHoverName(), key),
        "Navigation must retain shared translation " + key);
  }

  private static boolean hasTranslation(Component component, String key) {
    if (component.getContents() instanceof TranslatableContents text && text.getKey().equals(key)) {
      return true;
    }
    return component.getSiblings().stream().anyMatch(child -> hasTranslation(child, key));
  }

  private static void click(SimpleGui gui, int slot) {
    gui.getGuiElement(slot).getGuiCallback().click(slot, ClickType.MOUSE_LEFT, null, gui);
  }
}
