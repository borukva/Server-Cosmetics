package ua.zefir.servercosmetics.gui;

import com.mojang.brigadier.context.CommandContext;
import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SimpleGui;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.config.ButtonConfig;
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
import ua.zefir.servercosmetics.gui.paperdoll.PresetIconRenderer;
import ua.zefir.servercosmetics.gui.paperdoll.PresetSlotHandler;
import ua.zefir.servercosmetics.util.GuiUtils;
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
    currentPage =
        GuiUtils.clampPage(currentPage, getFilteredItems().size(), config.gridSlots.size());
    state.setGuiCurrentPage(currentPage);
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
      boolean equipped = equippedStack != null && !equippedStack.isEmpty();
      boolean selected = selectedSlot != null && selectedSlot.key.equals(slotConfig.key);
      CustomItemEntry equippedEntry = getEquippedEntry(equippedStack);
      boolean recolorable = equippedEntry != null && equippedEntry.dyeable();
      appendEquipmentLore(equipped, selected, recolorable, config.messages, builder::addLoreLine);

      builder.setCallback(
          (_, clickType, _, _) -> handleEquipmentSlotClick(clickType, slotConfig, cosmetic));

      setSlot(slotIndex, builder);
    }
  }

  private static CustomItemEntry getEquippedEntry(ItemStack stack) {
    if (stack == null || stack.isEmpty()) {
      return null;
    }
    String id = DatabaseManager.getCosmeticIdFromStack(stack);
    return id == null ? null : CustomItemRegistry.getCosmetic(id);
  }

  public void reopenAfterColorSelection() {
    refreshRecentCosmetics();
    openAndPopulate();
  }

  private void handleEquipmentSlotClick(
      ClickType click, EquipmentSlot slotConfig, Cosmetic cosmetic) {
    if (!click.isRight) {
      selectSlot(slotConfig);
      populateGui();
      return;
    }
    ItemStack currentStack = cosmetic.getCosmeticItemStack();
    if (currentStack == null || currentStack.isEmpty()) return;
    if (click.shift) {
      CustomItemEntry entry = getEquippedEntry(currentStack);
      if (entry == null || !entry.dyeable()) return;
      ColorPickerComponent.openForEquipped(player, entry, currentStack, slotConfig.itemType, this);
      return;
    }
    new EquipCosmeticAction().execute(player, ItemStack.EMPTY, slotConfig.itemType);
    populateGui();
  }

  static void appendEquipmentLore(
      boolean equipped,
      boolean selected,
      boolean recolorable,
      CosmeticsGuiConfig.Messages messages,
      Consumer<Component> addLoreLine) {
    if (equipped || selected) {
      addLoreLine.accept(Component.empty());
    }
    if (equipped) {
      addLoreLine.accept(messages.unequipCosmeticLoreComponent);
      if (recolorable) {
        addLoreLine.accept(messages.recolorCosmeticLoreComponent);
      }
    }
    if (selected) {
      addLoreLine.accept(messages.selectedComponent);
    }
  }

  private void drawPresetSlots() {
    List<Integer> presetSlots = config.presetSlots;
    for (int i = 0; i < presetSlots.size(); i++) {
      int slotIndex = presetSlots.get(i);
      int presetIndex = i;
      String presetData = DatabaseManager.loadPreset(player, presetIndex);

      if (presetData != null && !presetData.isEmpty()) {
        ItemStack presetItem = PresetIconRenderer.getDisplayItem(presetIndex, true);
        presetItem.set(
            DataComponents.ITEM_NAME,
            Component.translatable("servercosmetics.gui.preset.name", presetIndex + 1)
                .withStyle(style -> style.withItalic(false)));
        GuiElementBuilder builder = new GuiElementBuilder(presetItem);
        PresetSlotHandler.appendPresetLore(builder, presetData, config.equipmentSlotList, config);
        builder.setCallback(
            (_, clickType, _, _) -> {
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
        ItemStack emptyPresetItem = PresetIconRenderer.getDisplayItem(presetIndex, false);
        emptyPresetItem.set(
            DataComponents.ITEM_NAME,
            Component.translatable("servercosmetics.gui.preset.name", presetIndex + 1)
                .withStyle(style -> style.withItalic(false)));
        GuiElementBuilder builder =
            new GuiElementBuilder(emptyPresetItem).addLoreLine(config.messages.presetSaveComponent);
        builder.setCallback(
            (_, clickType, _, _) -> {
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
        (_, _, _, _) -> {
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

  static Item availabilityFilterIcon(boolean unlockedOnly) {
    return unlockedOnly ? Items.ENDER_CHEST : Items.CHEST;
  }

  private void drawAvailableFilterButton() {
    int slotIndex = config.availableFilterButtonIndex;
    ItemStack item = new ItemStack(availabilityFilterIcon(availableOnly));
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
        (_, _, _, _) -> {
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
        .collect(Collectors.toList());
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
      default -> createDefaultSortComparator(CustomItemRegistry.getCosmeticsList());
    };
  }

  static Comparator<CustomItemEntry> createDefaultSortComparator(List<CustomItemEntry> catalog) {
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
        .thenComparing(
            entry ->
                entry.sortGroup() == null ? "item:" + entry.id() : "group:" + entry.sortGroup())
        .thenComparingInt(entry -> getSortSlotOrder(entry.type()))
        .thenComparingInt(entry -> Utils.getSortablePriority(entry.sortingPriority()))
        .thenComparing(CustomItemEntry::id);
  }

  private static int getSortSlotOrder(ItemType type) {
    return switch (type.equippedSlotType()) {
      case HAT -> 0;
      case CHESTPLATE -> 1;
      case LEGGINGS -> 2;
      case BOOTS -> 3;
      default -> 4;
    };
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

        boolean owned = Permissions.check(player, entry.permission(), PermissionLevel.OWNERS);
        element.addLoreLine(
            owned ? config.messages.unlockedComponent : config.messages.lockedComponent);

        if (!owned) {
          setSlot(slot, element);
          continue;
        }

        ItemType slotType =
            selectedSlot == null ? entry.type().equippedSlotType() : selectedSlot.itemType;
        if (entry.dyeable()) {
          OpenColorPickerAction colorPickerAction = new OpenColorPickerAction(slotType);
          element.setCallback(
              (_, _, _, _) -> {
                colorPickerAction.execute(player, entry, this);
                refreshRecentCosmetics();
                populateGui();
              });
        } else {
          EquipCosmeticAction equipAction = new EquipCosmeticAction();
          element.setCallback(
              (_, _, _, _) -> {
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

    drawNavigation(
        config,
        currentPage,
        totalPages,
        (slot, button) ->
            GuiUtils.setUpButton(
                this,
                button,
                () -> {
                  currentPage += slot == config.previousPageSlot ? -1 : 1;
                  state.setGuiCurrentPage(currentPage);
                  populateGui();
                },
                slot),
        this::clearSlot);
  }

  static void drawNavigation(
      CosmeticsGuiConfig config,
      int currentPage,
      int totalPages,
      BiConsumer<Integer, ButtonConfig> setButton,
      IntConsumer clearButton) {
    int previousSlot = config.previousPageSlot;
    int nextSlot = config.nextPageSlot;

    if (totalPages > 1 && currentPage > 0) {
      setButton.accept(previousSlot, config.buttons.previous);
    } else {
      clearButton.accept(previousSlot);
    }

    if (currentPage < totalPages - 1) {
      setButton.accept(nextSlot, config.buttons.next);
    } else {
      clearButton.accept(nextSlot);
    }
  }
}
