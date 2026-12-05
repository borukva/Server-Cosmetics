package ua.zefir.servercosmetics.gui.filters;

import java.util.List;
import java.util.function.Predicate;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.ItemType;

public record CosmeticTypeFilter(ItemType type, boolean dyeableOnly)
    implements Predicate<CustomItemEntry> {
  public static final CosmeticTypeFilter ALL = new CosmeticTypeFilter(null, false);

  public CosmeticTypeFilter {
    if (dyeableOnly) {
      type = null;
    }
  }

  @Override
  public boolean test(CustomItemEntry entry) {
    return (type == null || entry.type() == type) && (!dyeableOnly || entry.dyeable());
  }

  public static List<ItemType> typeOptions(ItemType slot, List<CustomItemEntry> catalog) {
    return switch (slot.equippedSlotType()) {
      case CHESTPLATE, LEGGINGS, BOOTS -> List.of();
      default ->
          slot.getMatchingTypes().stream()
              .filter(type -> catalog.stream().anyMatch(entry -> entry.type() == type))
              .toList();
    };
  }

  public CosmeticTypeFilter validated(List<ItemType> options, boolean hasDyeable) {
    if (dyeableOnly && !hasDyeable || type != null && !options.contains(type)) {
      return ALL;
    }
    return this;
  }

  public CosmeticTypeFilter next(List<ItemType> types, boolean hasDyeable) {
    if (dyeableOnly) {
      return ALL;
    }
    int nextIndex = type == null ? 0 : types.indexOf(type) + 1;
    if (nextIndex < types.size()) {
      return new CosmeticTypeFilter(types.get(nextIndex), false);
    }
    return hasDyeable ? new CosmeticTypeFilter(null, true) : ALL;
  }
}
