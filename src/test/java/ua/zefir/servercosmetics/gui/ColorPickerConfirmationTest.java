package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.*;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.NEW_NBT_KEY_CUSTOM_ITEM_ID;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.data.CustomItemEntry;

class ColorPickerConfirmationTest {
  @BeforeAll
  static void bootstrap() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    var holder = Items.PAPER.builtInRegistryHolder();
    if (!holder.areComponentsBound()) holder.bindComponents(DataComponentMap.EMPTY);
  }

  @Test
  void equippedConfirmationPreservesMetadataAndDoesNotMutateTheCurrentItem() {
    var equipped = stack(0x123456);
    var original = equipped.copy();
    var colored = equipped.copy();
    colored.set(DataComponents.DYED_COLOR, new DyedItemColor(0xABCDEF));
    var confirmed = ColorPickerComponent.prepareEquippedColor(original, equipped, colored);
    assertNotSame(colored, confirmed);
    assertEquals(0xABCDEF, confirmed.get(DataComponents.DYED_COLOR).rgb());
    assertEquals("Custom name", confirmed.get(DataComponents.CUSTOM_NAME).getString());
    assertTrue(ItemStack.matches(original, equipped));
  }

  @Test
  void equippedConfirmationRejectsChangedOrMissingEquipment() {
    var original = stack(0x123456);
    for (var current : List.of(stack(0xFFFFFF), ItemStack.EMPTY)) {
      assertTrue(
          ColorPickerComponent.prepareEquippedColor(original, current, stack(0xABCDEF)).isEmpty());
    }
  }

  @Test
  void itemSkinConfirmationMutatesOnlyTheLiveTargetAndKeepsTheTemplateUnchanged() {
    var target = stack(0x123456);
    target.set(DataComponents.DAMAGE, 17);
    var original = target.copy();
    var template = stack(0xFFFFFF);
    var entry = entry(template);
    var colored = template.copy();
    colored.set(DataComponents.DYED_COLOR, new DyedItemColor(0xABCDEF));
    assertTrue(ColorPickerComponent.applyItemSkinColor(target, original, target, entry, colored));
    assertEquals(
        "skin",
        target
            .get(DataComponents.CUSTOM_DATA)
            .copyTag()
            .getStringOr(NEW_NBT_KEY_CUSTOM_ITEM_ID, ""));
    assertEquals(0xABCDEF, target.get(DataComponents.DYED_COLOR).rgb());
    assertEquals(17, target.get(DataComponents.DAMAGE));
    assertEquals(0xFFFFFF, template.get(DataComponents.DYED_COLOR).rgb());
    assertFalse(ColorPickerComponent.applyItemSkinColor(target, original, target, entry, colored));
  }

  @Test
  void itemSkinConfirmationRejectsReplacedChangedCountOrMissingTargets() {
    var target = stack(0x123456);
    var original = target.copy();
    var colored = stack(0xABCDEF);
    var entry = entry(colored);
    assertFalse(
        ColorPickerComponent.applyItemSkinColor(target, original, target.copy(), entry, colored));
    assertFalse(
        ColorPickerComponent.applyItemSkinColor(target, original, ItemStack.EMPTY, entry, colored));
    target.setCount(2);
    assertFalse(ColorPickerComponent.applyItemSkinColor(target, original, target, entry, colored));
    assertNull(target.get(DataComponents.CUSTOM_DATA));
    assertEquals(0x123456, target.get(DataComponents.DYED_COLOR).rgb());
  }

  private static CustomItemEntry entry(ItemStack template) {
    return new CustomItemEntry(
        "skin", "", Component.literal("Skin"), () -> template, null, "paper", 0, null, true, null);
  }

  private static ItemStack stack(int color) {
    var stack = new ItemStack(Items.PAPER);
    stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
    stack.set(DataComponents.CUSTOM_NAME, Component.literal("Custom name"));
    return stack;
  }
}
