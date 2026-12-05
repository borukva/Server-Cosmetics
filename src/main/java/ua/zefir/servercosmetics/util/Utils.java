package ua.zefir.servercosmetics.util;

import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.ITEM_SKIN_DISABLED_KEY;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.NEW_NBT_KEY_CUSTOM_ITEM_ID;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.OLD_NBT_KEY_ITEM_SKIN_ID;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.CustomItemRegistry;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.datafixer.NbtDataFixer;
import ua.zefir.servercosmetics.gui.ColorPickerComponent;
import ua.zefir.servercosmetics.gui.actions.EquipCosmeticAction;

public class Utils {
  public static Component formatDisplayName(String st) {
    return formatDisplayName(st, Map.of());
  }

  public static Component formatDisplayName(String st, Map<String, Component> values) {
    StringBuilder sb = new StringBuilder(st.length());
    // fixing unicodes
    for (int i = 0; i < st.length(); i++) {
      char ch = st.charAt(i);
      if (ch == '\\' && i < st.length() - 1) {
        char nextChar = st.charAt(i + 1);
        if (nextChar == 'u') {
          String hex = st.substring(i + 2, i + 6);
          ch = (char) Integer.parseInt(hex, 16);
          i += 5;
        }
      }
      sb.append(ch);
    }
    String sf = sb.toString();

    return Component.empty()
        .withStyle(style -> style.withItalic(false))
        .append(TextParser.format(sf, values));
  }

  public static int wearCosmeticById(CommandContext<CommandSourceStack> context) {
    final ServerPlayer player;
    try {
      player = EntityArgument.getPlayer(context, "player");
    } catch (CommandSyntaxException e) {
      context.getSource().sendFailure(Component.literal("Invalid player specified."));
      return 1;
    }

    String id = StringArgumentType.getString(context, "cosmeticId");
    if (id == null || id.isEmpty()) {
      context.getSource().sendFailure(Component.literal("Invalid cosmetic ID."));
      return 1;
    }

    CustomItemEntry entry = CustomItemRegistry.getCosmetic(id);

    if (entry == null) {
      context
          .getSource()
          .sendSuccess(() -> Component.literal("Cosmetic not found with ID: " + id), false);
      return 1;
    }

    if (!Permissions.check(player, entry.permission(), PermissionLevel.OWNERS)) {
      context
          .getSource()
          .sendSuccess(
              () ->
                  Component.literal(
                      "Selected player does not have permission to use this cosmetic."),
              false);
      return 1;
    }

    ItemStack cosmeticItem = entry.itemStack();
    if (cosmeticItem == null || cosmeticItem.isEmpty()) {
      context
          .getSource()
          .sendFailure(Component.literal("Cosmetic item definition is empty or invalid."));
      return 1;
    }

    boolean isColorable = isColorableBaseItem(entry.baseItemForModel());

    if (isColorable) {
      ItemStack itemForColorPicker = cosmeticItem.copy();
      itemForColorPicker.remove(DataComponents.DYED_COLOR);

      new ColorPickerComponent(
              player,
              itemForColorPicker,
              (coloredStack) -> {
                new EquipCosmeticAction().execute(player, entry, coloredStack, entry.type());
                context
                    .getSource()
                    .sendSuccess(() -> equippedCosmeticMessage(entry.displayName(), true), false);
              })
          .open();

    } else {
      new EquipCosmeticAction().execute(player, entry.itemStack(), entry.type());
      context
          .getSource()
          .sendSuccess(() -> equippedCosmeticMessage(entry.displayName(), false), false);
    }
    return 0;
  }

  static Component equippedCosmeticMessage(Component name, boolean colored) {
    return Component.translatable(
        "servercosmetics.message.equipped" + (colored ? "_colored" : ""), name);
  }

  static boolean isColorableBaseItem(String baseItemForModel) {
    Identifier itemId = Identifier.tryParse(baseItemForModel);
    return itemId != null && BuiltInRegistries.ITEM.getValue(itemId) == Items.LEATHER_HORSE_ARMOR;
  }

  public static ItemType getRealEquipedItemType(ItemType type) {
    return type.equippedSlotType();
  }

  public static ItemStack getTiltedItemStack(ItemStack original, Identifier modelPath) {
    ItemStack itemStack = original.copy();
    itemStack.set(DataComponents.ITEM_MODEL, modelPath);
    return itemStack;
  }

  public static List<Path> listFiles(Path dir) {
    if (!Files.isDirectory(dir)) {
      ModInit.LOGGER.warn("Attempted to list files in a non-directory: {}", dir);
      return Collections.emptyList();
    }
    try (Stream<Path> walk = Files.walk(dir)) {
      return walk.filter(Files::isRegularFile).collect(Collectors.toList());
    } catch (IOException e) {
      ModInit.LOGGER.error("Failed to list files in directory: {}", dir, e);
      return Collections.emptyList();
    }
  }

