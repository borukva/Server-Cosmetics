package ua.zefir.servercosmetics.data;

import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class CustomItemEntry {
  private final String id;
  private final String permission;
  private final Component displayName;
  private final Supplier<ItemStack> itemStackFactory;
  private final ItemType type;
  private final String baseItemForModel;
  private final int sortingPriority;
  private final String sortGroup;
  private final boolean dyeable;
  private final CosmeticData cosmeticData;
  private ItemStack itemStack;

  public CustomItemEntry(
      String id,
      String permission,
      Component displayName,
      Supplier<ItemStack> itemStackFactory,
      ItemType type,
      String baseItemForModel,
      int sortingPriority,
      String sortGroup,
      boolean dyeable,
      CosmeticData cosmeticData) {
    this.id = id;
    this.permission = permission;
    this.displayName = displayName;
    this.itemStackFactory = itemStackFactory;
    this.type = type;
    this.baseItemForModel = baseItemForModel;
    this.sortingPriority = sortingPriority;
    this.sortGroup = sortGroup == null || sortGroup.isBlank() ? null : sortGroup.trim();
    this.dyeable = dyeable;
    this.cosmeticData = cosmeticData;
  }

  public String id() {
    return id;
  }

  public String permission() {
    return permission;
  }

  public Component displayName() {
    return displayName;
  }

  public synchronized ItemStack itemStack() {
    if (itemStack == null) {
      itemStack = itemStackFactory.get();
    }
    return itemStack;
  }

  public ItemType type() {
    return type;
  }

  public String baseItemForModel() {
    return baseItemForModel;
  }

  public int sortingPriority() {
    return sortingPriority;
  }

  public String sortGroup() {
    return sortGroup;
  }

  public boolean dyeable() {
    return dyeable;
  }

  public CosmeticData cosmeticData() {
    return cosmeticData;
  }
}
