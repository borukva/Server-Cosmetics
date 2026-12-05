package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.*;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.NEW_NBT_KEY_CUSTOM_ITEM_ID;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElement;
import eu.pb4.sgui.api.elements.SimpleGuiElement;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import net.fabricmc.loader.impl.launch.FabricLauncherBase;
import net.fabricmc.loader.impl.launch.knot.Knot;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemLore;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.config.ItemSkinsGuiConfig;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.CustomItemRegistry;
import ua.zefir.servercosmetics.data.ItemType;

class ItemSkinsPreviewTest {
  @BeforeAll
  static void bootstrap() throws Exception {
    if (FabricLauncherBase.getLauncher() == null) new Knot(EnvType.SERVER);
    var configDir = FabricLoaderImpl.class.getDeclaredField("configDir");
    configDir.setAccessible(true);
    configDir.set(FabricLoaderImpl.INSTANCE, Path.of("build", "test-config"));
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    for (var item : List.of(Items.PAPER, Items.BARRIER)) {
      var holder = item.builtInRegistryHolder();
      if (!holder.areComponentsBound()) holder.bindComponents(DataComponentMap.EMPTY);
    }
  }

  @Test
  void separatePreviewAndPromptSlotsAreReplacedWithoutTouchingOtherSlots() {
    var gui = gui(5, 4);
    var untouched = new SimpleGuiElement(new ItemStack(Items.PAPER), GuiElement.EMPTY_CALLBACK);
    gui.setSlot(20, untouched);
    ItemSkinsGui.refreshSelectedItem(gui, ItemStack.EMPTY);
    assertNotNull(gui.getGuiElement(4));
    assertNull(gui.getGuiElement(5));
    var target = target();
    ItemSkinsGui.refreshSelectedItem(gui, target);
    assertNull(gui.getGuiElement(4));
    assertTrue(ItemStack.matches(target, gui.getGuiElement(5).getItemStack()));
    assertNotSame(target, gui.getGuiElement(5).getItemStack());
    for (String name : List.of("A", "A with skin", "A without skin")) {
      target.set(DataComponents.CUSTOM_NAME, Component.literal(name));
      ItemSkinsGui.refreshSelectedItem(gui, target);
      assertTrue(ItemStack.matches(target, gui.getGuiElement(5).getItemStack()));
    }
    ItemSkinsGui.refreshSelectedItem(gui, ItemStack.EMPTY);
    assertNull(gui.getGuiElement(5));
    assertNotNull(gui.getGuiElement(4));
    assertSame(untouched, gui.getGuiElement(20));
  }

  @Test
  void sharedPreviewAndPromptSlotDoesNotClearTheNewElement() {
    var gui = gui(4, 4);
    ItemSkinsGui.refreshSelectedItem(gui, target());
    assertEquals(
        "Target", gui.getGuiElement(4).getItemStack().get(DataComponents.CUSTOM_NAME).getString());
    ItemSkinsGui.refreshSelectedItem(gui, ItemStack.EMPTY);
    assertEquals(
        "Select item",
        gui.getGuiElement(4).getItemStack().get(DataComponents.CUSTOM_NAME).getString());
  }

  @Test
  void rightClickRemovesOnlyTheSkinAndRefreshesTheRealPreview() {
    var gui = gui(5, 4);
    var target = target();
    ItemSkinsGui.refreshSelectedItem(gui, target);
    gui.getGuiElement(5).getGuiCallback().click(5, ClickType.MOUSE_RIGHT, null, gui);
    assertFalse(
        target.get(DataComponents.CUSTOM_DATA).copyTag().contains(NEW_NBT_KEY_CUSTOM_ITEM_ID));
    assertTrue(ItemStack.matches(target, gui.getGuiElement(5).getItemStack()));
    assertNull(gui.getGuiElement(4));
  }

  @Test
  void shiftRightClickDoesNotRemoveAnUnknownSkin() {
    var gui = gui(5, 4);
    var target = target();
    var before = target.copy();
    ItemSkinsGui.refreshSelectedItem(gui, target);

    gui.getGuiElement(5).getGuiCallback().click(5, ClickType.MOUSE_RIGHT_SHIFT, null, gui);

    assertTrue(ItemStack.matches(before, target));
    assertTrue(ItemStack.matches(before, gui.getGuiElement(5).getItemStack()));
  }

  @Test
  void shiftRightClickLeavesNonDyeableSkinUntouched() throws Exception {
    var entries = registryEntries();
    var entry = skin(false);
    entries.add(entry);
    try {
      var gui = gui(5, 4);
      var target = target();
      CustomData.update(
          DataComponents.CUSTOM_DATA,
          target,
          tag -> tag.putString(NEW_NBT_KEY_CUSTOM_ITEM_ID, entry.id()));
      var before = target.copy();
      ItemSkinsGui.refreshSelectedItem(gui, target);

      gui.getGuiElement(5).getGuiCallback().click(5, ClickType.MOUSE_RIGHT_SHIFT, null, gui);

      assertTrue(ItemStack.matches(before, target));
      assertTrue(ItemStack.matches(before, gui.getGuiElement(5).getItemStack()));
    } finally {
      entries.remove(entry);
    }
  }

