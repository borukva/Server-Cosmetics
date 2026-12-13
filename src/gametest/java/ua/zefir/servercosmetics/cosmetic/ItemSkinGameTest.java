package ua.zefir.servercosmetics.cosmetic;

import static net.minecraft.core.component.DataComponents.ITEM_MODEL;
import static net.minecraft.world.entity.EquipmentSlot.MAINHAND;
import static net.minecraft.world.entity.EquipmentSlot.OFFHAND;
import static net.minecraft.world.entity.player.Inventory.SLOT_OFFHAND;

import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Pair;
import eu.pb4.polymer.common.api.PolymerCommonUtils;
import eu.pb4.polymer.core.api.entity.PolymerEntityUtils;
import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import io.netty.channel.ChannelFutureListener;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.nio.file.Files;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.HashedStack;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import ua.zefir.servercosmetics.config.MainConfig;
import ua.zefir.servercosmetics.data.CosmeticComponent;
import ua.zefir.servercosmetics.data.CosmeticComponents;
import ua.zefir.servercosmetics.data.CustomItemRegistry;

public class ItemSkinGameTest {
  private static final Identifier ORIGINAL = Identifier.parse("othermod:original");

  @GameTest
  public void permissionsChangeOnlyTheVirtualItem(GameTestHelper helper) throws Exception {
    var fixture =
        Files.createTempFile(
            MainConfig.SERVER_COSMETICS_DIR.resolve("ItemSkins"), "review_", ".json5");
    var id = fixture.getFileName().toString().replace(".json5", "");
    var model = Identifier.fromNamespaceAndPath("servercosmetics", id);
    var owner = new Client(helper, "skin-review");
    var viewer = new Client(helper, "skin-observer");
    try {
      Files.writeString(
          fixture, "{ material: \"PAPER\", displayName: \"Test skin\", dyeable: true }");
      CustomItemRegistry.reloadItemSkins();
      String skinId = id + "_minecraft:paper";
      var defaultDye =
          CustomItemRegistry.getCosmetic(skinId).itemStack().get(DataComponents.DYED_COLOR);
      var stack = new ItemStack(Items.PAPER);
      stack.set(ITEM_MODEL, ORIGINAL);
      stack.set(DataComponents.DYED_COLOR, new DyedItemColor(0x654321));
      CustomData.update(
          DataComponents.CUSTOM_DATA, stack, tag -> tag.putString("cosmeticItemId", skinId));
      var before = stack.copy();
      owner.player.getInventory().setItem(0, stack);
      viewer.allow(true);
      var queued = viewer.pair(owner, MAINHAND);
      var hidden = viewer.decode(queued);
      var expected =
          PacketContext.supplyWithContext(
              viewer,
              () ->
                  PolymerItemUtils.getPolymerItemStack(
                      before, PacketContext.orElseThrow(), viewer.player.registryAccess()));
      helper.assertTrue(
          ItemStack.matches(expected, hidden), "Denied skin keeps Polymer conversion");
      helper.assertTrue(
          ItemStack.matches(
              before, PolymerItemUtils.getRealItemStack(hidden, viewer.player.registryAccess())),
          "Polymer metadata restores the original");
      owner.expect(queued, ORIGINAL, "Same equipment for both recipients");
      owner.expect(stack, model, "No denial leaks to unowned stacks");

      checkMenu(owner, stack, model);
      checkTracking(owner, viewer, queued, model);

      viewer.player.setItemSlot(OFFHAND, owner.player.getInventory().removeItemNoUpdate(0));
      var visible = owner.decode(owner.pair(viewer, OFFHAND));
      helper.assertValueEqual(visible.get(ITEM_MODEL), model, "New wearer has permission");
      helper.assertValueEqual(visible.get(DataComponents.DYED_COLOR), defaultDye, "Virtual dye");
      viewer.allow(false);
      var revoked = owner.decode(owner.pair(viewer, OFFHAND));
      helper.assertValueEqual(revoked.get(ITEM_MODEL), ORIGINAL, "Revoked offhand model");
      helper.assertValueEqual(
          revoked.get(DataComponents.DYED_COLOR),
          before.get(DataComponents.DYED_COLOR),
          "Original dye");
      helper.assertTrue(ItemStack.matches(before, stack), "Real item remains unchanged");
    } finally {
      owner.allow(false);
      viewer.allow(false);
      Files.deleteIfExists(fixture);
      CustomItemRegistry.reloadItemSkins();
    }
    helper.succeed();
  }

