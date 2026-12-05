package ua.zefir.servercosmetics.gui.paperdoll;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Path;
import java.util.List;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig;
import ua.zefir.servercosmetics.datafixer.NbtDataFixer;

class PresetSlotHandlerTest {
  @BeforeAll
  static void bootstrapMinecraft() {
    if (net.fabricmc.loader.impl.launch.FabricLauncherBase.getLauncher() == null)
      new net.fabricmc.loader.impl.launch.knot.Knot(net.fabricmc.api.EnvType.SERVER);
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    // Unit tests do not load the datapacks that bind item component prototypes in 26.2.
    var helmet =
        BuiltInRegistries.ITEM.get(Identifier.withDefaultNamespace("leather_helmet")).orElseThrow();
    if (!helmet.areComponentsBound()) {
      helmet.bindComponents(DataComponentMap.EMPTY);
    }
  }

  @Test
  void presetLoreShowsCosmeticsThenBlankLineThenActions() throws Exception {
    var configDir = FabricLoaderImpl.class.getDeclaredField("configDir");
    configDir.setAccessible(true);
    configDir.set(FabricLoaderImpl.INSTANCE, Path.of("build", "test-config"));
    CosmeticsGuiConfig config = new CosmeticsGuiConfig();
    config.messages.presetSlotNone = "<dark_gray>${slot}: None";
    config.messages.presetLoad = "&7Left-click to load";
    config.messages.presetReset = "&7Shift+Left-click to reset";
    config.messages.presetOverwrite = "&7Right-click to overwrite";
    config.messages.initialize();
    var slot = new CosmeticsGuiConfig.EquipmentSlot();
    slot.displayName = "Hat";
    assertEquals(
        List.of(
            "Hat: None",
            "",
            "Left-click to load",
            "Shift+Left-click to reset",
            "Right-click to overwrite"),
        PresetSlotHandler.buildPresetLore(",hat", List.of(slot), config).stream()
            .map(Component::getString)
            .toList());
  }

  @Test
  void restoresSavedDyeWithoutChangingRegistryTemplate() {
    ItemStack equipped = cosmetic();
    equipped.set(DataComponents.DYED_COLOR, new DyedItemColor(0x123456));

    var saved = PresetSlotHandler.snapshot(equipped);
    var loaded =
        PresetCodec.decodeCosmetics(PresetCodec.encodeCosmetics(List.of(saved))).getFirst();
    ItemStack template = cosmetic();
    template.set(DataComponents.DYED_COLOR, new DyedItemColor(0xFFFFFF));
    ItemStack restored = PresetSlotHandler.restore(template, loaded);

    assertEquals("hat", loaded.id());
    assertEquals(new DyedItemColor(0x123456), restored.get(DataComponents.DYED_COLOR));
    assertEquals(new DyedItemColor(0xFFFFFF), template.get(DataComponents.DYED_COLOR));
  }

  @Test
  void legacyPresetKeepsRegistryDefaultColor() {
    ItemStack template = cosmetic();
    template.set(DataComponents.DYED_COLOR, new DyedItemColor(0xABCDEF));
    var saved = PresetCodec.decodeCosmetics("hat").getFirst();

    assertEquals(
        new DyedItemColor(0xABCDEF),
        PresetSlotHandler.restore(template, saved).get(DataComponents.DYED_COLOR));
  }

  @Test
  void snapshotsEmptyAndUndyedSlotsWithoutAColor() {
    assertEquals(new PresetCodec.Cosmetic("", null), PresetSlotHandler.snapshot(ItemStack.EMPTY));
    assertEquals(new PresetCodec.Cosmetic("hat", null), PresetSlotHandler.snapshot(cosmetic()));
    assertNull(
        PresetSlotHandler.restore(cosmetic(), new PresetCodec.Cosmetic("hat", null))
            .get(DataComponents.DYED_COLOR));
  }

  private static ItemStack cosmetic() {
    ItemStack stack = new ItemStack(Items.LEATHER_HELMET);
    CompoundTag tag = new CompoundTag();
    tag.putString(NbtDataFixer.NEW_NBT_KEY_CUSTOM_ITEM_ID, "hat");
    stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    return stack;
  }
}