  public static ItemType getItemTypeForSlot(int slot) {
    return ItemType.fromInventoryMenuSlot(slot);
  }

  public static int getSortablePriority(int actualPriority) {
    return actualPriority == 0 ? Integer.MAX_VALUE : actualPriority;
  }

  public static void updateInventoryItemSkins(ServerPlayer player) {
    var inventory = player.getInventory();
    Map<String, Boolean> disabledByPermission = null;
    boolean changed = false;

    for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
      ItemStack stack = inventory.getItem(slot);
      CustomData data = stack.get(DataComponents.CUSTOM_DATA);
      if (data == null) {
        continue;
      }

      CompoundTag tag = data.copyTag();
      String cosmeticId = NbtDataFixer.getCosmeticItemId(tag);
      if (cosmeticId == null) {
        continue;
      }

      CustomItemEntry skin = getStackCosmetic(stack, cosmeticId);
      if (skin == null || skin.type() != ItemType.ITEM_SKIN) {
        continue;
      }

      if (disabledByPermission == null) {
        disabledByPermission = new HashMap<>();
      }
      boolean disabled =
          disabledByPermission.computeIfAbsent(
              skin.permission(),
              permission -> !Permissions.check(player, permission, PermissionLevel.OWNERS));
      if (disabled == tag.getBooleanOr(ITEM_SKIN_DISABLED_KEY, false)) {
        continue;
      }

      if (disabled) {
        tag.putBoolean(ITEM_SKIN_DISABLED_KEY, true);
      } else {
        tag.remove(ITEM_SKIN_DISABLED_KEY);
      }
      stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
      changed = true;
    }

    if (changed) {
      inventory.setChanged();
    }
  }

  public static ItemStack filterItemStack(ItemStack originalStack) {
    CustomData data = originalStack.get(DataComponents.CUSTOM_DATA);
    if (data == null) {
      return originalStack;
    }

    CompoundTag tag = data.copyTag();
    String cosmeticId = NbtDataFixer.getCosmeticItemId(tag);
    if (cosmeticId == null) {
      return originalStack;
    }

    ItemStack stack = originalStack.copy();
    CustomItemEntry cosmetic = getStackCosmetic(stack, cosmeticId);
    if (cosmetic == null) {
      tag.remove(NEW_NBT_KEY_CUSTOM_ITEM_ID);
      tag.remove(OLD_NBT_KEY_ITEM_SKIN_ID);
      stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
      return stack;
    }

    ItemStack template = cosmetic.itemStack();
    if (cosmetic.type() == ItemType.ITEM_SKIN && tag.getBooleanOr(ITEM_SKIN_DISABLED_KEY, false)) {
      resetMatchingItemModel(stack, template);
      var skinEquipment = template.get(DataComponents.EQUIPPABLE);
      if (skinEquipment != null && skinEquipment.equals(stack.get(DataComponents.EQUIPPABLE))) {
        stack.set(DataComponents.EQUIPPABLE, stack.getPrototype().get(DataComponents.EQUIPPABLE));
      }
      return stack;
    }

    if (NbtDataFixer.migrateLegacyId(tag)) {
      stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }
    stack.set(DataComponents.ITEM_MODEL, template.get(DataComponents.ITEM_MODEL));
    stack.set(DataComponents.EQUIPPABLE, template.get(DataComponents.EQUIPPABLE));
    return stack;
  }

  public static void resetLegacyItemSkinModel(ItemStack stack, String cosmeticId) {
    CustomItemEntry skin = getStackCosmetic(stack, cosmeticId);
    if (skin != null && skin.type() == ItemType.ITEM_SKIN) {
      resetMatchingItemModel(stack, skin.itemStack());
    }
  }

  private static void resetMatchingItemModel(ItemStack stack, ItemStack template) {
    Identifier skinModel = template.get(DataComponents.ITEM_MODEL);
    if (skinModel != null && skinModel.equals(stack.get(DataComponents.ITEM_MODEL))) {
      stack.set(DataComponents.ITEM_MODEL, stack.getPrototype().get(DataComponents.ITEM_MODEL));
    }
  }

  private static CustomItemEntry getStackCosmetic(ItemStack stack, String cosmeticId) {
    CustomItemEntry entry = CustomItemRegistry.getCosmetic(cosmeticId);
    if (entry == null) {
      Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
      return CustomItemRegistry.getCosmetic(cosmeticId + "_" + itemId);
    }
    return entry;
  }

  public static ItemStack reflectRealDurability(ItemStack displayStack, ItemStack realStack) {
    if (displayStack.isEmpty() || realStack.isEmpty()) {
      return displayStack;
    }

    int realDamage = realStack.getDamageValue();
    int realMaxDamage = realStack.getMaxDamage();

    if (realDamage > 0 && realMaxDamage > 0) {
      displayStack.set(DataComponents.DAMAGE, realDamage);
      displayStack.set(DataComponents.MAX_DAMAGE, realMaxDamage);
    }

    return displayStack;
  }
}
