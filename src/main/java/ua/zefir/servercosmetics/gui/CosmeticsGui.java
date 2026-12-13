package ua.zefir.servercosmetics.gui;

import com.mojang.brigadier.context.CommandContext;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SimpleGui;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.config.ConfigManager;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig.EquipmentSlot;
import ua.zefir.servercosmetics.cosmetic.Cosmetic;
import ua.zefir.servercosmetics.cosmetic.CosmeticHolder;
import ua.zefir.servercosmetics.cosmetic.GuiStateHolder;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.CustomItemRegistry;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.data.SortMode;
import ua.zefir.servercosmetics.database.DatabaseManager;
import ua.zefir.servercosmetics.gui.actions.EquipCosmeticAction;
import ua.zefir.servercosmetics.gui.actions.OpenColorPickerAction;
import ua.zefir.servercosmetics.gui.filters.CosmeticTypeFilter;
import ua.zefir.servercosmetics.gui.paperdoll.EquipmentSlotRenderer;
import ua.zefir.servercosmetics.gui.paperdoll.PresetSlotHandler;
import ua.zefir.servercosmetics.util.Utils;

public class CosmeticsGui extends SimpleGui {

  public static int openGui(CommandContext<CommandSourceStack> ctx) {
    ServerPlayer player = ctx.getSource().getPlayer();
    if (player == null) {
      ctx.getSource()
          .sendSuccess(() -> Component.translatable("servercosmetics.message.player_only"), false);
      return 1;
    }

    try {
      CosmeticsGui gui = new CosmeticsGui(player, ConfigManager.COSMETICS_GUI_CONFIG);
      gui.openAndPopulate();
    } catch (Exception e) {
      ctx.getSource()
          .sendFailure(Component.translatable("servercosmetics.message.cosmetics_open_error"));
      ModInit.LOGGER.error(
          "Failed to open cosmetics GUI for player {}", player.getName().getString(), e);
    }
    return 0;
  }

  private final CosmeticsGuiConfig config;
  private final List<EquipmentSlot> visibleEquipmentSlots;
  private final GuiStateHolder state;
  private EquipmentSlot selectedSlot = null;
  private int currentPage = 0;
  private CosmeticTypeFilter typeFilter;
  private SortMode sortMode = SortMode.DEFAULT;
  private boolean availableOnly;
  private Map<String, Long> recentCosmetics = Map.of();

  public CosmeticsGui(ServerPlayer player, CosmeticsGuiConfig config) {
    super(MenuType.GENERIC_9x6, player, config.usesPlayerInventory);
    this.config = config;
    this.state = (GuiStateHolder) player;
    this.visibleEquipmentSlots =
        config.equipmentSlotList.stream().filter(slot -> slot.visible).toList();
    setTitle(config.title);
    loadState();
  }

  private void loadState() {
    String key = state.getGuiSelectedSlotKey();
    if (key != null) {
      this.selectedSlot =
          visibleEquipmentSlots.stream().filter(s -> s.key.equals(key)).findFirst().orElse(null);
    }
    this.currentPage = state.getGuiCurrentPage();
    this.sortMode = state.getGuiSortMode();
    this.typeFilter = state.getGuiTypeFilter();
    validateTypeFilter();
    this.availableOnly = state.isGuiAvailableOnly();
    refreshRecentCosmetics();
  }

  private void refreshRecentCosmetics() {
    this.recentCosmetics = DatabaseManager.getRecentCosmetics(player);
  }

  public void openAndPopulate() {
    populateGui();
    open();
  }

  public void populateGui() {
    clearSlots();
    drawEquipmentSlots();
    drawPresetSlots();
    drawSelectedSlotIndicator();
    drawUnequipAllButton();
    drawTypeFilterButton();
    drawAvailableFilterButton();
    drawSortByButton();
    drawGridItems();
    drawNavigation();
  }

  private void clearSlots() {
    for (int i = 0; i < getSize(); i++) {
      clearSlot(i);
    }
  }

