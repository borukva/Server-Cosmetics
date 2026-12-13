package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.*;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.NEW_NBT_KEY_CUSTOM_ITEM_ID;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.OLD_NBT_KEY_ITEM_SKIN_ID;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import ua.zefir.servercosmetics.TestEnvironment;
import ua.zefir.servercosmetics.TestItems;
import ua.zefir.servercosmetics.data.CosmeticComponent;
import ua.zefir.servercosmetics.data.CosmeticComponents;

class ItemSkinsRemovalTest {
  private enum Marker {
    COMPONENT,
    CURRENT_NBT,
    LEGACY_NBT
  }

  @BeforeAll
  static void bootstrap() {
    TestEnvironment.bootstrap();
    TestEnvironment.bindEmptyComponents(Items.NETHERITE_AXE);
  }

  @ParameterizedTest
  @MethodSource("skinVariants")
  void removalChangesOnlySelectionMarkers(String model, Set<Marker> markers, boolean dyed) {
    var stack = TestItems.decorated(Items.NETHERITE_AXE);
    if (model == null) stack.remove(DataComponents.ITEM_MODEL);
    else stack.set(DataComponents.ITEM_MODEL, Identifier.parse(model));
    if (!dyed) stack.remove(DataComponents.DYED_COLOR);
    var expected = stack.copy();
    if (markers.contains(Marker.COMPONENT)) {
      stack.set(
          CosmeticComponents.COSMETIC, new CosmeticComponent("unknown", Optional.of(0xAABBCC)));
    }
    CustomData.update(
        DataComponents.CUSTOM_DATA,
        stack,
        tag -> {
          if (markers.contains(Marker.CURRENT_NBT)) {
            tag.putString(NEW_NBT_KEY_CUSTOM_ITEM_ID, "current");
          }
          if (markers.contains(Marker.LEGACY_NBT))
            tag.putString(OLD_NBT_KEY_ITEM_SKIN_ID, "legacy");
        });

    ItemSkinsGui.removeSkin(stack);

    assertTrue(ItemStack.matches(expected, stack), "Only skin selection markers may be removed");
  }

  static Stream<Arguments> skinVariants() {
    var combinations =
        List.of(
            Set.of(Marker.COMPONENT),
            Set.of(Marker.CURRENT_NBT),
            Set.of(Marker.LEGACY_NBT),
            Set.of(Marker.COMPONENT, Marker.CURRENT_NBT),
            Set.of(Marker.COMPONENT, Marker.LEGACY_NBT),
            Set.of(Marker.CURRENT_NBT, Marker.LEGACY_NBT),
            Set.of(Marker.COMPONENT, Marker.CURRENT_NBT, Marker.LEGACY_NBT));
    var matrix =
        Stream.of(
                "othermod:special_axe",
                "minecraft:netherite_axe",
                "servercosmetics:axe_dark_queen",
                "servercosmetics:unregistered_model",
                null)
            .flatMap(
                model ->
                    combinations.stream()
                        .map(
                            markers ->
                                Arguments.of(
                                    model, markers, !markers.equals(Set.of(Marker.LEGACY_NBT)))));
    return Stream.concat(
        matrix,
        Stream.of(
            Arguments.of(
                "servercosmetics:unregistered_model",
                Set.of(Marker.CURRENT_NBT, Marker.LEGACY_NBT),
                false)));
  }

  @Test
  void malformedSelectionDataIsNotDeletedByRemoval() {
    var stack = TestItems.decorated(Items.NETHERITE_AXE);
    CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("cosmeticItemId", 42));
    var before = stack.copy();
    ItemSkinsGui.removeSkin(stack);
    assertTrue(ItemStack.matches(before, stack));
  }

  @Test
  void validSelectionIsRemovedWithoutDeletingMalformedLegacyData() {
    var stack = TestItems.decorated(Items.NETHERITE_AXE);
    CustomData.update(
        DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(NEW_NBT_KEY_CUSTOM_ITEM_ID, 42));
    var expected = stack.copy();
    stack.set(CosmeticComponents.COSMETIC, new CosmeticComponent("skin", Optional.empty()));
    CustomData.update(
        DataComponents.CUSTOM_DATA,
        stack,
        tag -> tag.putString(OLD_NBT_KEY_ITEM_SKIN_ID, "legacy"));

    ItemSkinsGui.removeSkin(stack);

    assertTrue(ItemStack.matches(expected, stack));
  }

  @Test
  void removingSkinFromUnskinnedOrEmptyItemDoesNothing() {
    var stack = new ItemStack(Items.NETHERITE_AXE);
    assertUntouchedByRemoval(stack);
    stack.set(DataComponents.ITEM_MODEL, Identifier.parse("servercosmetics:axe_dark_queen"));
    assertUntouchedByRemoval(stack);
    assertUntouchedByRemoval(ItemStack.EMPTY);
  }

  private static void assertUntouchedByRemoval(ItemStack stack) {
    var before = stack.copy();
    ItemSkinsGui.removeSkin(stack);
    assertTrue(ItemStack.matches(before, stack));
    assertNull(stack.get(DataComponents.CUSTOM_DATA));
  }
}
