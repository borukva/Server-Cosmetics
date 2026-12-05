package ua.zefir.servercosmetics.gui;

import static ua.zefir.servercosmetics.config.ConfigManager.ITEM_SKINS_GUI_CONFIG;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.NEW_NBT_KEY_CUSTOM_ITEM_ID;

import com.mojang.brigadier.context.CommandContext;
import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.SguiUtils;
import eu.pb4.sgui.api.elements.SimpleGuiElement;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.config.FilterButtonPair;
import ua.zefir.servercosmetics.config.ItemSkinsGuiConfig;
import ua.zefir.servercosmetics.gui.actions.ApplySkinAction;
import ua.zefir.servercosmetics.gui.filters.FilterManager;
import ua.zefir.servercosmetics.gui.filters.PermissionFilter;
import ua.zefir.servercosmetics.gui.filters.SelectedItemFilter;
import ua.zefir.servercosmetics.gui.providers.ItemSkinProvider;
import ua.zefir.servercosmetics.util.GuiUtils;

public class ItemSkinsGui {
  public static int openItemSkinsGui(CommandContext<CommandSourceStack> ctx) {
    ServerPlayer player = ctx.getSource().getPlayer();
    if (player == null) {
      ctx.getSource()
          .sendSuccess(() -> Component.literal("This command can only be run by a player."), false);
      return 1;
    }

    try {
      ItemStack handStack = player.getMainHandItem();
      var config = ITEM_SKINS_GUI_CONFIG;
      int itemSlot = config.slots.itemSlot;
      var provider = new ItemSkinProvider();
      var action = new ApplySkinAction(handStack, itemSlot);
      PagedItemDisplayGui gui =
          new PagedItemDisplayGui(player, config, provider, action) {
            @Override
            public boolean onAnyClick(int idx, ClickType ct, ContainerInput input) {
              if (idx < this.getVirtualSize()) return super.onAnyClick(idx, ct, input);
              ItemStack newClicked = this.player.containerMenu.getSlot(idx).getItem();
              if (newClicked.isEmpty()) return super.onAnyClick(idx, ct, input);
              SguiUtils.sendPlayerInventory(this.player);
              setupDynamicSlots(this, newClicked);
              return super.onAnyClick(idx, ct, input);
            }
          };
      gui.filterManager.addFilter(
          "permission",
          new PermissionFilter(player),
          new FilterButtonPair(
              config.buttons.filter.showOwnedSkinsEnabled,
              config.buttons.filter.showOwnedSkinsDisabled),
          false);
      gui.filterManager.addFilter("selected-item", new SelectedItemFilter(), null, true, true);

      setupDynamicSlots(gui, handStack);

      gui.setLockPlayerInventory(true);
      gui.open();
    } catch (Exception e) {
      ctx.getSource()
          .sendFailure(
              Component.literal(
                  "An error occurred opening the Item Skins GUI. See console for details."));
      ModInit.LOGGER.error(
          "Failed to open item skins GUI for player {}", player.getName().getString(), e);
    }
    return 0;
  }

  private static void setupDynamicSlots(PagedItemDisplayGui gui, ItemStack targetStack) {
    int itemSlot = ((ItemSkinsGuiConfig) gui.guiConfig).slots.itemSlot;
    refreshSelectedItem(gui, targetStack);
    updateSelectedItemFilter(gui.filterManager, targetStack);
    gui.reinitialize(new ItemSkinProvider(), new ApplySkinAction(targetStack, itemSlot));
  }

  static void updateSelectedItemFilter(FilterManager filters, ItemStack targetStack) {
    var registration = filters.getFilter("selected-item");
    if (registration == null) return;
    ((SelectedItemFilter) registration.filter())
        .setSelectedItem(targetStack.isEmpty() ? null : targetStack.getItem());
  }

  public static void refreshSelectedItem(PagedItemDisplayGui gui, ItemStack targetStack) {
    var config = (ItemSkinsGuiConfig) gui.guiConfig;
    setupRemoveSkinButton(gui, targetStack);
    int itemSlot = config.slots.itemSlot;
    int promptSlot = config.buttons.selectItem.slotIndex;
    if (itemSlot != promptSlot) {
      gui.clearSlot(targetStack.isEmpty() ? itemSlot : promptSlot);
    }
    if (targetStack.isEmpty()) {
      GuiUtils.setUpButton(gui, config.buttons.selectItem, () -> {}, promptSlot);
      return;
    }
    var preview =
        new SimpleGuiElement(
            targetStack.copy(),
            (_, click, _, _) -> handleSelectedItemClick(gui, targetStack, click));
    gui.setSlot(itemSlot, preview);
  }

  private static void handleSelectedItemClick(
      PagedItemDisplayGui gui, ItemStack target, ClickType click) {
    if (!click.isRight) {
      setupDynamicSlots(gui, ItemStack.EMPTY);
      return;
    }
    removeSkin(target);
    refreshSelectedItem(gui, target);
  }

  private static void setupRemoveSkinButton(PagedItemDisplayGui gui, ItemStack targetStack) {
    var config = (ItemSkinsGuiConfig) gui.guiConfig;
    if (targetStack.isEmpty()) {
      gui.clearSlot(config.buttons.removeSkin.slotIndex);
      return;
    }
    GuiUtils.setUpButton(
        gui,
        config.buttons.removeSkin,
        () -> {
          removeSkin(targetStack);
          refreshSelectedItem(gui, targetStack);
        });
  }

  static void removeSkin(ItemStack targetStack) {
    if (targetStack.isEmpty()) {
      return;
    }
    var data = targetStack.get(DataComponents.CUSTOM_DATA);
    if (data == null || !data.copyTag().contains(NEW_NBT_KEY_CUSTOM_ITEM_ID)) {
      return;
    }
    targetStack.update(
        DataComponents.CUSTOM_DATA,
        CustomData.EMPTY,
        comp -> comp.update(nbt -> nbt.remove(NEW_NBT_KEY_CUSTOM_ITEM_ID)));
  }
}