  private void selectSlot(EquipmentSlot slotConfig) {
    if (selectedSlot != null && selectedSlot.key.equals(slotConfig.key)) {
      selectedSlot = null;
    } else {
      selectedSlot = slotConfig;
      validateTypeFilter();
    }
    state.setGuiSelectedSlotKey(selectedSlot == null ? null : selectedSlot.key);
    currentPage = 0;
    state.setGuiCurrentPage(0);
  }

  private void validateTypeFilter() {
    if (typeFilter.equals(CosmeticTypeFilter.ALL)) {
      return;
    }
    List<ItemType> options = typeFilter.type() == null ? List.of() : getTypeFilterOptions();
    boolean hasDyeable = typeFilter.dyeableOnly() && hasDyeableItems();
    typeFilter = typeFilter.validated(options, hasDyeable);
    state.setGuiTypeFilter(typeFilter);
  }

  private void drawEquipmentSlots() {
    CosmeticHolder holder = (CosmeticHolder) player;
    for (EquipmentSlot slotConfig : visibleEquipmentSlots) {
      int slotIndex = slotConfig.slotIndex;
      ItemType type = slotConfig.itemType;
      Cosmetic cosmetic = holder.getCosmeticFor(type);
      ItemStack equippedStack = cosmetic.getCosmeticItemStack();

      ItemStack displayStack;
      if (equippedStack != null && !equippedStack.isEmpty()) {
        displayStack = equippedStack.copy();
      } else {
        displayStack = EquipmentSlotRenderer.getPlaceholderItem(slotConfig);
      }

      GuiElementBuilder builder = new GuiElementBuilder(displayStack);

      if (equippedStack != null && !equippedStack.isEmpty()) {
        builder.addLoreLine(config.messages.unequipCosmeticLoreComponent);
      }

      if (selectedSlot != null && selectedSlot.key.equals(slotConfig.key)) {
        builder.addLoreLine(config.messages.selectedComponent);
      }

      builder.setCallback(
          (clickIndex, clickType, actionType, gui) -> {
            if (clickType.isRight) {
              ItemStack currentStack = cosmetic.getCosmeticItemStack();
              if (currentStack == null || currentStack.isEmpty()) {
                return;
              }
              new EquipCosmeticAction().execute(player, ItemStack.EMPTY, type);
              populateGui();
              return;
            }
            selectSlot(slotConfig);
            populateGui();
          });

      setSlot(slotIndex, builder);
    }
  }

  private void drawPresetSlots() {
    List<Integer> presetSlots = config.presetSlots;
    for (int i = 0; i < presetSlots.size(); i++) {
      int slotIndex = presetSlots.get(i);
      int presetIndex = i;
      String presetData = DatabaseManager.loadPreset(player, presetIndex);

      if (presetData != null && !presetData.isEmpty()) {
        ItemStack presetItem = PresetSlotHandler.getPresetDisplayItem(presetData);
        presetItem.set(DataComponents.ITEM_NAME, Component.translatable("servercosmetics.gui.preset.name", presetIndex + 1));
        GuiElementBuilder builder =
            new GuiElementBuilder(presetItem)
                .addLoreLine(config.messages.presetLoadComponent)
                .addLoreLine(config.messages.presetResetComponent)
                .addLoreLine(config.messages.presetOverwriteComponent);
        PresetSlotHandler.appendPresetLore(builder, presetData, config.equipmentSlotList, config);
        builder.setCallback(
            (clickIndex, clickType, actionType, gui) -> {
              if (clickType.shift && clickType.isLeft) {
                DatabaseManager.deletePreset(player, presetIndex);
                populateGui();
              } else if (clickType.isRight) {
                PresetSlotHandler.savePreset(player, presetIndex, config.equipmentSlotList);
                populateGui();
              } else {
                PresetSlotHandler.loadPreset(player, presetIndex, config.equipmentSlotList);
                refreshRecentCosmetics();
                populateGui();
              }
            });
        setSlot(slotIndex, builder);
      } else {
        ItemStack emptyPresetItem = new ItemStack(Items.PAPER);
        emptyPresetItem.set(
            DataComponents.ITEM_NAME, Component.translatable("servercosmetics.gui.preset.name", presetIndex + 1));
        GuiElementBuilder builder =
            new GuiElementBuilder(emptyPresetItem).addLoreLine(config.messages.presetSaveComponent);
        builder.setCallback(
            (clickIndex, clickType, actionType, gui) -> {
              if (clickType.isRight) {
                PresetSlotHandler.savePreset(player, presetIndex, config.equipmentSlotList);
                populateGui();
              }
            });
        setSlot(slotIndex, builder);
      }
    }
  }

