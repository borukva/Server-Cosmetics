package ua.zefir.servercosmetics.gui.paperdoll;

import eu.pb4.sgui.api.elements.GuiElementBuilder;
import java.util.ArrayList;
import java.util.List;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig.EquipmentSlot;
import ua.zefir.servercosmetics.cosmetic.CosmeticHolder;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.CustomItemRegistry;
import ua.zefir.servercosmetics.database.DatabaseManager;
import ua.zefir.servercosmetics.datafixer.NbtDataFixer;
import ua.zefir.servercosmetics.gui.actions.EquipCosmeticAction;
import ua.zefir.servercosmetics.util.Utils;

public class PresetSlotHandler {

  public static void savePreset(
      ServerPlayer player, int presetIndex, List<EquipmentSlot> equipmentSlots) {
    CosmeticHolder holder = (CosmeticHolder) player;
    List<PresetCodec.Cosmetic> cosmetics = new ArrayList<>(equipmentSlots.size());
    for (EquipmentSlot slot : equipmentSlots) {
      ItemStack equipped = holder.getCosmeticFor(slot.itemType).getCosmeticItemStack();
      cosmetics.add(snapshot(equipped));
    }
    String presetData = PresetCodec.encodeCosmetics(cosmetics);
    DatabaseManager.savePreset(player, presetIndex, presetData);
  }

  public static void loadPreset(
      ServerPlayer player, int presetIndex, List<EquipmentSlot> equipmentSlots) {
    String presetData = DatabaseManager.loadPreset(player, presetIndex);
    if (presetData == null || presetData.isEmpty()) {
      return;
    }
    List<PresetCodec.Cosmetic> cosmetics = PresetCodec.decodeCosmetics(presetData);
    CosmeticHolder holder = (CosmeticHolder) player;
    for (int i = 0; i < equipmentSlots.size() && i < cosmetics.size(); i++) {
      PresetCodec.Cosmetic cosmetic = cosmetics.get(i);
      String cosmeticId = cosmetic.id().trim();
      EquipmentSlot slot = equipmentSlots.get(i);
      if (cosmeticId.isEmpty()) {
        holder.getCosmeticFor(slot.itemType).equip(ItemStack.EMPTY, slot.itemType);
        continue;
      }
      CustomItemEntry entry = CustomItemRegistry.getCosmetic(cosmeticId);
      if (entry == null) {
        continue;
      }
      if (!Permissions.check(player, entry.permission(), PermissionLevel.OWNERS)) {
        holder.getCosmeticFor(slot.itemType).equip(ItemStack.EMPTY, slot.itemType);
        continue;
      }
      new EquipCosmeticAction()
          .execute(player, entry, restore(entry.itemStack(), cosmetic), slot.itemType);
    }
  }

  static PresetCodec.Cosmetic snapshot(ItemStack equipped) {
    if (equipped == null || equipped.isEmpty()) {
      return new PresetCodec.Cosmetic("", null);
    }
    CustomData customData = equipped.get(DataComponents.CUSTOM_DATA);
    String id =
        customData == null
            ? ""
            : customData.copyTag().getStringOr(NbtDataFixer.NEW_NBT_KEY_CUSTOM_ITEM_ID, "");
    DyedItemColor color = equipped.get(DataComponents.DYED_COLOR);
    return new PresetCodec.Cosmetic(id, color == null ? null : color.rgb());
  }

  static ItemStack restore(ItemStack template, PresetCodec.Cosmetic cosmetic) {
    ItemStack stack = template.copy();
    if (cosmetic.dyedColor() != null) {
      stack.set(DataComponents.DYED_COLOR, new DyedItemColor(cosmetic.dyedColor()));
    }
    return stack;
  }

  public static void appendPresetLore(
      GuiElementBuilder element,
      String presetData,
      List<EquipmentSlot> equipmentSlots,
      CosmeticsGuiConfig config) {
    buildPresetLore(presetData, equipmentSlots, config).forEach(element::addLoreLine);
  }

  public static List<Component> buildPresetLore(
      String presetData, List<EquipmentSlot> equipmentSlots, CosmeticsGuiConfig config) {
    List<Component> lore = new ArrayList<>();
    List<String> ids = PresetCodec.decode(presetData);
    for (int i = 0; i < equipmentSlots.size() && i < ids.size(); i++) {
      String cosmeticId = ids.get(i).trim();
      Component slotName = Utils.formatDisplayName(equipmentSlots.get(i).displayName);
      if (cosmeticId.isEmpty()) {
        lore.add(config.presetSlotNoneMessage(slotName));
      } else {
        CustomItemEntry entry = CustomItemRegistry.getCosmetic(cosmeticId);
        if (entry != null) {
          lore.add(config.presetSlotCosmeticMessage(slotName, entry.displayName()));
        } else {
          lore.add(config.presetSlotUnknownMessage(slotName));
        }
      }
    }
    lore.add(config.messages.presetLoreSeparatorComponent);
    lore.add(config.messages.presetLoadComponent);
    lore.add(config.messages.presetResetComponent);
    lore.add(config.messages.presetOverwriteComponent);
    return lore;
  }
}
