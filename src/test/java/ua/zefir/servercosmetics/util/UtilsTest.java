package ua.zefir.servercosmetics.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.launch.FabricLauncherBase;
import net.fabricmc.loader.impl.launch.knot.Knot;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.data.ItemType;

class UtilsTest {

  @BeforeAll
  static void initializeParserEnvironment() {
    // Tagged components query Fabric's environment even outside a running game.
    if (FabricLauncherBase.getLauncher() == null) {
      new Knot(EnvType.SERVER);
    }
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
  }

  @Test
  void recognizesColorableBaseItemsWithAndWithoutDefaultNamespace() {
    assertTrue(Utils.isColorableBaseItem("minecraft:leather_horse_armor"));
    assertTrue(Utils.isColorableBaseItem("leather_horse_armor"));
    assertFalse(Utils.isColorableBaseItem("minecraft:paper"));
    assertFalse(Utils.isColorableBaseItem("other:leather_horse_armor"));
    assertFalse(Utils.isColorableBaseItem("invalid item"));
  }

  @Test
  void formattedNamesOverrideDefaultItemItalic() {
    assertEquals(List.of(false, false, false), italicCharacters("Hat"));
  }

  @Test
  void formattedNamesPreserveExplicitItalicTags() {
    assertEquals(List.of(true, true, true), italicCharacters("<italic>Hat</italic>"));
  }

  @Test
  void formattedNamesLimitItalicToTaggedText() {
    assertEquals(List.of(false, true, false), italicCharacters("A<italic>B</italic>C"));
  }

  @Test
  void formattedNamesPreserveLegacyColorsAndUnicode() {
    Component name = Utils.formatDisplayName("&a\\u0048at");
    assertEquals("Hat", name.getString());
    name.visit(
        (style, text) -> {
          if (!text.isEmpty()) assertEquals(0x55FF55, style.getColor().getValue());
          return Optional.empty();
        },
        Style.EMPTY);
  }

  @Test
  void formattedNamesPreserveColorTagsWithoutDefaultItalic() {
    Component name = Utils.formatDisplayName("<green>Hat</green>");
    assertEquals("Hat", name.getString());
    name.visit(
        (style, text) -> {
          if (!text.isEmpty()) {
            var color = style.getColor();
            assertNotNull(color);
            assertEquals(0x55FF55, color.getValue());
            assertFalse(style.isItalic());
          }
          return Optional.empty();
        },
        Style.EMPTY.withItalic(true));
  }

  private static List<Boolean> italicCharacters(String text) {
    List<Boolean> result = new ArrayList<>();
    Utils.formatDisplayName(text)
        .visit(
            (style, part) -> {
              for (int i = 0; i < part.length(); i++) {
                result.add(style.isItalic());
              }
              return Optional.empty();
            },
            Style.EMPTY.withItalic(true));
    return result;
  }

  @Test
  void sortsZeroPriorityAfterExplicitPriorities() {
    assertEquals(Integer.MAX_VALUE, Utils.getSortablePriority(0));
    assertEquals(-1, Utils.getSortablePriority(-1));
    assertEquals(42, Utils.getSortablePriority(42));
  }

  @Test
  void mapsInventorySlotsToCurrentCosmeticTypes() {
    assertEquals(ItemType.HAT, Utils.getItemTypeForSlot(5));
    assertEquals(ItemType.CHESTPLATE, Utils.getItemTypeForSlot(6));
    assertEquals(ItemType.LEGGINGS, Utils.getItemTypeForSlot(7));
    assertEquals(ItemType.BOOTS, Utils.getItemTypeForSlot(8));
    assertNull(Utils.getItemTypeForSlot(4));
  }

  @Test
  void mapsVariantsToTheirEquippedSlotType() {
    assertEquals(ItemType.HAT, Utils.getRealEquipedItemType(ItemType.HELMET));
    assertEquals(ItemType.HAT, Utils.getRealEquipedItemType(ItemType.HAT_BODY_COSMETIC));
    assertEquals(
        ItemType.CHESTPLATE, Utils.getRealEquipedItemType(ItemType.CHESTPLATE_BODY_COSMETIC));
    assertEquals(ItemType.LEGGINGS, Utils.getRealEquipedItemType(ItemType.LEGGINGS_BODY_COSMETIC));
    assertEquals(ItemType.BOOTS, Utils.getRealEquipedItemType(ItemType.BOOTS_BODY_COSMETIC));
    assertEquals(ItemType.ITEM_SKIN, Utils.getRealEquipedItemType(ItemType.ITEM_SKIN));
  }
}
