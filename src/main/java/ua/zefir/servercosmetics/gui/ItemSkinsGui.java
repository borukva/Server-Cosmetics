package ua.zefir.servercosmetics.gui;

import static ua.zefir.servercosmetics.config.ConfigManager.ITEM_SKINS_GUI_CONFIG;

import com.mojang.brigadier.context.CommandContext;
import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.SguiUtils;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.config.FilterButtonPair;
import ua.zefir.servercosmetics.data.CosmeticComponents;
import ua.zefir.servercosmetics.datafixer.NbtDataFixer;
import ua.zefir.servercosmetics.gui.actions.ApplySkinAction;
import ua.zefir.servercosmetics.gui.filters.PermissionFilter;
import ua.zefir.servercosmetics.gui.filters.SelectedItemFilter;
import ua.zefir.servercosmetics.gui.providers.ItemSkinProvider;
import ua.zefir.servercosmetics.util.GuiUtils;

public class ItemSkinsGui {
  public static int openItemSkinsGui(CommandContext<CommandSourceStack> ctx) {
    ServerPlayer player = ctx.getSource().getPlayer();
    if (player == null) {
      ctx.getSource()
          .sendSuccess(() -> Component.translatable("servercosmetics.message.player_only"), false);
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
            public boolean onAnyClick(
                int idx, ClickType ct, net.minecraft.world.inventory.ContainerInput input) {
              if (idx >= this.getVirtualSize()) {
                ItemStack newClicked = this.player.containerMenu.getSlot(idx).getItem();
                if (!newClicked.isEmpty()) {
                  SguiUtils.sendPlayerInventory(this.player);
                  var newProvider = new ItemSkinProvider();
                  var newAction = new ApplySkinAction(newClicked, itemSlot);

                  setupDynamicSlots(this, newClicked);
                  this.reinitialize(newProvider, newAction);
                }
              }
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

      gui.reinitialize(provider, action);

      gui.setLockPlayerInventory(true);
      gui.open();
    } catch (Exception e) {
      ctx.getSource()
          .sendFailure(
              Component.translatable("servercosmetics.message.item_skins_open_error"));
      ModInit.LOGGER.error(
          "Failed to open item skins GUI for player {}", player.getName().getString(), e);
    }
    return 0;
  }

  private static void setupDynamicSlots(PagedItemDisplayGui gui, ItemStack targetStack) {
    if (NbtDataFixer.migrateCosmeticComponent(targetStack)) {
      gui.getPlayer().getInventory().setChanged();
    }
    int itemSlot = ITEM_SKINS_GUI_CONFIG.slots.itemSlot;
    if (targetStack.getItem() == Items.AIR || targetStack.isEmpty()) {
      GuiUtils.setUpButton(gui, ITEM_SKINS_GUI_CONFIG.buttons.selectItem, () -> {});

      ((SelectedItemFilter) (gui.filterManager.getFilter("selected-item").filter()))
          .setSelectedItem(null);
      return;
    }

    gui.setSlot(
        itemSlot,
        new GuiElementBuilder(targetStack.copy())
            .setCallback(() -> setupDynamicSlots(gui, ItemStack.EMPTY)));

    ((SelectedItemFilter) (gui.filterManager.getFilter("selected-item").filter()))
        .setSelectedItem(targetStack.getItem());

    GuiUtils.setUpButton(
        gui,
        ITEM_SKINS_GUI_CONFIG.buttons.removeSkin,
        () -> {
          removeSkin(targetStack);

          gui.setSlot(itemSlot, targetStack.copy());
        });
  }

  static void removeSkin(ItemStack targetStack) {
    if (targetStack.isEmpty()) {
      return;
    }
    targetStack.remove(CosmeticComponents.COSMETIC);
    NbtDataFixer.removeLegacyCosmeticIds(targetStack);
  }
}
