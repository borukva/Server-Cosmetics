package ua.zefir.servercosmetics.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig.EquipmentSlot;
import ua.zefir.servercosmetics.data.ItemType;

class EquipmentSlotConfigTest {

  @Test
  void convertsPositionToInventoryIndex() {
    EquipmentSlot slot = new EquipmentSlot(List.of(2, 4), ItemType.HAT.name(), true, "Head");

    slot.initialize("head");

    assertEquals(22, slot.slotIndex);
    assertEquals(ItemType.HAT, slot.itemType);
  }
}
