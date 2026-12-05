package ua.zefir.servercosmetics.data;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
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
import net.minecraft.world.item.component.CustomModelData;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.util.Utils;

class ItemSkinRenderingTest {
  private static final String SKIN_ID = "test_rendering_skin_minecraft:paper";
  private static final Identifier SKIN_MODEL =
      Identifier.parse("servercosmetics:test_rendering_skin");
  private static CustomItemCatalog catalog;

  @BeforeAll
  static void registerSkin() throws ReflectiveOperationException {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    var holder = Items.PAPER.builtInRegistryHolder();
    if (!holder.areComponentsBound()) {
      holder.bindComponents(DataComponentMap.EMPTY);
    }

    var field = CustomItemRegistry.class.getDeclaredField("catalog");
    field.setAccessible(true);
    catalog = (CustomItemCatalog) field.get(null);
    var template = new ItemStack(Items.PAPER);
    template.set(DataComponents.ITEM_MODEL, SKIN_MODEL);
    catalog.add(
        new CustomItemEntry(
            SKIN_ID,
            "test.skin",
            Component.literal("Skin"),
            () -> template,
            ItemType.ITEM_SKIN,
            "minecraft:paper",
            0,
            null,
            false,
            null));
  }

  @AfterAll
  static void unregisterSkin() {
    if (catalog != null) {
      catalog.removeIf(entry -> entry.id().equals(SKIN_ID));
    }
  }

  @Test
  void disabledLegacySkinRestoresBaseModelOnlyInClientCopy() {
    var stack = disabledStack();
    stack.set(DataComponents.ITEM_MODEL, SKIN_MODEL);

    var rendered = Utils.filterItemStack(stack);

    assertEquals(
        stack.getPrototype().get(DataComponents.ITEM_MODEL),
        rendered.get(DataComponents.ITEM_MODEL));
    assertEquals(SKIN_MODEL, stack.get(DataComponents.ITEM_MODEL));
    assertEquals(
        "test_rendering_skin",
        stack.get(DataComponents.CUSTOM_DATA).copyTag().getStringOr("itemSkinsID", ""));
  }

  @Test
  void disabledSkinLeavesUnrelatedModelAlone() {
    var stack = disabledStack();
    var otherModel = Identifier.parse("othermod:paper");
    stack.set(DataComponents.ITEM_MODEL, otherModel);

    assertEquals(otherModel, Utils.filterItemStack(stack).get(DataComponents.ITEM_MODEL));
  }

  @Test
  void disabledSkinPreservesCustomModelDataWithoutKnownOwnership() {
    var stack = disabledStack();
    var otherModelData =
        new CustomModelData(List.of(500f), List.of(), List.of("othermod"), List.of());
    stack.set(DataComponents.CUSTOM_MODEL_DATA, otherModelData);

    assertEquals(
        otherModelData, Utils.filterItemStack(stack).get(DataComponents.CUSTOM_MODEL_DATA));
  }

  @Test
  void clearingDisabledStateRendersTheSavedSkinAgain() {
    var stack = disabledStack();
    CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove("cosmeticSkinDisabled"));

    assertEquals(SKIN_MODEL, Utils.filterItemStack(stack).get(DataComponents.ITEM_MODEL));
  }

  @Test
  void renderingAnActiveLegacySkinMigratesItsIdAndPreservesUnrelatedModelData() {
    var stack = disabledStack();
    CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove("cosmeticSkinDisabled"));
    var otherModelData =
        new CustomModelData(List.of(500f), List.of(), List.of("othermod"), List.of());
    stack.set(DataComponents.CUSTOM_MODEL_DATA, otherModelData);

    var rendered = Utils.filterItemStack(stack);
    var renderedTag = rendered.get(DataComponents.CUSTOM_DATA).copyTag();

    assertFalse(renderedTag.contains("itemSkinsID"));
    assertEquals("test_rendering_skin", renderedTag.getStringOr("cosmeticItemId", ""));
    assertEquals(otherModelData, rendered.get(DataComponents.CUSTOM_MODEL_DATA));
  }

  private static ItemStack disabledStack() {
    var stack = new ItemStack(Items.PAPER);
    var tag = new CompoundTag();
    tag.putString("itemSkinsID", "test_rendering_skin");
    tag.putBoolean("cosmeticSkinDisabled", true);
    stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    return stack;
  }
}
