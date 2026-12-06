package ua.zefir.servercosmetics.util;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.Equippable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.datagen.RuntimeModelManager;

class ItemBuilderTest {
  @BeforeAll
  static void bootstrapMinecraft() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    // Tests do not load the component-prototype datapacks.
    for (var slot :
        new EquipmentSlot[] {
          EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
        }) {
      String piece =
          switch (slot) {
            case HEAD -> "helmet";
            case CHEST -> "chestplate";
            case LEGS -> "leggings";
            default -> "boots";
          };
      var iron =
          BuiltInRegistries.ITEM
              .get(Identifier.withDefaultNamespace("iron_" + piece))
              .orElseThrow();
      if (!iron.areComponentsBound()) {
        iron.bindComponents(
            DataComponentMap.builder()
                .set(DataComponents.EQUIPPABLE, Equippable.builder(slot).build())
                .build());
      }
      var leather =
          BuiltInRegistries.ITEM
              .get(Identifier.withDefaultNamespace("leather_" + piece))
              .orElseThrow();
      if (!leather.areComponentsBound()) {
        leather.bindComponents(
            DataComponentMap.builder()
                .set(DataComponents.EQUIPPABLE, Equippable.builder(slot).build())
                .build());
      }
    }
  }

  @AfterEach
  void clearRequests() {
    RuntimeModelManager.clearRequestedModels();
  }

  @Test
  void preservesDefaultDyeAfterReplacingArmorStack() {
    var stack =
        ItemBuilder.fromId("minecraft:iron_chestplate")
            .applyCosmeticLogic("test_chest", true, 0x123456)
            .build();
    assertSame(Items.LEATHER_CHESTPLATE, stack.getItem());
    assertEquals(new DyedItemColor(0x123456), stack.get(DataComponents.DYED_COLOR));
  }

  @Test
  void nonDyeableArmorDoesNotReceiveADye() {
    var stack =
        ItemBuilder.fromId("minecraft:iron_chestplate")
            .applyCosmeticLogic("plain_chest", false, 0x123456)
            .build();
    assertFalse(stack.has(DataComponents.DYED_COLOR));
    var equippable = stack.get(DataComponents.EQUIPPABLE);
    assertNotNull(equippable);
    assertEquals(EquipmentSlot.CHEST, equippable.slot());
  }
}
