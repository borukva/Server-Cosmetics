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
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.config.ItemSkinsGuiConfig;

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
    for (var click : List.of(ClickType.MOUSE_RIGHT, ClickType.MOUSE_RIGHT_SHIFT)) {
      var gui = gui(5, 4);
      var target = target();
      ItemSkinsGui.refreshSelectedItem(gui, target);
      gui.getGuiElement(5).getGuiCallback().click(5, click, null, gui);
      assertFalse(
          target.get(DataComponents.CUSTOM_DATA).copyTag().contains(NEW_NBT_KEY_CUSTOM_ITEM_ID));
      assertTrue(ItemStack.matches(target, gui.getGuiElement(5).getItemStack()));
      assertNull(gui.getGuiElement(4));
    }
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
