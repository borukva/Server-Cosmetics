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
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.item.ItemStack;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig.EquipmentSlot;
import ua.zefir.servercosmetics.config.MainConfig;
import ua.zefir.servercosmetics.data.CustomItemRegistry;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.database.DatabaseManager;
import ua.zefir.servercosmetics.gui.paperdoll.PresetSlotHandler;

public class PresetGameTest {
  @GameTest
  public void presetsRestoreSelectionsFromLiveCosmetics(GameTestHelper helper) throws Exception {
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
    try {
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
      PresetSlotHandler.savePreset(player, 1, slots);
      holder.getCosmeticFor(ItemType.HAT).equip(ItemStack.EMPTY, ItemType.HAT);
      PresetSlotHandler.loadPreset(player, 1, slots);
      helper.assertValueEqual(
          DatabaseManager.getCosmeticIdFromStack(
              holder.getCosmeticFor(ItemType.HAT).getCosmeticItemStack()),
          otherHatId,
          "Saving a preset must read the cosmetic component from the equipped item");
    } finally {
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

  private static String fixtureId(Path directory, ItemType type) {
    return directory.getFileName() + "_" + type.ordinal();
  }
}