  private void drawSelectedSlotIndicator() {
    int slotIndex = config.selectedSlotIndex;
    if (selectedSlot == null) {
      setSlot(
          slotIndex,
          new GuiElementBuilder(Items.BOOK)
              .setName(config.selectedSlotMessage(null))
              .addLoreLine(config.messages.selectSlotPromptComponent));
      return;
    }
    ItemStack indicatorStack = EquipmentSlotRenderer.getPlaceholderItem(selectedSlot);
    GuiElementBuilder builder =
        new GuiElementBuilder(indicatorStack)
            .setName(config.selectedSlotMessage(selectedSlot.displayNameComponent));
    builder.setCallback(
        (_, _, _, _) -> {
          selectedSlot = null;
          state.setGuiSelectedSlotKey(null);
          currentPage = 0;
          state.setGuiCurrentPage(0);
          populateGui();
        });
    setSlot(slotIndex, builder);
  }

  private boolean hasAnyCosmeticEquipped() {
    CosmeticHolder holder = (CosmeticHolder) player;
    for (EquipmentSlot slot : config.equipmentSlotList) {
      ItemStack equipped = holder.getCosmeticFor(slot.itemType).getCosmeticItemStack();
      if (equipped != null && !equipped.isEmpty()) {
        return true;
      }
    }
    return false;
  }

  private void drawUnequipAllButton() {
    if (!hasAnyCosmeticEquipped()) {
      return;
    }
    int slotIndex = config.unequipAllButtonIndex;
    ItemStack clearItem = new ItemStack(Items.TNT);
    GuiElementBuilder builder =
        new GuiElementBuilder(clearItem)
            .setName(config.messages.unequipAllComponent)
            .addLoreLine(config.messages.unequipAllLoreComponent);
    builder.setCallback(
        (clickIndex, clickType, actionType, gui) -> {
          for (EquipmentSlot slot : config.equipmentSlotList) {
            new EquipCosmeticAction().execute(player, ItemStack.EMPTY, slot.itemType);
          }
          populateGui();
        });
    setSlot(slotIndex, builder);
  }

  private List<ItemType> getTypeFilterOptions() {
    if (selectedSlot == null) {
      return CustomItemRegistry.getCosmeticsList().stream()
          .map(CustomItemEntry::type)
          .filter(type -> type != ItemType.ITEM_SKIN)
          .distinct()
          .toList();
    }
    return CosmeticTypeFilter.typeOptions(
        selectedSlot.itemType, CustomItemRegistry.getCosmeticsList());
  }

  private void drawTypeFilterButton() {
    List<ItemType> options = getTypeFilterOptions();
    if (selectedSlot != null && options.size() <= 1 && !hasDyeableItems()) {
      return;
    }
    int slotIndex = config.typeFilterButtonIndex;
    ItemStack item = new ItemStack(Items.HOPPER);
    Component name =
        typeFilter.dyeableOnly()
            ? config.messages.typeFilterDyeableComponent
            : typeFilter.type() == null
                ? config.messages.typeFilterAllComponent
                : config.typeFilterSpecificMessage(config.typeDisplayComponent(typeFilter.type()));
    GuiElementBuilder builder =
        new GuiElementBuilder(item)
            .setName(name)
            .addLoreLine(config.messages.typeFilterLoreComponent);
    builder.setCallback(
        (_, _, _, _) -> {
          typeFilter = typeFilter.next(getTypeFilterOptions(), hasDyeableItems());
          state.setGuiTypeFilter(typeFilter);
          currentPage = 0;
          state.setGuiCurrentPage(0);
          populateGui();
        });
    setSlot(slotIndex, builder);
  }

