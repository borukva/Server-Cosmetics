package ua.zefir.servercosmetics.gui;

import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SimpleGui;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import ua.zefir.servercosmetics.config.AbstractGuiConfig;
import ua.zefir.servercosmetics.config.ButtonConfig;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.gui.actions.OpenColorPickerAction;
import ua.zefir.servercosmetics.gui.core.CosmeticProvider;
import ua.zefir.servercosmetics.gui.core.ItemAction;
import ua.zefir.servercosmetics.gui.filters.FilterManager;
import ua.zefir.servercosmetics.util.GuiUtils;
import ua.zefir.servercosmetics.util.Utils;

public class PagedItemDisplayGui extends SimpleGui {

  private CosmeticProvider provider;
  private ItemAction defaultClickAction;
  public final AbstractGuiConfig guiConfig;
  private int currentPage = 0;
  public final FilterManager filterManager;

  public PagedItemDisplayGui(
      ServerPlayer player,
      AbstractGuiConfig config,
      CosmeticProvider provider,
      ItemAction defaultClickAction) {
    super(config.menuType, player, config.usesPlayerInventory);
    this.guiConfig = config;
    this.provider = provider;
    this.defaultClickAction = defaultClickAction;
    this.filterManager = new FilterManager(this);
    setTitle(config.title);
    populateGui();
  }

  public void reinitialize(CosmeticProvider newProvider, ItemAction newAction) {
    this.provider = newProvider;
    this.defaultClickAction = newAction;
    this.currentPage = 0;
    this.populateGui();
  }

  public void populateGui() {
    List<CustomItemEntry> allItems = provider.getItems();

    Predicate<CustomItemEntry> combinedFilter = filterManager.getCombinedPredicate();
    Set<String> duplicates = new HashSet<>();

    List<CustomItemEntry> filteredItems =
        allItems.stream()
            .filter(combinedFilter)
            .filter(
                entry -> {
                  if (entry.id().endsWith(entry.baseItemForModel())) {
                    return duplicates.add(entry.id().replace("_" + entry.baseItemForModel(), ""));
                  }
                  return duplicates.add(entry.id());
                })
            .sorted(Comparator.comparing(CustomItemEntry::id))
            .collect(Collectors.toList());

    currentPage =
        GuiUtils.clampPage(currentPage, filteredItems.size(), guiConfig.displaySlots.size());
    drawItems(filteredItems);
    setupNavigation(filteredItems.size());
    filterManager.drawFilterButtons();
  }

  private void drawItems(List<CustomItemEntry> itemsToDisplay) {
    List<Integer> displaySlots = guiConfig.displaySlots;
    int itemsPerPage = displaySlots.size();
    int startIndex = currentPage * itemsPerPage;

    itemsToDisplay.sort(
        Comparator.comparing(entry -> Utils.getSortablePriority(entry.sortingPriority())));

    for (int i = 0; i < itemsPerPage; i++) {
      int itemIndex = startIndex + i;
      int slot = displaySlots.get(i);

      if (itemIndex < itemsToDisplay.size()) {
        CustomItemEntry entry = itemsToDisplay.get(itemIndex);
        ItemStack displayStack = entry.itemStack().copy();

        GuiElementBuilder element = new GuiElementBuilder(displayStack);

        if (Permissions.check(player, entry.permission(), 4)) {
          element.addLoreLine(guiConfig.commonMessages.unlockedComponent);
          element.setCallback(
              () -> determineAction(entry, defaultClickAction).execute(player, entry, this));
        } else {
          element.addLoreLine(guiConfig.commonMessages.lockedComponent);
        }
        setSlot(slot, element);
      } else {
        clearSlot(slot);
      }
    }

    if (itemsToDisplay.isEmpty() && !displaySlots.isEmpty()) {
      GuiUtils.setUpButton(
          this, guiConfig.commonButtons.noCosmeticsAvailable, () -> {}, displaySlots.getFirst());
    }
  }

  static ItemAction determineAction(CustomItemEntry entry, ItemAction defaultClickAction) {
    if (entry.dyeable() && entry.type() != ItemType.ITEM_SKIN) {
      return new OpenColorPickerAction(entry.type());
    }
    return defaultClickAction;
  }

  private void setupNavigation(int totalFilteredItems) {
    drawNavigation(
        guiConfig,
        currentPage,
        totalFilteredItems,
        (slot, button) ->
            GuiUtils.setUpButton(
                this,
                button,
                () -> {
                  currentPage += slot == guiConfig.commonButtons.previous.slotIndex ? -1 : 1;
                  populateGui();
                },
                slot),
        this::clearSlot);
  }

  static void drawNavigation(
      AbstractGuiConfig config,
      int currentPage,
      int totalItems,
      BiConsumer<Integer, ButtonConfig> active,
      IntConsumer clear) {
    int size = config.displaySlots.size();
    int pages = size > 0 ? (totalItems + size - 1) / size : 0;
    if (pages > 1 && currentPage > 0) {
      active.accept(config.commonButtons.previous.slotIndex, config.commonButtons.previous);
    } else {
      clear.accept(config.commonButtons.previous.slotIndex);
    }
    if (currentPage < pages - 1) {
      active.accept(config.commonButtons.next.slotIndex, config.commonButtons.next);
    } else {
      clear.accept(config.commonButtons.next.slotIndex);
    }
  }

  public void onFilterStateChanged() {
    this.currentPage = 0;
    this.populateGui();
  }
}
