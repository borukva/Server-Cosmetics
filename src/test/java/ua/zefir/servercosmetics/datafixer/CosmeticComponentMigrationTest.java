package ua.zefir.servercosmetics.datafixer;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import ua.zefir.servercosmetics.TestEnvironment;
import ua.zefir.servercosmetics.TestItems;
import ua.zefir.servercosmetics.data.CosmeticComponent;
import ua.zefir.servercosmetics.data.CosmeticComponents;

class CosmeticComponentMigrationTest {
  @BeforeAll
  static void bootstrap() {
    TestEnvironment.bootstrap();
    TestEnvironment.bindEmptyComponents(Items.PAPER);
  }

  @ParameterizedTest
  @CsvSource({"cosmeticItemId,removed_skin_minecraft:paper", "itemSkinsID,old_skin"})
  void migrationPreservesEverythingExceptTransferredIds(String key, String id) {
    var stack = TestItems.decorated(Items.PAPER);
    CustomData.update(
        DataComponents.CUSTOM_DATA,
        stack,
        tag -> {
          tag.putString(key, id);
          tag.putBoolean("cosmeticSkinDisabled", true);
        });
    var before = stack.copy();
    var expected = before.copy();
    var component = new CosmeticComponent(id, Optional.empty());
    expected.set(CosmeticComponents.COSMETIC, component);
    CustomData.update(DataComponents.CUSTOM_DATA, expected, tag -> tag.remove(key));

    assertEquals(component, NbtDataFixer.readCosmeticComponent(stack));
    assertTrue(ItemStack.matches(before, stack), "Compatibility read must not mutate");
    assertTrue(NbtDataFixer.migrateCosmeticComponent(stack));
    assertTrue(
        ItemStack.matches(expected, stack), "Original components and disabled tag must survive");
    assertFalse(NbtDataFixer.migrateCosmeticComponent(stack), "Migration must be idempotent");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " "})
  void malformedCurrentIdDoesNotFallbackOrLoseData(String invalid) {
    var stack = TestItems.decorated(Items.PAPER);
    CustomData.update(
        DataComponents.CUSTOM_DATA,
        stack,
        tag -> {
          tag.putString("cosmeticItemId", invalid);
          tag.putString("itemSkinsID", "valid_legacy");
        });
    var before = stack.copy();
    assertNull(NbtDataFixer.readCosmeticComponent(stack));
    assertFalse(NbtDataFixer.migrateCosmeticComponent(stack));
    assertTrue(ItemStack.matches(before, stack));
  }

  @Test
  void wrongNbtTypeDoesNotBecomeAnUnknownId() {
    var stack = new ItemStack(Items.PAPER);
    CustomData.update(
        DataComponents.CUSTOM_DATA,
        stack,
        tag -> {
          tag.putInt("cosmeticItemId", 42);
          tag.putString("itemSkinsID", "legacy");
        });
    var before = stack.copy();
    assertNull(NbtDataFixer.readCosmeticComponent(stack));
    assertFalse(NbtDataFixer.migrateCosmeticComponent(stack));
    assertTrue(ItemStack.matches(before, stack));
  }

  @Test
  void newComponentWinsWithoutDiscardingConflictingLegacyData() {
    var stack = new ItemStack(Items.PAPER);
    var component = new CosmeticComponent("new", Optional.of(0));
    stack.set(CosmeticComponents.COSMETIC, component);
    CustomData.update(
        DataComponents.CUSTOM_DATA, stack, tag -> tag.putString("cosmeticItemId", "old"));
    var before = stack.copy();
    assertEquals(component, NbtDataFixer.readCosmeticComponent(stack));
    assertFalse(NbtDataFixer.migrateCosmeticComponent(stack));
    assertTrue(ItemStack.matches(before, stack));
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void onlyEquivalentLegacyIdsAreRemoved(boolean equivalent) {
    var stack = new ItemStack(Items.PAPER);
    CustomData.update(
        DataComponents.CUSTOM_DATA,
        stack,
        tag -> {
          tag.putString("cosmeticItemId", "skin");
          tag.putString("itemSkinsID", equivalent ? "skin" : "different");
        });
    assertTrue(NbtDataFixer.migrateCosmeticComponent(stack));
    assertEquals(
        new CosmeticComponent("skin", Optional.empty()), stack.get(CosmeticComponents.COSMETIC));
    var tag = stack.get(DataComponents.CUSTOM_DATA).copyTag();
    assertEquals(!equivalent, tag.contains("itemSkinsID"));
    assertEquals(!equivalent, tag.contains("cosmeticItemId"));
  }

  @Test
  void disabledFlagAloneDoesNotCreateCosmeticData() {
    var stack = TestItems.decorated(Items.PAPER);
    CustomData.update(
        DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean("cosmeticSkinDisabled", true));
    var before = stack.copy();
    assertNull(NbtDataFixer.readCosmeticComponent(stack));
    assertFalse(NbtDataFixer.migrateCosmeticComponent(stack));
    assertTrue(ItemStack.matches(before, stack));
  }
}
