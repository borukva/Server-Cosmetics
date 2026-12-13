package ua.zefir.servercosmetics.gui.actions;

import static org.junit.jupiter.api.Assertions.*;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.NEW_NBT_KEY_CUSTOM_ITEM_ID;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.Equippable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ua.zefir.servercosmetics.TestEnvironment;
import ua.zefir.servercosmetics.TestItems;
import ua.zefir.servercosmetics.data.CosmeticComponent;
import ua.zefir.servercosmetics.data.CosmeticComponents;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.ItemType;

class ApplySkinActionTest {
  @BeforeAll
  static void bootstrap() {
    TestEnvironment.bootstrap();
    TestEnvironment.bindEmptyComponents(Items.PAPER);
  }

  @ParameterizedTest
  @CsvSource({"false,false", "false,true", "true,false", "true,true"})
  void applyingOrRecoloringChangesOnlySelection(boolean recolor, boolean originallyDyed) {
    var target = TestItems.decorated(Items.PAPER);
    if (!originallyDyed) target.remove(DataComponents.DYED_COLOR);
    CustomData.update(
        DataComponents.CUSTOM_DATA,
        target,
        tag -> tag.putString(NEW_NBT_KEY_CUSTOM_ITEM_ID, "old_skin"));
    var expected = target.copy();
    CustomData.update(
        DataComponents.CUSTOM_DATA, expected, tag -> tag.remove(NEW_NBT_KEY_CUSTOM_ITEM_ID));
    expected.set(
        CosmeticComponents.COSMETIC,
        new CosmeticComponent("new_skin", recolor ? Optional.of(0x3498DB) : Optional.empty()));
    var template = new ItemStack(Items.PAPER);
    template.set(DataComponents.CUSTOM_NAME, Component.literal("Different template"));
    template.set(DataComponents.ITEM_MODEL, Identifier.parse("servercosmetics:template"));
    template.set(
        DataComponents.CUSTOM_MODEL_DATA,
        new CustomModelData(List.of(99f), List.of(false), List.of("skin"), List.of(0x3498DB)));
    template.set(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.CHEST).build());
    template.set(DataComponents.DAMAGE, 3);
    template.set(DataComponents.DYED_COLOR, new DyedItemColor(0x3498DB));
    var beforeTemplate = template.copy();

    ApplySkinAction.applySkin(target, entry(template), recolor ? template : null);

    assertTrue(ItemStack.matches(expected, target), "Only cosmetic selection data may change");
    assertTrue(ItemStack.matches(beforeTemplate, template), "The skin template must not change");
  }

  @Test
  void emptyTargetDoesNotApplySkinOrRefreshSelection() {
    new ApplySkinAction(ItemStack.EMPTY).execute(null, entry(ItemStack.EMPTY), null);
    assertFalse(ItemStack.EMPTY.has(CosmeticComponents.COSMETIC));
  }

  @Test
  void coloredSkinDoesNotAddAnOriginalDyeComponent() {
    var target = new ItemStack(Items.PAPER);
    var colored = new ItemStack(Items.PAPER);
    colored.set(DataComponents.DYED_COLOR, new DyedItemColor(0xFF00000A));
    ApplySkinAction.applySkin(target, entry(colored), colored);
    assertFalse(target.has(DataComponents.DYED_COLOR));
    assertEquals(
        new CosmeticComponent("new_skin", Optional.of(0x00000A)),
        target.get(CosmeticComponents.COSMETIC));
    assertFalse(
        target.has(DataComponents.CUSTOM_DATA), "New writes must not create legacy custom data");
  }

  private static CustomItemEntry entry(ItemStack stack) {
    return new CustomItemEntry(
        "new_skin",
        "",
        Component.literal("Skin"),
        () -> stack,
        ItemType.ITEM_SKIN,
        "minecraft:paper",
        0,
        null,
        true,
        null);
  }
}
