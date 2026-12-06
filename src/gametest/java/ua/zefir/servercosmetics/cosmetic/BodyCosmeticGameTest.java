package ua.zefir.servercosmetics.cosmetic;

import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import ua.zefir.servercosmetics.config.MainConfig;
import ua.zefir.servercosmetics.data.CustomItemRegistry;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.database.DatabaseManager;

public class BodyCosmeticGameTest {
  private static final List<ItemType> BODY_TYPES =
      List.of(
          ItemType.BODY_COSMETIC,
          ItemType.HAT_BODY_COSMETIC,
          ItemType.CHESTPLATE_BODY_COSMETIC,
          ItemType.LEGGINGS_BODY_COSMETIC,
          ItemType.BOOTS_BODY_COSMETIC);

  @GameTest
  @SuppressWarnings("unused") // Invoked reflectively by Fabric GameTest.
  public void armorStandsExistOnlyWhileBodyCosmeticsAreEquipped(GameTestHelper helper)
      throws IOException {
    Path fixtures =
        Files.createTempDirectory(
            MainConfig.SERVER_COSMETICS_DIR.resolve("Cosmetics"), "gametest_");
    List<Path> files = new ArrayList<>();
    ServerPlayer player =
        FakePlayer.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "cosmetics-test"));
    var playerList = helper.getLevel().getServer().getPlayerList();
    var profile = new NameAndId(player.getGameProfile());
    CosmeticHolder holder = (CosmeticHolder) player;
    try {
      playerList.op(profile, Optional.of(LevelBasedPermissionSet.OWNER), Optional.empty());
      for (ItemType type : BODY_TYPES) {
        for (String suffix : List.of("", "_replacement")) {
          Path file = fixtures.resolve(fixtureId(fixtures, type) + suffix + ".json5");
          files.add(file);
          Files.writeString(
              file,
              "{\"type\":\"" + type + "\",\"material\":\"PAPER\",\"displayName\":\"GameTest\"}");
        }
      }
      CustomItemRegistry.reloadCosmetics();

      for (ItemType type : BODY_TYPES) {
        verifyLifecycle(
            helper, player, holder.getCosmeticFor(type), type, fixtureId(fixtures, type));
      }
    } finally {
      holder.removeCosmetics();
      for (ItemType type : BODY_TYPES) {
        DatabaseManager.setCosmetic(player, type, ItemStack.EMPTY);
        DatabaseManager.setCosmetic(player, type.equippedSlotType(), ItemStack.EMPTY);
      }
      playerList.deop(profile);
      for (Path file : files) {
        Files.deleteIfExists(file);
      }
      Files.delete(fixtures);
      CustomItemRegistry.reloadCosmetics();
    }
    helper.succeed();
  }

  private static String fixtureId(Path directory, ItemType type) {
    return directory.getFileName() + "_" + type.ordinal();
  }

  private static void verifyLifecycle(
      GameTestHelper helper,
      ServerPlayer player,
      Cosmetic cosmetic,
      ItemType type,
      String fixtureId) {
    helper.assertTrue(
        new BodyCosmetic(player, type).getBodyCosmeticsModel() == null,
        type + ": constructing an empty body slot must not allocate an armor stand");
    assertAbsent(helper, cosmetic, type);
    cosmetic.init();
    cosmetic.tick();
    assertAbsent(helper, cosmetic, type);

    ItemStack first = CustomItemRegistry.getCosmetic(fixtureId).itemStack();
    ItemStack replacement = CustomItemRegistry.getCosmetic(fixtureId + "_replacement").itemStack();
    helper.assertTrue(
        Permissions.check(
            player, CustomItemRegistry.getCosmetic(fixtureId).permission(), PermissionLevel.OWNERS),
        type + ": fixture player must have permission to equip the cosmetic");
    helper.assertTrue(
        fixtureId.equals(DatabaseManager.getCosmeticIdFromStack(first)),
        type + ": fixture item ID");
    cosmetic.equip(first.copy(), type);
    Entity original = assertEquipped(helper, player, cosmetic, type);

    cosmetic.equip(replacement.copy(), type);
    Entity replaced = assertEquipped(helper, player, cosmetic, type);
    assertDetached(helper, player, original, type);

    cosmetic.init();
    Entity reinitialized = assertEquipped(helper, player, cosmetic, type);
    assertDetached(helper, player, replaced, type);

    cosmetic.equip(ItemStack.EMPTY, type);
    assertAbsent(helper, cosmetic, type);
    assertDetached(helper, player, reinitialized, type);
    cosmetic.equip(ItemStack.EMPTY, type);
    cosmetic.tick();
    assertAbsent(helper, cosmetic, type);

    cosmetic.equip(first.copy(), type);
    Entity unloaded = assertEquipped(helper, player, cosmetic, type);
    cosmetic.onUnload();
    cosmetic.onUnload();
    assertAbsent(helper, cosmetic, type);
    assertDetached(helper, player, unloaded, type);
    helper.assertFalse(
        DatabaseManager.getCosmeticItemStack(player, type).isEmpty(),
        type + ": unloading must preserve the saved selection");

    cosmetic.init();
    Entity restored = assertEquipped(helper, player, cosmetic, type);
    DatabaseManager.setCosmetic(player, type, ItemStack.EMPTY);
    cosmetic.init();
    assertAbsent(helper, cosmetic, type);
    assertDetached(helper, player, restored, type);
  }

  private static Entity assertEquipped(
      GameTestHelper helper, ServerPlayer player, Cosmetic cosmetic, ItemType type) {
    Entity model = getModel(cosmetic);
    helper.assertTrue(
        model instanceof ArmorStand, type + ": equipped cosmetic needs an armor stand");
    helper.assertTrue(model.isInvisible(), type + ": armor stand must be invisible");
    helper.assertValueEqual(
        model.level().dimension(),
        player.level().dimension(),
        type + ": model must use its owner's level");
    helper.assertFalse(
        cosmetic.getCosmeticItemStack().isEmpty(), type + ": selection must be equipped");
    helper.assertTrue(
        Arrays.stream(new ClientboundSetPassengersPacket(player).getPassengers())
            .anyMatch(id -> id == model.getId()),
        type + ": passenger packet must include the equipped stand");
    return model;
  }

  private static void assertAbsent(GameTestHelper helper, Cosmetic cosmetic, ItemType type) {
    helper.assertTrue(
        getModel(cosmetic) == null, type + ": unequipped cosmetic must not have a model");
    helper.assertTrue(
        cosmetic.getCosmeticItemStack().isEmpty(), type + ": selection must be empty");
  }

  private static void assertDetached(
      GameTestHelper helper, ServerPlayer player, Entity previous, ItemType type) {
    helper.assertTrue(previous.getVehicle() == null, type + ": previous stand must stop riding");
    helper.assertFalse(
        player.getPassengers().contains(previous),
        type + ": previous stand must not remain a passenger");
    helper.assertFalse(
        Arrays.stream(new ClientboundSetPassengersPacket(player).getPassengers())
            .anyMatch(id -> id == previous.getId()),
        type + ": passenger packet must not retain the previous stand");
  }

  private static Entity getModel(Cosmetic cosmetic) {
    return cosmetic instanceof BodyCosmetic body
        ? body.getBodyCosmeticsModel()
        : ((ArmorCosmetic) cosmetic).getBodyCosmeticModel();
  }
}