  private static void checkMenu(Client owner, ItemStack stack, Identifier model) throws Exception {
    var player = owner.player;
    var inventory = player.getInventory();
    for (int slot : new int[] {0, 1, 9, SLOT_OFFHAND}) {
      if (slot != 0) inventory.setItem(slot, stack.copy());
      owner.send(inventory.createInventoryUpdatePacket(slot));
      owner.expectSlot(slot, slot == 0 || slot == SLOT_OFFHAND ? ORIGINAL : model);
    }
    var menu = ChestMenu.oneRow(1, inventory);
    player.containerMenu = menu;
    menu.getSlot(0).set(stack.copy());
    var sync = ServerPlayer.class.getDeclaredField("containerSynchronizer");
    sync.setAccessible(true);
    menu.setSynchronizer((ContainerSynchronizer) sync.get(player));
    // Same stack in the chest, backpack, selected and unselected hotbar slots.
    for (int slot : new int[] {0, 9, 36, 37}) {
      owner.expect(
          owner.content.items().get(slot), slot == 36 ? ORIGINAL : model, "Menu slot " + slot);
    }
    menu.getSlot(38).set(stack.copy());
    menu.broadcastChanges();
    owner.expect(owner.slots.get(38), model, "Inactive hotbar update");

    var current = new ItemStack(Items.PAPER);
    current.set(
        CosmeticComponents.COSMETIC,
        new CosmeticComponent(model.getPath() + "_minecraft:paper", Optional.empty()));
    menu.getSlot(0).set(current.copy());
    inventory.setSelectedSlot(8);
    var hidden = owner.shiftClick(0, 44, owner.decode(current));
    owner.helper.assertTrue(
        ItemStack.matches(current, menu.getSlot(44).getItem()), "Shift-click into hand");
    owner.helper.assertValueEqual(
        hidden.get(ITEM_MODEL), current.get(ITEM_MODEL), "Predicted hand correction");
    owner.helper.assertValueEqual(
        owner.shiftClick(44, 0, hidden).get(ITEM_MODEL), model, "Back to chest");
    inventory.setSelectedSlot(0);
    owner.send(
        new ClientboundContainerSetSlotPacket(
            player.inventoryMenu.containerId,
            player.inventoryMenu.incrementStateId(),
            InventoryMenu.USE_ROW_SLOT_START,
            stack));
    owner.expect(
        owner.slots.get(InventoryMenu.USE_ROW_SLOT_START), ORIGINAL, "Polymer hand correction");
    player.containerMenu = player.inventoryMenu;
    inventory.setItem(SLOT_OFFHAND, ItemStack.EMPTY);
  }

  private static void checkTracking(Client owner, Client viewer, ItemStack queued, Identifier model)
      throws Exception {
    var inventory = owner.player.getInventory();
    var chunks = owner.player.level().getChunkSource();
    chunks.addEntity(owner.player);
    try {
      track(owner.player, viewer);
      var held = inventory.getSelectedItem();
      var packet =
          new ClientboundSetEquipmentPacket(owner.player.getId(), List.of(Pair.of(MAINHAND, held)));
      chunks.sendToTrackingPlayers(
          owner.player, PolymerEntityUtils.setEntityContext(packet, owner.player));
      viewer.expectHand(MAINHAND, ORIGINAL);
      viewer.expect(held, model, "Broadcast leaves the real stack renderable");
      owner.tick(viewer, 15);
      viewer.expectHand(MAINHAND, ORIGINAL);
      inventory.setSelectedSlot(1);
      owner.tick(viewer, 16);
      owner.expectSlot(0, model);
      owner.expectSlot(1, ORIGINAL);
      inventory.setSelectedSlot(3);
      owner.tick(viewer, 17);
      owner.expectSlot(1, model);
      inventory.setSelectedSlot(0);
      owner.tick(viewer, 18);

      owner.allow(true);
      owner.tick(viewer, 20);
      owner.expectSlot(0, model);
      viewer.expectHand(MAINHAND, model);
      owner.helper.assertValueEqual(
          owner.inventory.keySet(), Set.of(0), "Only refresh affected slots");
      owner.expect(queued, ORIGINAL, "Queued packet keeps the old decision");
      owner.allow(false);
      owner.tick(viewer, 40);
      owner.expectSlot(0, ORIGINAL);
      viewer.expectHand(MAINHAND, ORIGINAL);
      owner.tick(viewer, 60);
      owner.helper.assertTrue(
          owner.inventory.isEmpty() && viewer.equipment.isEmpty(), "No periodic resends");

      // Vanilla skips full equipment updates for equal stacks and hand swaps.
      owner.allow(true);
      inventory.setSelectedSlot(1);
      owner.tick(viewer, 80);
      viewer.expectHand(MAINHAND, model);
      owner.allow(false);
      inventory.setItem(SLOT_OFFHAND, inventory.removeItemNoUpdate(1));
      owner.tick(viewer, 100);
      viewer.expectHand(OFFHAND, ORIGINAL);
      owner.expectSlot(SLOT_OFFHAND, ORIGINAL);
      var inPlace = new ItemStack(Items.PAPER);
      inventory.setItem(1, inPlace);
      owner.tick(viewer, 101);
      inPlace.set(
          CosmeticComponents.COSMETIC,
          new CosmeticComponent(model.getPath() + "_minecraft:paper", Optional.empty()));
      owner.tick(viewer, 102);
      inventory.setSelectedSlot(3);
      owner.tick(viewer, 103);
      owner.expectSlot(1, model);
    } finally {
      chunks.removeEntity(owner.player);
    }
  }