  private void drawAvailableFilterButton() {
    int slotIndex = config.availableFilterButtonIndex;
    ItemStack item = new ItemStack(availableOnly ? Items.ENDER_CHEST : Items.CHEST);
    Component name =
        availableOnly
            ? config.messages.availableOnlyEnabledComponent
            : config.messages.availableOnlyDisabledComponent;
    GuiElementBuilder builder = new GuiElementBuilder(item).setName(name);
    builder.setCallback(
        (_, _, _, _) -> {
          availableOnly = !availableOnly;
          state.setGuiAvailableOnly(availableOnly);
          currentPage = 0;
          state.setGuiCurrentPage(0);
          populateGui();
        });
    setSlot(slotIndex, builder);
  }

  private void drawSortByButton() {
    if (getFilteredItems().isEmpty()) {
      return;
    }
    int slotIndex = config.sortByButtonIndex;
    ItemStack item = new ItemStack(Items.NETHER_STAR);
    Component name =
        switch (sortMode) {
          case DEFAULT -> config.messages.sortByDefaultComponent;
          case NAME -> config.messages.sortByNameComponent;
          case RECENT -> config.messages.sortByRecentComponent;
        };
    GuiElementBuilder builder = new GuiElementBuilder(item).setName(name);
    builder.setCallback(
        (clickIndex, clickType, actionType, gui) -> {
          sortMode = sortMode.next();
          state.setGuiSortMode(sortMode);
          populateGui();
        });
    setSlot(slotIndex, builder);
  }

  private List<CustomItemEntry> getFilteredItems() {
    Set<ItemType> typeSet =
        selectedSlot == null ? Set.of() : Set.copyOf(selectedSlot.itemType.getMatchingTypes());
    return CustomItemRegistry.getCosmeticsList().stream()
        .filter(typeFilter)
        .filter(
            entry ->
                selectedSlot == null
                    ? entry.type() != ItemType.ITEM_SKIN
                    : typeSet.contains(entry.type()))
        .filter(
            entry ->
                !availableOnly
                    || Permissions.check(player, entry.permission(), PermissionLevel.OWNERS))
        .sorted(getSortComparator())
        .toList();
  }

  private boolean hasDyeableItems() {
    if (selectedSlot == null) {
      return CustomItemRegistry.getCosmeticsList().stream()
          .anyMatch(entry -> entry.type() != ItemType.ITEM_SKIN && entry.dyeable());
    }
    List<ItemType> matchingTypes = selectedSlot.itemType.getMatchingTypes();
    return CustomItemRegistry.getCosmeticsList().stream()
        .anyMatch(entry -> matchingTypes.contains(entry.type()) && entry.dyeable());
  }

  private Comparator<CustomItemEntry> getSortComparator() {
    return switch (sortMode) {
      case NAME ->
          Comparator.comparing((CustomItemEntry e) -> e.displayName().getString())
              .thenComparing(e -> Utils.getSortablePriority(e.sortingPriority()));
      case RECENT ->
          Comparator.comparingLong((CustomItemEntry e) -> recentCosmetics.getOrDefault(e.id(), 0L))
              .reversed()
              .thenComparing(e -> Utils.getSortablePriority(e.sortingPriority()));
      default ->
          createDefaultSortComparator(CustomItemRegistry.getCosmeticsList(), config.sortSlotOrder);
    };
  }

  static Comparator<CustomItemEntry> createDefaultSortComparator(
      List<CustomItemEntry> catalog, List<ItemType> slotOrder) {
    Map<String, Integer> groupPriorities = new HashMap<>();
    for (CustomItemEntry entry : catalog) {
      if (entry.sortGroup() == null || entry.type() == ItemType.ITEM_SKIN) {
        continue;
      }
      groupPriorities.merge(
          entry.sortGroup(), Utils.getSortablePriority(entry.sortingPriority()), Math::min);
    }

    return Comparator.comparingInt(
            (CustomItemEntry entry) ->
                groupPriorities.getOrDefault(
                    entry.sortGroup(), Utils.getSortablePriority(entry.sortingPriority())))
        .thenComparing(CustomItemEntry::sortGroup, Comparator.nullsLast(Comparator.naturalOrder()))
        .thenComparing(entry -> entry.sortGroup() == null ? entry.id() : "")
        .thenComparingInt(entry -> getSortSlotOrder(entry.type(), slotOrder))
        .thenComparingInt(entry -> Utils.getSortablePriority(entry.sortingPriority()))
        .thenComparing(CustomItemEntry::id);
  }

