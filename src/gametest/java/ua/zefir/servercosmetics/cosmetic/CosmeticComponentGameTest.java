package ua.zefir.servercosmetics.cosmetic;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Codec;
import eu.pb4.polymer.common.api.PolymerCommonUtils;
import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import io.netty.buffer.Unpooled;
import java.nio.file.Files;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.fabricmc.fabric.impl.networking.context.PacketContextImpl;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.Equippable;
import ua.zefir.servercosmetics.config.MainConfig;
import ua.zefir.servercosmetics.data.CosmeticComponent;
import ua.zefir.servercosmetics.data.CosmeticComponents;
import ua.zefir.servercosmetics.data.CustomItemRegistry;
import ua.zefir.servercosmetics.database.DatabaseManager;

public class CosmeticComponentGameTest {
  private enum WireCodec {
    STACK_STREAM,
    STACK_NBT,
    TEMPLATE_STREAM,
    TEMPLATE_NBT
  }

  @GameTest
  public void persistenceCopiesAndContainerPreserveSelection(GameTestHelper helper) {
    for (var color : List.of(Optional.<Integer>empty(), Optional.of(0), Optional.of(0x001234))) {
      var stack = decorated();
      stack.set(CosmeticComponents.COSMETIC, new CosmeticComponent("removed_skin", color));
      var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
      var encoded = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
      var restored = ItemStack.CODEC.parse(ops, encoded).getOrThrow();
      helper.assertTrue(
          ItemStack.matches(stack, restored), "Persistent item round-trip must preserve all data");
      var container = new SimpleContainer(1);
      container.setItem(0, restored);
      var split = container.getItem(0).split(1);
      helper.assertValueEqual(
          split.get(CosmeticComponents.COSMETIC),
          stack.get(CosmeticComponents.COSMETIC),
          "Split keeps id and optional color");
      helper.assertValueEqual(
          container.getItem(0).get(CosmeticComponents.COSMETIC),
          stack.get(CosmeticComponents.COSMETIC),
          "Container keeps selection");
      helper.assertValueEqual(
          DatabaseManager.getCosmeticIdFromStack(split),
          "removed_skin",
          "Database stores a clean ID");
    }
    helper.succeed();
  }