  // Fake players have no chunk subscription, so register the test connection with the real tracker.
  @SuppressWarnings("unchecked")
  private static void track(ServerPlayer player, Client viewer)
      throws ReflectiveOperationException {
    var entities = ChunkMap.class.getDeclaredField("entityMap");
    entities.setAccessible(true);
    var tracker =
        ((Map<?, ?>) entities.get(player.level().getChunkSource().chunkMap)).get(player.getId());
    var viewers = tracker.getClass().getDeclaredField("seenBy");
    viewers.setAccessible(true);
    ((Set<ServerPlayerConnection>) viewers.get(tracker)).add(viewer);
  }

  private static final class Client extends ServerGamePacketListenerImpl {
    final GameTestHelper helper;
    final Map<Integer, ItemStack> inventory = new HashMap<>();
    final Map<Integer, ItemStack> slots = new HashMap<>();
    final Map<EquipmentSlot, ItemStack> equipment = new EnumMap<>(EquipmentSlot.class);
    ClientboundContainerSetContentPacket content;

    Client(GameTestHelper helper, String name) {
      this(helper, FakePlayer.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), name)));
    }

    Client(GameTestHelper helper, ServerPlayer player) {
      super(
          player.level().getServer(),
          new Connection(PacketFlow.SERVERBOUND) {
            @Override
            public PacketListener getPacketListener() {
              return player.connection;
            }
          },
          player,
          CommonListenerCookie.createInitial(player.getGameProfile(), false));
      this.helper = helper;
      player.connection = this;
    }

    @Override
    public void send(Packet<?> packet, ChannelFutureListener listener) {
      switch (packet) {
        case ClientboundContainerSetContentPacket p -> content = p;
        case ClientboundContainerSetSlotPacket p -> slots.put(p.getSlot(), p.getItem());
        case ClientboundSetPlayerInventoryPacket p -> inventory.put(p.slot(), p.contents());
        case ClientboundSetEquipmentPacket p ->
            p.getSlots().forEach(pair -> equipment.put(pair.getFirst(), pair.getSecond()));
        default -> {}
      }
    }

    void allow(boolean allowed) {
      var list = player.level().getServer().getPlayerList();
      var profile = new NameAndId(player.getGameProfile());
      if (allowed) list.op(profile, Optional.of(LevelBasedPermissionSet.OWNER), Optional.empty());
      else list.deop(profile);
    }

    void tick(Client viewer, int tick) {
      inventory.clear();
      viewer.equipment.clear();
      player.tickCount = tick;
      player.doTick();
    }

    ItemStack pair(Client wearer, EquipmentSlot slot) {
      equipment.clear();
      new ServerEntity(wearer.player.level(), wearer.player, 2, true, null)
          .sendPairingData(player, this::send);
      return equipment.get(slot);
    }

    ItemStack shiftClick(int from, int to, ItemStack predicted) {
      var menu = player.containerMenu;
      var changes = new Int2ObjectOpenHashMap<HashedStack>();
      changes.put(from, HashedStack.EMPTY);
      changes.put(
          to, (actual, hasher) -> HashedStack.create(predicted, hasher).matches(actual, hasher));
      slots.clear();
      handleContainerClick(
          new ServerboundContainerClickPacket(
              menu.containerId,
              menu.getStateId(),
              (short) from,
              (byte) 0,
              ContainerInput.QUICK_MOVE,
              changes,
              HashedStack.EMPTY));
      return decode(slots.get(to));
    }

    void expectSlot(int slot, Identifier model) {
      expect(inventory.get(slot), model, "Inventory slot " + slot);
    }

    void expectHand(EquipmentSlot slot, Identifier model) {
      expect(equipment.get(slot), model, "Equipment " + slot);
    }

    void expect(ItemStack stack, Identifier model, String label) {
      helper.assertValueEqual(decode(stack).get(ITEM_MODEL), model, label);
    }

    ItemStack decode(ItemStack stack) {
      helper.assertTrue(stack != null, "Missing packet stack");
      return PacketContext.supplyWithContext(
          this,
          () -> {
            helper.assertTrue(
                PolymerCommonUtils.getPlayer(PacketContext.orElseThrow()) == player,
                "Packet recipient");
            return CosmeticComponentGameTest.roundTripStream(
                ItemStack.STREAM_CODEC, player.registryAccess(), stack);
          });
    }
  }
}
