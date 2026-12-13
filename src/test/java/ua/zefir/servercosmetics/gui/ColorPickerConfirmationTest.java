package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.TestEnvironment;

class ColorPickerConfirmationTest {
  @BeforeAll
  static void bootstrap() {
    TestEnvironment.bootstrap();
    TestEnvironment.bindEmptyComponents(Items.PAPER);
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

  private static ItemStack stack(int color) {
    var stack = new ItemStack(Items.PAPER);
    stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
    stack.set(DataComponents.CUSTOM_NAME, Component.literal("Custom name"));
    return stack;
  }
}