  @GameTest
  public void selectingLegacyInventoryItemMigratesOnlyItsSelection(GameTestHelper helper)
      throws Exception {
    var player =
        FakePlayer.get(
            helper.getLevel(), new GameProfile(UUID.randomUUID(), "component-migration"));
    for (String key : List.of("cosmeticItemId", "itemSkinsID")) {
      String id = key.equals("cosmeticItemId") ? "removed_skin_minecraft:paper" : "removed_skin";
      var stack = decorated();
      var expected = stack.copy();
      expected.set(CosmeticComponents.COSMETIC, new CosmeticComponent(id, Optional.empty()));
      CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(key, id));
      player.getInventory().setItem(0, stack);
      try {
        helper
            .getLevel()
            .getServer()
            .getCommands()
            .getDispatcher()
            .execute("itemskins", player.createCommandSourceStack());
        helper.assertTrue(
            ItemStack.matches(expected, player.getMainHandItem()),
            "Selecting an item must migrate " + key + " and preserve all other components");
      } finally {
        player.closeContainer();
      }
    }
    helper.succeed();
  }

  @GameTest
  public void everyPolymerCodecHidesTypeAndRestoresOriginalItem(GameTestHelper helper)
      throws Exception {
    var recipient =
        FakePlayer.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "component-codec"));
    configureServerConnection(recipient);
    var profile = new NameAndId(recipient.getGameProfile());
    var playerList = helper.getLevel().getServer().getPlayerList();
    var fixture =
        Files.createTempFile(
            MainConfig.SERVER_COSMETICS_DIR.resolve("ItemSkins"), "component_", ".json5");
    try {
      String id = fixture.getFileName().toString().replace(".json5", "");
      Files.writeString(
          fixture, "{ material: \"PAPER\", displayName: \"Component skin\", dyeable: true }");
      CustomItemRegistry.reloadItemSkins();
      var template = CustomItemRegistry.getCosmetic(id + "_minecraft:paper").itemStack();
      helper.assertValueEqual(
          template.get(CosmeticComponents.COSMETIC),
          new CosmeticComponent(id + "_minecraft:paper", Optional.empty()),
          "Catalog must write the new component");
      helper.assertTrue(
          !template
              .getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
              .copyTag()
              .contains("cosmeticItemId"),
          "Catalog must not write legacy IDs");
      playerList.op(profile, Optional.of(LevelBasedPermissionSet.OWNER), Optional.empty());
      for (boolean legacy : List.of(false, true)) {
        var stack = decorated();
        if (legacy) {
          CustomData.update(
              DataComponents.CUSTOM_DATA,
              stack,
              tag -> tag.putString("cosmeticItemId", id + "_minecraft:paper"));
        } else {
          stack.set(
              CosmeticComponents.COSMETIC,
              new CosmeticComponent(id + "_minecraft:paper", Optional.of(0x001234)));
        }
        var before = stack.copy();
        for (WireCodec codec : WireCodec.values()) {
          var wire = serialize(stack, recipient, codec);
          String scenario = codec + (legacy ? " / legacy" : " / component");
          helper.assertTrue(
              !wire.has(CosmeticComponents.COSMETIC),
              "Vanilla wire item must not contain a custom registry type: " + scenario);
          helper.assertValueEqual(
              wire.get(DataComponents.ITEM_MODEL),
              Identifier.fromNamespaceAndPath("servercosmetics", id),
              "Virtual skin model: " + scenario);
          helper.assertValueEqual(
              wire.get(DataComponents.DYED_COLOR),
              legacy ? template.get(DataComponents.DYED_COLOR) : new DyedItemColor(0x001234),
              "Virtual RGB: " + scenario);
          var returned = PolymerItemUtils.getRealItemStack(wire, recipient.registryAccess());
          helper.assertTrue(
              ItemStack.matches(before, returned),
              "Polymer must restore the original item: " + scenario);
          helper.assertTrue(
              ItemStack.matches(before, stack), "Serialization must preserve source: " + scenario);
        }
      }
    } finally {
      playerList.deop(profile);
      Files.deleteIfExists(fixture);
      CustomItemRegistry.reloadItemSkins();
    }
    helper.succeed();
  }

  private static void configureServerConnection(ServerPlayer recipient)
      throws ReflectiveOperationException {
    var context = recipient.connection.getPacketContext();
    context.set(PacketContextImpl.REGISTRY_ACCESS, recipient.registryAccess());
    var connection = context.orElseThrow(PacketContext.CONNECTION);
    var listener = Connection.class.getDeclaredField("packetListener");
    listener.setAccessible(true);
    listener.set(connection, recipient.connection);
    // FakePlayer's socket stub has client flow; map codecs require real serverbound flow.
    var receiving = Connection.class.getDeclaredField("receiving");
    receiving.setAccessible(true);
    receiving.set(connection, PacketFlow.SERVERBOUND);
  }

  private static ItemStack serialize(ItemStack stack, ServerPlayer recipient, WireCodec codec) {
    return PacketContext.supplyWithContext(
        recipient.connection,
        () -> {
          if (!PolymerCommonUtils.isServerNetworkingThread()) {
            throw new AssertionError("Fixture must enter Polymer's real server codec path");
          }
          var registries = recipient.registryAccess();
          return switch (codec) {
            case STACK_NBT -> roundTripNbt(ItemStack.CODEC, registries, stack);
            case TEMPLATE_NBT ->
                roundTripNbt(
                    ItemStackTemplate.CODEC.xmap(
                        ItemStackTemplate::create, ItemStackTemplate::fromStack),
                    registries,
                    stack);
            case STACK_STREAM -> roundTripStream(ItemStack.STREAM_CODEC, registries, stack);
            case TEMPLATE_STREAM ->
                roundTripStream(
                    ItemStackTemplate.STREAM_CODEC.map(
                        ItemStackTemplate::create, ItemStackTemplate::fromStack),
                    registries,
                    stack);
          };
        });
  }

  private static ItemStack roundTripNbt(
      Codec<ItemStack> codec, RegistryAccess registries, ItemStack stack) {
    var ops = registries.createSerializationContext(NbtOps.INSTANCE);
    var encoded = codec.encodeStart(ops, stack).getOrThrow();
    return PacketContext.supplyWithoutContext(() -> codec.parse(ops, encoded).getOrThrow());
  }

  static ItemStack roundTripStream(
      StreamCodec<RegistryFriendlyByteBuf, ItemStack> codec,
      RegistryAccess registries,
      ItemStack stack) {
    var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
    try {
      codec.encode(buffer, stack);
      return PacketContext.supplyWithoutContext(() -> codec.decode(buffer));
    } finally {
      buffer.release();
    }
  }

  private static ItemStack decorated() {
    var stack = new ItemStack(Items.PAPER, 3);
    stack.set(DataComponents.ITEM_MODEL, Identifier.parse("othermod:original"));
    stack.set(DataComponents.CUSTOM_NAME, Component.literal("Original name"));
    stack.set(
        DataComponents.CUSTOM_MODEL_DATA,
        new CustomModelData(List.of(1f), List.of(true), List.of("other"), List.of(0x123456)));
    stack.set(DataComponents.DYED_COLOR, new DyedItemColor(0x654321));
    stack.set(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.CHEST).build());
    stack.set(DataComponents.DAMAGE, 5);
    CustomData.update(
        DataComponents.CUSTOM_DATA,
        stack,
        tag -> {
          tag.putString("other", "preserve");
          tag.putBoolean("cosmeticSkinDisabled", true);
        });
    return stack;
  }
}
