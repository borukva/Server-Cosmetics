package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig;

class EquipmentSlotLoreTest {
  @Test
  void addsOneLeadingSeparatorForEitherOrBothHints() {
    assertEquals(List.of("", "Unequip"), hints(true, false, false));
    assertEquals(List.of("", "Selected"), hints(false, true, false));
    assertEquals(List.of("", "Unequip", "Selected"), hints(true, true, false));
  }

  @Test
  void doesNotAddSeparatorWhenNeitherHintIsPresent() {
    assertEquals(List.of(), hints(false, false, false));
  }

  @Test
  void recolorHintSharesSingleSeparatorWithOtherEquipmentHints() {
    assertEquals(List.of("", "Unequip", "Recolor", "Selected"), hints(true, true, true));
    assertEquals(List.of("", "Unequip", "Recolor"), hints(true, false, true));
  }

  @Test
  void recolorHintRequiresEquippedCosmetic() {
    assertEquals(List.of(), hints(false, false, true));
    assertEquals(List.of("", "Selected"), hints(false, true, true));
  }

  private static List<String> hints(boolean equipped, boolean selected, boolean recolorable) {
    var messages = new CosmeticsGuiConfig.Messages();
    messages.unequipCosmeticLoreComponent = Component.literal("Unequip");
    messages.recolorCosmeticLoreComponent = Component.literal("Recolor");
    messages.selectedComponent = Component.literal("Selected");
    List<String> added = new ArrayList<>();
    CosmeticsGui.appendEquipmentLore(
        equipped, selected, recolorable, messages, line -> added.add(line.getString()));
    return added;
  }
}
