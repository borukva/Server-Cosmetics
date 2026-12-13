package ua.zefir.servercosmetics.mixin;

import com.mojang.datafixers.util.Pair;
import eu.pb4.polymer.core.api.entity.PolymerEntityUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ua.zefir.servercosmetics.cosmetic.ArmorCosmetic;
import ua.zefir.servercosmetics.cosmetic.BodyCosmetic;
import ua.zefir.servercosmetics.cosmetic.Cosmetic;
import ua.zefir.servercosmetics.cosmetic.CosmeticHolder;
import ua.zefir.servercosmetics.cosmetic.GuiStateHolder;
import ua.zefir.servercosmetics.cosmetic.ItemSkinPacketStack;
import ua.zefir.servercosmetics.data.CosmeticComponents;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.data.SortMode;
import ua.zefir.servercosmetics.gui.filters.CosmeticTypeFilter;
import ua.zefir.servercosmetics.util.Utils;

@SuppressWarnings("AddedMixinMembersNamePattern")
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerEntityMixin_cosmetics implements CosmeticHolder, GuiStateHolder {
  @Unique private final List<Cosmetic> cosmeticsList = new ArrayList<>();
  @Unique private int lastSelectedSlot = -1;
  @Unique private Object lastMainSkin;
  @Unique private Object lastOffSkin;
  @Unique private boolean mainHandHidden;
  @Unique private boolean offHandHidden;

  @Unique private String guiSelectedSlotKey = null;
  @Unique private int guiCurrentPage = 0;
  @Unique private SortMode guiSortMode = SortMode.DEFAULT;
  @Unique private CosmeticTypeFilter guiTypeFilter = CosmeticTypeFilter.ALL;
  @Unique private boolean guiAvailableOnly = true;

  @Inject(method = "<init>", at = @At("TAIL"))
  private void init(CallbackInfo ci) {
    ServerPlayer player = (ServerPlayer) (Object) this;

    cosmeticsList.addAll(
        List.of(
            new BodyCosmetic(player, ItemType.BODY_COSMETIC),
            new ArmorCosmetic(player, ItemType.HAT),
            new ArmorCosmetic(player, ItemType.CHESTPLATE),
            new ArmorCosmetic(player, ItemType.LEGGINGS),
            new ArmorCosmetic(player, ItemType.BOOTS)));
  }

  @Inject(method = "doTick", at = @At("TAIL"))
  private void tickCosmetics(CallbackInfo ci) {
    refreshHandSkins((ServerPlayer) (Object) this);
    tickArmor();
  }

  @Unique
  private void refreshHandSkins(ServerPlayer player) {
    var inventory = player.getInventory();
    int selected = inventory.getSelectedSlot();
    var main = skinSource(player.getMainHandItem());
    var off = skinSource(player.getOffhandItem());
    boolean switched = selected != lastSelectedSlot;
    if (!switched && main == lastMainSkin && off == lastOffSkin && player.tickCount % 20 != 0)
      return;

    boolean hideMain =
        main != null && ItemSkinPacketStack.shouldHide(player, player.getMainHandItem());
    boolean hideOff =
        off != null && ItemSkinPacketStack.shouldHide(player, player.getOffhandItem());
    if (switched && lastSelectedSlot >= 0 && mainHandHidden) {
      player.connection.send(inventory.createInventoryUpdatePacket(lastSelectedSlot));
    }
    if (visibilityChanged(main, hideMain)) {
      refreshHand(player, EquipmentSlot.MAINHAND, selected);
    } else if (switched && lastSelectedSlot >= 0 && hideMain) {
      player.connection.send(inventory.createInventoryUpdatePacket(selected));
    }
    if (visibilityChanged(off, hideOff)) {
      refreshHand(player, EquipmentSlot.OFFHAND, Inventory.SLOT_OFFHAND);
    }
    lastSelectedSlot = selected;
    lastMainSkin = main;
    lastOffSkin = off;
    mainHandHidden = hideMain;
    offHandHidden = hideOff;
  }

  @Unique
  private boolean visibilityChanged(Object skin, boolean hidden) {
    // Vanilla reuses the client's old models for equal stacks and hand swaps.
    if (skin == null) return false;
    if (Objects.equals(skin, lastMainSkin)) return hidden != mainHandHidden;
    return Objects.equals(skin, lastOffSkin) && hidden != offHandHidden;
  }

  @Unique
  private static Object skinSource(ItemStack stack) {
    var skin = stack.get(CosmeticComponents.COSMETIC);
    return skin != null ? skin : stack.get(DataComponents.CUSTOM_DATA);
  }

  @Unique
  private static void refreshHand(ServerPlayer player, EquipmentSlot hand, int slot) {
    player.connection.send(player.getInventory().createInventoryUpdatePacket(slot));
    var packet =
        new ClientboundSetEquipmentPacket(
            player.getId(), List.of(Pair.of(hand, player.getItemBySlot(hand).copy())));
    player
        .level()
        .getChunkSource()
        .sendToTrackingPlayers(player, PolymerEntityUtils.setEntityContext(packet, player));
  }

  @Inject(method = "restoreFrom", at = @At("TAIL"))
  private void onRespawn(ServerPlayer oldPlayer, boolean alive, CallbackInfo ci) {
    ((CosmeticHolder) oldPlayer).removeCosmetics();

    this.initCosmetics();
  }

  @Inject(method = "triggerDimensionChangeTriggers", at = @At("TAIL"))
  private void onDimensionChange(ServerLevel origin, CallbackInfo ci) {
    this.initCosmetics();
  }

  @Override
  public void tickArmor() {
    cosmeticsList.forEach(Cosmetic::tick);
  }

  @Override
  public void initCosmetics() {
    ServerPlayer player = (ServerPlayer) (Object) this;
    if (player.level() != null) {
      player.level().getServer().execute(() -> cosmeticsList.forEach(Cosmetic::init));
    } else {
      cosmeticsList.forEach(Cosmetic::init);
    }
  }

  @Override
  public void removeCosmetics() {
    cosmeticsList.forEach(Cosmetic::onUnload);
  }

  @Override
  public List<Cosmetic> getCosmeticsList() {
    return cosmeticsList;
  }

  @Override
  public Cosmetic getCosmeticFor(ItemType itemType) {

    for (Cosmetic cosmetic : cosmeticsList) {
      if (cosmetic.getItemType() == Utils.getRealEquipedItemType(itemType)) {
        return cosmetic;
      }
    }
    throw new IllegalArgumentException("No cosmetic found for the type: " + itemType);
  }

  @Override
  public String getGuiSelectedSlotKey() {
    return guiSelectedSlotKey;
  }

  @Override
  public void setGuiSelectedSlotKey(String key) {
    this.guiSelectedSlotKey = key;
  }

  @Override
  public int getGuiCurrentPage() {
    return guiCurrentPage;
  }

  @Override
  public void setGuiCurrentPage(int page) {
    this.guiCurrentPage = page;
  }

  @Override
  public SortMode getGuiSortMode() {
    return guiSortMode;
  }

  @Override
  public void setGuiSortMode(SortMode mode) {
    this.guiSortMode = mode;
  }

  @Override
  public CosmeticTypeFilter getGuiTypeFilter() {
    return guiTypeFilter;
  }

  @Override
  public void setGuiTypeFilter(CosmeticTypeFilter filter) {
    this.guiTypeFilter = filter;
  }

  @Override
  public boolean isGuiAvailableOnly() {
    return guiAvailableOnly;
  }

  @Override
  public void setGuiAvailableOnly(boolean availableOnly) {
    this.guiAvailableOnly = availableOnly;
  }
}