  private static int getSortSlotOrder(ItemType type, List<ItemType> slotOrder) {
    int index = slotOrder.indexOf(type.equippedSlotType());
    return index < 0 ? Integer.MAX_VALUE : index;
  }

  private void drawGridItems() {
    List<Integer> gridSlots = config.gridSlots;
    List<CustomItemEntry> filteredItems = getFilteredItems();
    int itemsPerPage = gridSlots.size();
    int startIndex = currentPage * itemsPerPage;

    for (int i = 0; i < itemsPerPage; i++) {
      int itemIndex = startIndex + i;
      int slot = gridSlots.get(i);

      if (itemIndex < filteredItems.size()) {
        CustomItemEntry entry = filteredItems.get(itemIndex);
        ItemStack displayStack = entry.itemStack().copy();
        GuiElementBuilder element = new GuiElementBuilder(displayStack);

        boolean owned = Permissions.check(player, entry.permission(), 4);
        element.addLoreLine(
            owned ? config.messages.unlockedComponent : config.messages.lockedComponent);

        if (!owned) {
          setSlot(slot, element);
          continue;
        }

        ItemType slotType =
            selectedSlot == null ? entry.type().equippedSlotType() : selectedSlot.itemType;
        if (entry.dyeable()) {
          OpenColorPickerAction colorPickerAction =
              new OpenColorPickerAction(slotType);
          element.setCallback(
              (clickIndex, clickType, actionType, gui) -> {
                colorPickerAction.execute(player, entry, this);
                refreshRecentCosmetics();
                populateGui();
              });
        } else {
          EquipCosmeticAction equipAction = new EquipCosmeticAction();
          element.setCallback(
              (clickIndex, clickType, actionType, gui) -> {
                equipAction.execute(player, entry, slotType);
                refreshRecentCosmetics();
                populateGui();
              });
        }
        setSlot(slot, element);
      } else {
        clearSlot(slot);
      }
    }
  }

  private void drawNavigation() {
    List<Integer> gridSlots = config.gridSlots;
    int itemsPerPage = gridSlots.size();
    List<CustomItemEntry> filteredItems = getFilteredItems();
    int totalPages =
        itemsPerPage > 0 ? (filteredItems.size() + itemsPerPage - 1) / itemsPerPage : 1;

    int previousSlot = config.previousPageSlot;
    int nextSlot = config.nextPageSlot;

    if (currentPage > 0) {
      ItemStack prevItem = new ItemStack(Items.PAPER);
      GuiElementBuilder prevBuilder =
          new GuiElementBuilder(prevItem).setName(config.messages.previousPageComponent);
      prevBuilder.setCallback(
          (clickIndex, clickType, actionType, gui) -> {
            currentPage--;
            state.setGuiCurrentPage(currentPage);
            populateGui();
          });
      setSlot(previousSlot, prevBuilder);
    } else {
      setSlot(previousSlot, new GuiElementBuilder(ItemStack.EMPTY));
    }

    if (currentPage < totalPages - 1) {
      ItemStack nextItem = new ItemStack(Items.PAPER);
      GuiElementBuilder nextBuilder =
          new GuiElementBuilder(nextItem).setName(config.messages.nextPageComponent);
      nextBuilder.setCallback(
          (clickIndex, clickType, actionType, gui) -> {
            currentPage++;
            state.setGuiCurrentPage(currentPage);
            populateGui();
          });
      setSlot(nextSlot, nextBuilder);
    } else {
      setSlot(nextSlot, new GuiElementBuilder(ItemStack.EMPTY));
    }
  }
}
