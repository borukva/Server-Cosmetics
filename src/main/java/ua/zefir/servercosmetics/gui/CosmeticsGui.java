package ua.zefir.servercosmetics.gui;

import com.mojang.brigadier.context.CommandContext;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SimpleGui;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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
import ua.zefir.servercosmetics.gui.paperdoll.EquipmentSlotRenderer;
import ua.zefir.servercosmetics.gui.paperdoll.PresetSlotHandler;
import ua.zefir.servercosmetics.util.Utils;

public class CosmeticsGui extends SimpleGui {

  public static int openGui(CommandContext<CommandSourceStack> ctx) {
    ServerPlayer player = ctx.getSource().getPlayer();
    if (player == null) {
      ctx.getSource()
          .sendSuccess(() -> Component.literal("This command can only be run by a player."), false);
      return 1;
    }

    try {
      CosmeticsGui gui =
          new CosmeticsGui(player, (CosmeticsGuiConfig) ConfigManager.COSMETICS_GUI_CONFIG);
      gui.openAndPopulate();
    } catch (Exception e) {
      ctx.getSource()
          .sendFailure(
              Component.literal(
                  "An error occurred opening the Cosmetics GUI. See console for details."));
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
  private ItemType typeFilter = null;
  private SortMode sortMode = SortMode.DEFAULT;
  private boolean availableOnly = true;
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
    drawRemoveButton();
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
    if (typeFilter == null) {
      return;
    }
    if (selectedSlot != null && !selectedSlot.itemType.getMatchingTypes().contains(typeFilter)) {
      typeFilter = null;
      state.setGuiTypeFilter(null);
    }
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
        displayStack = EquipmentSlotRenderer.getPlaceholderItem(type);
      }

      GuiElementBuilder builder = new GuiElementBuilder(displayStack);

      if (selectedSlot != null && selectedSlot.key.equals(slotConfig.key)) {
        builder.addLoreLine(config.messages.selectedComponent);
      }

      builder.setCallback(
          (clickIndex, clickType, actionType, gui) -> {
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
        presetItem.set(DataComponents.ITEM_NAME, Component.literal("Preset " + (presetIndex + 1)));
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
            DataComponents.ITEM_NAME, Component.literal("Preset " + (presetIndex + 1)));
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
    if (selectedSlot == null) {
      return;
    }
    int slotIndex = config.selectedSlotIndex;
    ItemStack indicatorStack = EquipmentSlotRenderer.getPlaceholderItem(selectedSlot.itemType);
    GuiElementBuilder builder =
        new GuiElementBuilder(indicatorStack)
            .setName(config.selectedSlotMessage(selectedSlot.displayName));
    builder.setCallback(
        (clickIndex, clickType, actionType, gui) -> {
          selectedSlot = null;
          state.setGuiSelectedSlotKey(null);
          currentPage = 0;
          state.setGuiCurrentPage(0);
          populateGui();
        });
    setSlot(slotIndex, builder);
  }

  private void drawRemoveButton() {
    if (selectedSlot == null) {
      return;
    }
    CosmeticHolder holder = (CosmeticHolder) player;
    ItemStack equipped = holder.getCosmeticFor(selectedSlot.itemType).getCosmeticItemStack();
    if (equipped == null || equipped.isEmpty()) {
      return;
    }
    int removeIndex = config.removeButtonIndex;
    ItemStack removeItem = new ItemStack(Items.BARRIER);
    GuiElementBuilder builder =
        new GuiElementBuilder(removeItem)
            .setName(config.messages.removeCosmeticComponent)
            .addLoreLine(config.removeCosmeticLoreMessage(selectedSlot.displayName));
    builder.setCallback(
        (clickIndex, clickType, actionType, gui) -> {
          new EquipCosmeticAction().execute(player, ItemStack.EMPTY, selectedSlot.itemType);
          populateGui();
        });
    setSlot(removeIndex, builder);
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
      return List.of();
    }
    return selectedSlot.itemType.getMatchingTypes().stream()
        .filter(t -> CustomItemRegistry.getCosmeticsList().stream().anyMatch(e -> e.type() == t))
        .toList();
  }

  private void drawTypeFilterButton() {
    if (selectedSlot == null) {
      return;
    }
    List<ItemType> options = getTypeFilterOptions();
    if (options.size() <= 1) {
      return;
    }
    int slotIndex = config.typeFilterButtonIndex;
    ItemStack item = new ItemStack(Items.HOPPER);
    Component name =
        typeFilter == null
            ? config.messages.typeFilterAllComponent
            : config.typeFilterSpecificMessage(config.typeDisplayName(typeFilter));
    GuiElementBuilder builder =
        new GuiElementBuilder(item)
            .setName(name)
            .addLoreLine(config.messages.typeFilterLoreComponent);
    builder.setCallback(
        (clickIndex, clickType, actionType, gui) -> {
          List<ItemType> currentOptions = getTypeFilterOptions();
          int currentIdx = typeFilter == null ? -1 : currentOptions.indexOf(typeFilter);
          int nextIdx = (currentIdx + 1) % (currentOptions.size() + 1);
          typeFilter = nextIdx == currentOptions.size() ? null : currentOptions.get(nextIdx);
          state.setGuiTypeFilter(typeFilter);
          currentPage = 0;
          state.setGuiCurrentPage(0);
          populateGui();
        });
    setSlot(slotIndex, builder);
  }

  private void drawAvailableFilterButton() {
    if (selectedSlot == null) {
      return;
    }
    int slotIndex = config.availableFilterButtonIndex;
    ItemStack item = new ItemStack(Items.EMERALD);
    Component name =
        availableOnly
            ? config.messages.availableOnlyEnabledComponent
            : config.messages.availableOnlyDisabledComponent;
    GuiElementBuilder builder = new GuiElementBuilder(item).setName(name);
    builder.setCallback(
        (clickIndex, clickType, actionType, gui) -> {
          availableOnly = !availableOnly;
          state.setGuiAvailableOnly(availableOnly);
          currentPage = 0;
          state.setGuiCurrentPage(0);
          populateGui();
        });
    setSlot(slotIndex, builder);
  }

  private void drawSortByButton() {
    if (selectedSlot == null || getFilteredItems().isEmpty()) {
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
    if (selectedSlot == null) {
      return List.of();
    }
    Set<ItemType> typeSet = Set.copyOf(selectedSlot.itemType.getMatchingTypes());
    return CustomItemRegistry.getCosmeticsList().stream()
        .filter(entry -> typeFilter == null || entry.type() == typeFilter)
        .filter(entry -> typeSet.contains(entry.type()))
        .filter(entry -> !availableOnly || Permissions.check(player, entry.permission(), 4))
        .sorted(getSortComparator())
        .collect(Collectors.toList());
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
          Comparator.comparing(
              (CustomItemEntry e) -> Utils.getSortablePriority(e.sortingPriority()));
    };
  }

  private void drawGridItems() {
    List<Integer> gridSlots = config.gridSlots;
    if (selectedSlot == null) {
      ItemStack promptItem = new ItemStack(Items.PAPER);
      promptItem.set(DataComponents.ITEM_NAME, config.messages.selectSlotPromptComponent);
      if (!gridSlots.isEmpty()) {
        setSlot(gridSlots.getFirst(), new GuiElementBuilder(promptItem));
      }
      return;
    }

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

        if (entry.dyeable()) {
          OpenColorPickerAction colorPickerAction =
              new OpenColorPickerAction(selectedSlot.itemType);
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
                equipAction.execute(player, entry, selectedSlot.itemType);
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
