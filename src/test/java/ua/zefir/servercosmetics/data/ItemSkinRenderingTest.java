package ua.zefir.servercosmetics.data;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.DyedItemColor;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.TestEnvironment;
import ua.zefir.servercosmetics.TestItems;
import ua.zefir.servercosmetics.util.Utils;

class ItemSkinRenderingTest {
  private static final String SKIN_ID = "test_rendering_skin_minecraft:paper";
  private static final Identifier SKIN_MODEL =
      Identifier.parse("servercosmetics:test_rendering_skin");
  private static AutoCloseable registration;

  @BeforeAll
  static void registerSkin() throws ReflectiveOperationException {
    TestEnvironment.bootstrap();
    TestEnvironment.bindEmptyComponents(Items.PAPER);

    var template = new ItemStack(Items.PAPER);
    template.set(DataComponents.ITEM_MODEL, SKIN_MODEL);
    template.set(DataComponents.DYED_COLOR, new DyedItemColor(0xABCDEF));
    registration =
        TestCosmetics.register(
            new CustomItemEntry(
                SKIN_ID,
                "test.skin",
                Component.literal("Skin"),
                () -> template,
                ItemType.ITEM_SKIN,
                "minecraft:paper",
                0,
                true,
                null));
  }

  @AfterAll
  static void unregisterSkin() throws Exception {
    if (registration != null) registration.close();
  }

  @Test
  void componentSelectionRendersWithoutLegacyCustomData() {
    var stack = TestItems.decorated(Items.PAPER);
    stack.set(CosmeticComponents.COSMETIC, new CosmeticComponent(SKIN_ID, Optional.of(0x001234)));
    var before = stack.copy();
    var rendered = Utils.filterItemStack(stack, stack, null);
    assertTrue(ItemStack.matches(before, stack));
    var expected = before.copy();
    expected.set(DataComponents.ITEM_MODEL, SKIN_MODEL);
    expected.set(DataComponents.EQUIPPABLE, null);
    expected.set(DataComponents.DYED_COLOR, new DyedItemColor(0x001234));
    assertTrue(ItemStack.matches(expected, rendered));
  }

  @Test
  void cosmeticItemIdTakesPrecedenceOverOlderKey() {
    var stack = legacyStack();
    CustomData.update(
        DataComponents.CUSTOM_DATA,
        stack,
        tag -> {
          tag.putString("itemSkinsID", "unknown");
          tag.putString("cosmeticItemId", SKIN_ID);
        });
    stack.set(DataComponents.DYED_COLOR, new DyedItemColor(0x987654));
    var before = stack.copy();
    var rendered = Utils.filterItemStack(stack, stack, null);
    assertEquals(SKIN_MODEL, rendered.get(DataComponents.ITEM_MODEL));
    assertEquals(0xABCDEF, rendered.get(DataComponents.DYED_COLOR).rgb());
    assertTrue(ItemStack.matches(before, stack));
  }

  @Test
  void plainIdUsesConfiguredSkinColorWithoutBorrowingTheOriginalDye() {
    var stack = legacyStack();
    stack.set(DataComponents.DYED_COLOR, new DyedItemColor(0x987654));
    assertEquals(
        0xABCDEF, Utils.filterItemStack(stack, stack, null).get(DataComponents.DYED_COLOR).rgb());
    assertEquals(0x987654, stack.get(DataComponents.DYED_COLOR).rgb());
  }

  @Test
  void unknownSkinLeavesOriginalModelAndDataAlone() {
    var stack = legacyStack();
    CustomData.update(
        DataComponents.CUSTOM_DATA, stack, tag -> tag.putString("itemSkinsID", "unknown"));
    var otherModel = Identifier.parse("othermod:paper");
    stack.set(DataComponents.ITEM_MODEL, otherModel);

    var before = stack.copy();
    assertEquals(otherModel, Utils.filterItemStack(stack, stack, null).get(DataComponents.ITEM_MODEL));
    assertTrue(ItemStack.matches(before, stack));
  }

  @Test
  void legacySkinRendersWithoutMigratingOrRemovingForeignModelData() {
    var stack = legacyStack();
    stack.set(DataComponents.ITEM_MODEL, Identifier.parse("othermod:paper"));
    var otherModelData =
        new CustomModelData(List.of(500f), List.of(), List.of("othermod"), List.of());
    stack.set(DataComponents.CUSTOM_MODEL_DATA, otherModelData);
    CustomData.update(
        DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean("cosmeticSkinDisabled", true));
    var before = stack.copy();

    var rendered = Utils.filterItemStack(stack, stack, null);
    var renderedTag = rendered.get(DataComponents.CUSTOM_DATA).copyTag();

    assertEquals(SKIN_MODEL, rendered.get(DataComponents.ITEM_MODEL));
    assertEquals("test_rendering_skin", renderedTag.getStringOr("itemSkinsID", ""));
    assertFalse(renderedTag.contains("cosmeticItemId"));
    assertFalse(rendered.has(CosmeticComponents.COSMETIC));
    assertEquals(otherModelData, rendered.get(DataComponents.CUSTOM_MODEL_DATA));
    assertTrue(ItemStack.matches(before, stack));
  }

  private static ItemStack legacyStack() {
    var stack = new ItemStack(Items.PAPER);
    var tag = new CompoundTag();
    tag.putString("itemSkinsID", "test_rendering_skin");
    stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    return stack;
  }
}
