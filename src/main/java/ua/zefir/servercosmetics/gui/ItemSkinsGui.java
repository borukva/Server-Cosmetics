package ua.zefir.servercosmetics.gui;

import static ua.zefir.servercosmetics.config.ConfigManager.ITEM_SKINS_GUI_CONFIG;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.ITEM_SKIN_DISABLED_KEY;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.NEW_NBT_KEY_CUSTOM_ITEM_ID;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.OLD_NBT_KEY_ITEM_SKIN_ID;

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
import net.minecraft.world.item.component.ItemLore;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.config.FilterButtonPair;
import ua.zefir.servercosmetics.config.ItemSkinsGuiConfig;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.datafixer.NbtDataFixer;
import ua.zefir.servercosmetics.gui.actions.ApplySkinAction;
import ua.zefir.servercosmetics.gui.filters.FilterManager;
import ua.zefir.servercosmetics.gui.filters.PermissionFilter;
import ua.zefir.servercosmetics.gui.filters.SelectedItemFilter;
import ua.zefir.servercosmetics.gui.providers.ItemSkinProvider;
import ua.zefir.servercosmetics.util.GuiUtils;
import ua.zefir.servercosmetics.util.Utils;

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
          .sendFailure(Component.translatable("servercosmetics.message.item_skins_open_error"));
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
    var preview = targetStack.copy();
    if (getRecolorableSkin(targetStack) != null) {
      preview.update(
          DataComponents.LORE,
          ItemLore.EMPTY,
          lore ->
              lore.withLineAdded(Component.empty())
                  .withLineAdded(Component.translatable("servercosmetics.gui.recolor_hint")));
    }
    gui.setSlot(
        itemSlot,
        new SimpleGuiElement(
            preview, (_, click, _, _) -> handleSelectedItemClick(gui, targetStack, click)));
  }

  static CustomItemEntry getRecolorableSkin(ItemStack target) {
    var data = target.get(DataComponents.CUSTOM_DATA);
    if (data == null) return null;
    String id = NbtDataFixer.getCosmeticItemId(data.copyTag());
    if (id == null) return null;
    var entry = Utils.getStackCosmetic(target, id);
    return entry != null && entry.type() == ItemType.ITEM_SKIN && entry.dyeable() ? entry : null;
  }

  private static void handleSelectedItemClick(
      PagedItemDisplayGui gui, ItemStack target, ClickType click) {
    if (!click.isRight) {
      setupDynamicSlots(gui, ItemStack.EMPTY);
      return;
    }
    if (click.shift) {
      var entry = getRecolorableSkin(target);
      if (entry != null) {
        ColorPickerComponent.openForItemSkin(gui.getPlayer(), entry, target, gui);
      }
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
    if (data == null) {
      return;
    }
    var tag = data.copyTag();
    boolean hasCurrentId = tag.contains(NEW_NBT_KEY_CUSTOM_ITEM_ID);
    if (!hasCurrentId && !tag.contains(OLD_NBT_KEY_ITEM_SKIN_ID)) {
      return;
    }
    var model = targetStack.get(DataComponents.ITEM_MODEL);
    if (model != null && model.getNamespace().equals(ModInit.MOD_ID)) {
      targetStack.set(
          DataComponents.ITEM_MODEL, targetStack.getPrototype().get(DataComponents.ITEM_MODEL));
    }
    tag.remove(NEW_NBT_KEY_CUSTOM_ITEM_ID);
    tag.remove(OLD_NBT_KEY_ITEM_SKIN_ID);
    tag.remove(ITEM_SKIN_DISABLED_KEY);
    targetStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
  }
}
