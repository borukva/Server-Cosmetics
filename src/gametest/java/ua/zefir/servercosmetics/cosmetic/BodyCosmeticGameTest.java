package ua.zefir.servercosmetics.cosmetic;

import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
import net.minecraft.world.item.Items;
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
    ServerPlayer player =
        FakePlayer.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "cosmetics-test"));
    var playerList = helper.getLevel().getServer().getPlayerList();
    var profile = new NameAndId(player.getGameProfile());
    CosmeticHolder holder = (CosmeticHolder) player;
    try {
      playerList.op(profile, Optional.of(LevelBasedPermissionSet.OWNER), Optional.empty());
      for (ItemType type : BODY_TYPES) {
        writeFixture(fixtures, type, "", true);
        writeFixture(fixtures, type, "_replacement", false);
      }
      writeFixture(fixtures, ItemType.HAT, "", true);
      CustomItemRegistry.reloadCosmetics();

      for (ItemType type : BODY_TYPES) {
        var armor = holder.getCosmeticFor(type.equippedSlotType());
        helper.assertTrue(
            holder.getCosmeticFor(type) == armor, "Body and armor types must share the same slot");
        verifyLifecycle(helper, player, armor, type, fixtureId(fixtures, type));
        if (type == ItemType.HAT_BODY_COSMETIC) {
          verifyArmorSwitch(helper, player, fixtures);
        }
      }
    } finally {
      holder.removeCosmetics();
      for (ItemType type : BODY_TYPES) {
        DatabaseManager.setCosmetic(player, type, ItemStack.EMPTY);
        DatabaseManager.setCosmetic(player, type.equippedSlotType(), ItemStack.EMPTY);
      }
      playerList.deop(profile);
      try (var files = Files.newDirectoryStream(fixtures, "*.json5")) {
        for (Path file : files) Files.deleteIfExists(file);
      }
      Files.delete(fixtures);
      CustomItemRegistry.reloadCosmetics();
    }
    helper.succeed();
  }

  private static String fixtureId(Path directory, ItemType type) {
    return directory.getFileName() + "_" + type.ordinal();
  }

  private static void writeFixture(Path directory, ItemType type, String suffix, boolean dyeable)
      throws IOException {
    Files.writeString(
        directory.resolve(fixtureId(directory, type) + suffix + ".json5"),
        "{ type: \"%s\", material: \"PAPER\", dyeable: %b, displayName: \"GameTest\" }"
            .formatted(type, dyeable));
  }

  private static void verifyLifecycle(
      GameTestHelper helper,
      ServerPlayer player,
      Cosmetic cosmetic,
      ItemType type,
      String fixtureId) {
    var hat = ((CosmeticHolder) player).getCosmeticFor(ItemType.HAT);
    var neighboringHat = hat.getCosmeticItemStack().copy();
    helper.assertTrue(
        new BodyCosmetic(player, type).getBodyCosmeticsModel() == null,
        type + ": constructing an empty body slot must not allocate an armor stand");
    assertAbsent(helper, cosmetic, type);
    cosmetic.init();
    cosmetic.tick();
    assertAbsent(helper, cosmetic, type);

    ItemStack first = CustomItemRegistry.getCosmetic(fixtureId).itemStack();
    ItemStack replacement = CustomItemRegistry.getCosmetic(fixtureId + "_replacement").itemStack();
    helper.assertTrue(first.is(Items.LEATHER_HORSE_ARMOR), type + ": dyeable cosmetic carrier");
    helper.assertTrue(replacement.is(Items.PAPER), type + ": non-dyeable cosmetic carrier");
    helper.assertTrue(
        Permissions.check(
            player, CustomItemRegistry.getCosmetic(fixtureId).permission(), PermissionLevel.OWNERS),
        type + ": fixture player must have permission to equip the cosmetic");
    helper.assertTrue(
        fixtureId.equals(DatabaseManager.getCosmeticIdFromStack(first)),
        type + ": fixture item ID");
    cosmetic.equip(first.copy(), type);
    Entity original = assertEquipped(helper, player, cosmetic, type, fixtureId);

    cosmetic.equip(replacement.copy(), type);
    Entity replaced = assertEquipped(helper, player, cosmetic, type, fixtureId + "_replacement");
    assertDetached(helper, player, original, type);

    cosmetic.init();
    Entity reinitialized =
        assertEquipped(helper, player, cosmetic, type, fixtureId + "_replacement");
    assertDetached(helper, player, replaced, type);
    assertNeighboringHat(helper, type, hat, neighboringHat);

    cosmetic.equip(ItemStack.EMPTY, type);
    assertAbsent(helper, cosmetic, type);
    assertDetached(helper, player, reinitialized, type);
    cosmetic.equip(ItemStack.EMPTY, type);
    cosmetic.tick();
    assertAbsent(helper, cosmetic, type);
    assertNeighboringHat(helper, type, hat, neighboringHat);

    cosmetic.equip(first.copy(), type);
    Entity unloaded = assertEquipped(helper, player, cosmetic, type, fixtureId);
    cosmetic.onUnload();
    cosmetic.onUnload();
    assertAbsent(helper, cosmetic, type);
    assertDetached(helper, player, unloaded, type);
    assertNeighboringHat(helper, type, hat, neighboringHat);
    helper.assertFalse(
        DatabaseManager.getCosmeticItemStack(player, type).isEmpty(),
        type + ": unloading must preserve the saved selection");

    cosmetic.init();
    Entity restored = assertEquipped(helper, player, cosmetic, type, fixtureId);
    DatabaseManager.setCosmetic(player, type, ItemStack.EMPTY);
    cosmetic.init();
    assertAbsent(helper, cosmetic, type);
    assertDetached(helper, player, restored, type);
    assertNeighboringHat(helper, type, hat, neighboringHat);
  }

  private static void assertNeighboringHat(
      GameTestHelper helper, ItemType type, Cosmetic hat, ItemStack expected) {
    if (type != ItemType.HAT_BODY_COSMETIC) {
      helper.assertTrue(
          ItemStack.matches(expected, hat.getCosmeticItemStack()),
          "Routing " + type + " must preserve the neighboring hat slot");
    }
  }

  private static void verifyArmorSwitch(GameTestHelper helper, ServerPlayer player, Path fixtures) {
    var hat = ((CosmeticHolder) player).getCosmeticFor(ItemType.HAT);
    String ordinaryId = fixtureId(fixtures, ItemType.HAT);
    String bodyId = fixtureId(fixtures, ItemType.HAT_BODY_COSMETIC);
    var ordinary = CustomItemRegistry.getCosmetic(ordinaryId).itemStack();
    var body = CustomItemRegistry.getCosmetic(bodyId).itemStack();
    helper.assertTrue(ordinary.is(Items.LEATHER_HORSE_ARMOR), "Dyeable hat carrier");

    hat.equip(ordinary.copy(), ItemType.HAT);
    hat.equip(body.copy(), ItemType.HAT_BODY_COSMETIC);
    var stand = assertEquipped(helper, player, hat, ItemType.HAT_BODY_COSMETIC, bodyId);
    helper.assertTrue(
        DatabaseManager.getCosmeticItemStack(player, ItemType.HAT).isEmpty(),
        "Switching to body armor must clear the ordinary slot in storage");

    hat.equip(ordinary.copy(), ItemType.HAT);
    assertDetached(helper, player, stand, ItemType.HAT_BODY_COSMETIC);
    helper.assertTrue(
        DatabaseManager.getCosmeticItemStack(player, ItemType.HAT_BODY_COSMETIC).isEmpty(),
        "Switching to ordinary armor must clear the body slot in storage");
    hat.init();
    helper.assertValueEqual(
        DatabaseManager.getCosmeticIdFromStack(hat.getCosmeticItemStack()),
        ordinaryId,
        "Reinitialization must restore ordinary armor");
    helper.assertTrue(getModel(hat) == null, "Ordinary armor must not keep an armor stand");
  }

  private static Entity assertEquipped(
      GameTestHelper helper, ServerPlayer player, Cosmetic cosmetic, ItemType type, String id) {
    Entity model = getModel(cosmetic);
    helper.assertTrue(
        model instanceof ArmorStand, type + ": equipped cosmetic needs an armor stand");
    helper.assertTrue(model.isInvisible(), type + ": armor stand must be invisible");
    helper.assertValueEqual(
        model.level().dimension(),
        player.level().dimension(),
        type + ": model must use its owner's level");
    helper.assertValueEqual(
        DatabaseManager.getCosmeticIdFromStack(cosmetic.getCosmeticItemStack()),
        id,
        type + ": equipped selection");
    helper.assertValueEqual(
        DatabaseManager.getCosmeticIdFromStack(DatabaseManager.getCosmeticItemStack(player, type)),
        id,
        type + ": saved selection");
    helper.assertTrue(
        Arrays.stream(new ClientboundSetPassengersPacket(player).getPassengers())
            .anyMatch(passengerId -> passengerId == model.getId()),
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