  @Test
  void currentAndLegacyDyeableSkinsShowHintWithoutChangingTheRealItem() throws Exception {
    var entries = registryEntries();
    var entry = skin(true);
    entries.add(entry);
    try {
      for (boolean legacy : List.of(false, true)) {
        var gui = gui(5, 4);
        var target = target();
        CustomData.update(
            DataComponents.CUSTOM_DATA,
            target,
            tag -> {
              tag.remove(NEW_NBT_KEY_CUSTOM_ITEM_ID);
              tag.putString(
                  legacy ? "itemSkinsID" : NEW_NBT_KEY_CUSTOM_ITEM_ID,
                  legacy ? "test_preview_recolor" : entry.id());
            });
        ItemSkinsGui.refreshSelectedItem(gui, target);
        assertEquals(
            List.of("", "servercosmetics.gui.recolor_hint"),
            gui.getGuiElement(5).getItemStack().get(DataComponents.LORE).lines().stream()
                .map(Component::getString)
                .toList());

        target.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Original lore"))));
        var before = target.copy();
        ItemSkinsGui.refreshSelectedItem(gui, target);
        ItemSkinsGui.refreshSelectedItem(gui, target);
        assertTrue(ItemStack.matches(before, target));
        var lore = gui.getGuiElement(5).getItemStack().get(DataComponents.LORE);
        assertNotNull(lore);
        assertEquals(
            List.of("Original lore", "", "servercosmetics.gui.recolor_hint"),
            lore.lines().stream().map(Component::getString).toList());
      }
    } finally {
      entries.remove(entry);
    }
  }

  @Test
  void pickerPreviewKeepsAppliedColorButNotForADifferentSkin() throws Exception {
    var entries = registryEntries();
    var entry = skin(true);
    entries.add(entry);
    try {
      var target = target();
      target.set(DataComponents.DYED_COLOR, new DyedItemColor(0x123456));
      for (String id : List.of(entry.id(), "test_preview_recolor")) {
        CustomData.update(
            DataComponents.CUSTOM_DATA,
            target,
            tag -> tag.putString(NEW_NBT_KEY_CUSTOM_ITEM_ID, id));

        var preview = ColorPickerComponent.itemSkinColorPreview(entry, target);

        assertEquals(0x123456, preview.get(DataComponents.DYED_COLOR).rgb());
        assertEquals(0xFFFFFF, entry.itemStack().get(DataComponents.DYED_COLOR).rgb());
        assertEquals("Target", target.get(DataComponents.CUSTOM_NAME).getString());
      }
      CustomData.update(
          DataComponents.CUSTOM_DATA,
          target,
          tag -> tag.putString(NEW_NBT_KEY_CUSTOM_ITEM_ID, "another_skin"));
      assertEquals(
          0xFFFFFF,
          ColorPickerComponent.itemSkinColorPreview(entry, target)
              .get(DataComponents.DYED_COLOR)
              .rgb());
    } finally {
      entries.remove(entry);
    }
  }

  @SuppressWarnings("unchecked")
  private static List<CustomItemEntry> registryEntries() throws Exception {
    var field = CustomItemRegistry.class.getDeclaredField("catalog");
    field.setAccessible(true);
    var catalog = field.get(null);
    var entries = catalog.getClass().getDeclaredField("entries");
    entries.setAccessible(true);
    return (List<CustomItemEntry>) entries.get(catalog);
  }

  private static CustomItemEntry skin(boolean dyeable) {
    var template = new ItemStack(Items.PAPER);
    template.set(DataComponents.DYED_COLOR, new DyedItemColor(0xFFFFFF));
    return new CustomItemEntry(
        "test_preview_recolor_minecraft:paper",
        "test.recolor",
        Component.literal("Skin"),
        () -> template,
        ItemType.ITEM_SKIN,
        "minecraft:paper",
        0,
        null,
        dyeable,
        null);
  }

  @Test
  void leftClickDeselectsWithoutMutatingTheLiveTarget() {
    for (var click : List.of(ClickType.MOUSE_LEFT, ClickType.MOUSE_LEFT_SHIFT)) {
      var gui = gui(5, 4);
      var target = target();
      var before = target.copy();
      ItemSkinsGui.refreshSelectedItem(gui, target);
      gui.getGuiElement(5).getGuiCallback().click(5, click, null, gui);
      assertTrue(ItemStack.matches(before, target));
      assertNull(gui.getGuiElement(5));
      assertNotNull(gui.getGuiElement(4));
    }
  }

  private static PagedItemDisplayGui gui(int itemSlot, int promptSlot) {
    var config = new ItemSkinsGuiConfig();
    config.menuType = MenuType.GENERIC_9x6;
    config.title = Component.literal("Preview");
    config.displaySlots = List.of();
    config.slots.itemSlot = itemSlot;
    config.buttons.selectItem.slotIndex = promptSlot;
    config.buttons.selectItem.name = "Select item";
    config.buttons.removeSkin.slotIndex = 8;
    config.buttons.selectItem.initialize("select", "test");
    config.buttons.removeSkin.initialize("remove", "test");
    config.commonButtons = config.buttons;
    return new PagedItemDisplayGui(null, config, List::of, (player, entry, gui) -> {});
  }

  private static ItemStack target() {
    var target = new ItemStack(Items.PAPER);
    target.set(DataComponents.CUSTOM_NAME, Component.literal("Target"));
    var data = new CompoundTag();
    data.putString(NEW_NBT_KEY_CUSTOM_ITEM_ID, "skin");
    target.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    return target;
  }
}
