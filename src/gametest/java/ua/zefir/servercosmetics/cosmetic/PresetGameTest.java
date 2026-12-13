package ua.zefir.servercosmetics.cosmetic;

import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import ua.zefir.servercosmetics.config.ConfigManager;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig.EquipmentSlot;
import ua.zefir.servercosmetics.config.MainConfig;
import ua.zefir.servercosmetics.data.CustomItemRegistry;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.database.DatabaseManager;
import ua.zefir.servercosmetics.gui.paperdoll.PresetSlotHandler;

public class PresetGameTest {
  @GameTest
  public void presetsRestoreLegacyAndDyedSelections(GameTestHelper helper) throws Exception {
    var directory =
        Files.createTempDirectory(MainConfig.SERVER_COSMETICS_DIR.resolve("Cosmetics"), "preset_");
    var types = List.of(ItemType.HAT, ItemType.CHESTPLATE, ItemType.BOOTS);
    var slots = new ArrayList<EquipmentSlot>();
    var player =
        FakePlayer.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "preset-review"));
    var playerList = helper.getLevel().getServer().getPlayerList();
    var profile = new NameAndId(player.getGameProfile());
    var holder = (CosmeticHolder) player;
    String hatId = fixtureId(directory, ItemType.HAT);
    String otherHatId = hatId + "_other";
    Path otherHatFile = directory.resolve(otherHatId + ".json5");
    var picker = ConfigManager.COSMETICS_GUI_CONFIG.colorPicker;
    int configuredDefault = picker.defaultColorValue;
    try {
      picker.defaultColorValue = 0xFFFFFF;
      playerList.op(profile, Optional.of(LevelBasedPermissionSet.OWNER), Optional.empty());
      for (var type : types) {
        String id = fixtureId(directory, type);
        Files.writeString(
            directory.resolve(id + ".json5"),
            "{ type: \""
                + type
                + "\", material: \"PAPER\", displayName: \"Preset test\","
                + " dyeable: true }");
        var slot = new EquipmentSlot(List.of(0, 0), type.name(), true, type.name());
        slot.initialize(type.name());
        slots.add(slot);
      }
      Files.writeString(
          otherHatFile, "{ type: \"HAT\", material: \"PAPER\", displayName: \"Other hat\" }");
      CustomItemRegistry.reloadCosmetics();
      for (var type : types) {
        String id = type == ItemType.HAT ? otherHatId : fixtureId(directory, type);
        holder
            .getCosmeticFor(type)
            .equip(CustomItemRegistry.getCosmetic(id).itemStack().copy(), type);
        helper.assertFalse(
            holder.getCosmeticFor(type).getCosmeticItemStack().isEmpty(),
            "Fixture slot must be occupied");
      }
      DatabaseManager.savePreset(player, 1, hatId + ",,");
      PresetSlotHandler.loadPreset(player, 1, slots);
      helper.assertValueEqual(
          DatabaseManager.getCosmeticIdFromStack(
              holder.getCosmeticFor(ItemType.HAT).getCosmeticItemStack()),
          hatId,
          "First legacy position must replace the equipped hat");
      for (var type : List.of(ItemType.CHESTPLATE, ItemType.BOOTS)) {
        helper.assertTrue(
            holder.getCosmeticFor(type).getCosmeticItemStack().isEmpty(),
            "Trailing empty legacy positions must unequip " + type);
      }
      verifyDyedPreset(helper, player, slots, directory);
    } finally {
      picker.defaultColorValue = configuredDefault;
      holder.removeCosmetics();
      DatabaseManager.deletePreset(player, 1);
      Files.deleteIfExists(otherHatFile);
      playerList.deop(profile);
      for (var type : types) {
        DatabaseManager.setCosmetic(player, type, ItemStack.EMPTY);
        Files.deleteIfExists(directory.resolve(fixtureId(directory, type) + ".json5"));
      }
      Files.delete(directory);
      CustomItemRegistry.reloadCosmetics();
    }
    helper.succeed();
  }

  private static void verifyDyedPreset(
      GameTestHelper helper, ServerPlayer player, List<EquipmentSlot> slots, Path directory) {
    var holder = (CosmeticHolder) player;
    var hat = holder.getCosmeticFor(ItemType.HAT);
    var boots = holder.getCosmeticFor(ItemType.BOOTS);
    String hatId = fixtureId(directory, ItemType.HAT);
    var template = CustomItemRegistry.getCosmetic(hatId).itemStack();
    var originalTemplate = template.copy();
    var black = new DyedItemColor(0);
    helper.assertTrue(
        template.has(DataComponents.DYED_COLOR)
            && !black.equals(template.get(DataComponents.DYED_COLOR)),
        "Fixture must have a nonblack default dye");
    var dyedHat = template.copy();
    dyedHat.set(DataComponents.DYED_COLOR, black);
    hat.equip(dyedHat, ItemType.HAT);
    PresetSlotHandler.savePreset(player, 1, slots);

    hat.equip(CustomItemRegistry.getCosmetic(hatId + "_other").itemStack().copy(), ItemType.HAT);
    boots.equip(
        CustomItemRegistry.getCosmetic(fixtureId(directory, ItemType.BOOTS)).itemStack().copy(),
        ItemType.BOOTS);
    PresetSlotHandler.loadPreset(player, 1, slots);

    var restored = hat.getCosmeticItemStack();
    helper.assertValueEqual(
        DatabaseManager.getCosmeticIdFromStack(restored), hatId, "Restore the saved hat");
    helper.assertValueEqual(restored.get(DataComponents.DYED_COLOR), black, "Restore black dye");
    helper.assertTrue(boots.getCosmeticItemStack().isEmpty(), "Restore the saved empty slot");
    helper.assertTrue(ItemStack.matches(originalTemplate, template), "Keep the catalog template");
  }

  private static String fixtureId(Path directory, ItemType type) {
    return directory.getFileName() + "_" + type.ordinal();
  }
}
