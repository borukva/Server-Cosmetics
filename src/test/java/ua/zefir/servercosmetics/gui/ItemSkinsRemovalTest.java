package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.*;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.NEW_NBT_KEY_CUSTOM_ITEM_ID;

import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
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

class ItemSkinsRemovalTest {
  @BeforeAll
  static void bootstrap() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    var holder = Items.NETHERITE_AXE.builtInRegistryHolder();
    if (!holder.areComponentsBound()) {
      holder.bindComponents(
          DataComponentMap.builder()
              .set(DataComponents.ITEM_MODEL, Identifier.parse("minecraft:netherite_axe"))
              .build());
    }
  }

  @Test
  void removalRestoresVanillaModelAndPreservesUnrelatedItemData() {
    var stack = skinnedAxe();
    stack.set(DataComponents.CUSTOM_NAME, Component.literal("My axe"));
    stack.set(DataComponents.DAMAGE, 17);
    stack.set(DataComponents.DYED_COLOR, new DyedItemColor(0x123456));
    var tag = stack.get(DataComponents.CUSTOM_DATA).copyTag();
    tag.putBoolean("cosmeticSkinDisabled", true);
    tag.putString("unrelated", "preserved");
    stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

    ItemSkinsGui.removeSkin(stack);

    assertFalse(
        stack.get(DataComponents.CUSTOM_DATA).copyTag().contains(NEW_NBT_KEY_CUSTOM_ITEM_ID));
    assertFalse(stack.get(DataComponents.CUSTOM_DATA).copyTag().contains("cosmeticSkinDisabled"));
    assertEquals(
        "preserved", stack.get(DataComponents.CUSTOM_DATA).copyTag().getStringOr("unrelated", ""));
    assertEquals(Identifier.parse("minecraft:netherite_axe"), stack.get(DataComponents.ITEM_MODEL));
    assertEquals("My axe", stack.get(DataComponents.CUSTOM_NAME).getString());
    assertEquals(17, stack.get(DataComponents.DAMAGE));
    assertEquals(new DyedItemColor(0x123456), stack.get(DataComponents.DYED_COLOR));
  }

  @Test
  void removingDisabledLegacySkinClearsItsSelection() {
    var stack = skinnedAxe();
    var unrelatedModel = Identifier.parse("othermod:special_axe");
    stack.set(DataComponents.ITEM_MODEL, unrelatedModel);
    var tag = stack.get(DataComponents.CUSTOM_DATA).copyTag();
    tag.remove(NEW_NBT_KEY_CUSTOM_ITEM_ID);
    tag.putString("itemSkinsID", "axe_dark_queen");
    tag.putBoolean("cosmeticSkinDisabled", true);
    stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

    ItemSkinsGui.removeSkin(stack);

    var data = stack.get(DataComponents.CUSTOM_DATA).copyTag();
    assertFalse(data.contains("itemSkinsID"));
    assertFalse(data.contains("cosmeticSkinDisabled"));
    assertEquals(unrelatedModel, stack.get(DataComponents.ITEM_MODEL));
  }

  @Test
  void unskinnedItemWithServerCosmeticsModelIsUntouched() {
    var stack = new ItemStack(Items.NETHERITE_AXE);
    stack.set(DataComponents.ITEM_MODEL, Identifier.parse("servercosmetics:axe_dark_queen"));
    var before = stack.copy();

    ItemSkinsGui.removeSkin(stack);

    assertTrue(ItemStack.matches(before, stack));
    assertNull(stack.get(DataComponents.CUSTOM_DATA));
  }

  @Test
  void removalPreservesOtherNamespacesWhenMarkerIsPresent() {
    var stack = skinnedAxe();
    stack.set(DataComponents.ITEM_MODEL, Identifier.parse("othermod:special_axe"));

    ItemSkinsGui.removeSkin(stack);

    assertFalse(
        stack.get(DataComponents.CUSTOM_DATA).copyTag().contains(NEW_NBT_KEY_CUSTOM_ITEM_ID));
    assertEquals(Identifier.parse("othermod:special_axe"), stack.get(DataComponents.ITEM_MODEL));
  }

  @Test
  void removalPreservesVanillaModelWhenMarkerIsPresent() {
    var stack = skinnedAxe();
    stack.set(DataComponents.ITEM_MODEL, Identifier.parse("minecraft:netherite_axe"));

    ItemSkinsGui.removeSkin(stack);

    assertFalse(
        stack.get(DataComponents.CUSTOM_DATA).copyTag().contains(NEW_NBT_KEY_CUSTOM_ITEM_ID));
    assertEquals(Identifier.parse("minecraft:netherite_axe"), stack.get(DataComponents.ITEM_MODEL));
  }

  @Test
  void removalResetsAnyCosmeticNamespaceModelForCurrentLegacyOrBothMarkers() {
    for (int markers = 1; markers <= 3; markers++) {
      var stack = skinnedAxe();
      stack.set(DataComponents.ITEM_MODEL, Identifier.parse("servercosmetics:unregistered_model"));
      var tag = new CompoundTag();
      if ((markers & 1) != 0) tag.putString(NEW_NBT_KEY_CUSTOM_ITEM_ID, "unknown");
      if ((markers & 2) != 0) tag.putString("itemSkinsID", "unknown");
      stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

      ItemSkinsGui.removeSkin(stack);

      assertEquals(
          Identifier.parse("minecraft:netherite_axe"), stack.get(DataComponents.ITEM_MODEL));
      var remaining = stack.get(DataComponents.CUSTOM_DATA).copyTag();
      assertFalse(remaining.contains(NEW_NBT_KEY_CUSTOM_ITEM_ID));
      assertFalse(remaining.contains("itemSkinsID"));
    }
  }

  @Test
  void removalLeavesExplicitlyMissingModelMissing() {
    var stack = skinnedAxe();
    stack.remove(DataComponents.ITEM_MODEL);

    ItemSkinsGui.removeSkin(stack);

    assertFalse(stack.has(DataComponents.ITEM_MODEL));
    assertFalse(
        stack.get(DataComponents.CUSTOM_DATA).copyTag().contains(NEW_NBT_KEY_CUSTOM_ITEM_ID));
  }

  @Test
  void removingSkinFromUnskinnedOrEmptyItemDoesNothing() {
    var stack = new ItemStack(Items.NETHERITE_AXE);
    var before = stack.copy();

    ItemSkinsGui.removeSkin(stack);
    ItemSkinsGui.removeSkin(ItemStack.EMPTY);

    assertTrue(ItemStack.matches(before, stack));
    assertNull(ItemStack.EMPTY.get(DataComponents.CUSTOM_DATA));
  }

  private static ItemStack skinnedAxe() {
    var stack = new ItemStack(Items.NETHERITE_AXE);
    stack.set(DataComponents.ITEM_MODEL, Identifier.parse("servercosmetics:axe_dark_queen"));
    var tag = new CompoundTag();
    tag.putString(NEW_NBT_KEY_CUSTOM_ITEM_ID, "axe_dark_queen_minecraft:netherite_axe");
    stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    return stack;
  }
}
