package ua.zefir.servercosmetics.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import blue.endless.jankson.Jankson;
import java.util.List;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.config.Json5ConfigStore;

class CustomItemDefinitionTest {

  private static final Jankson JANKSON = Jankson.builder().build();

  @Test
  void readsScalarMaterialAndModernFields() throws Exception {
    CustomItemDefinition definition =
        Json5ConfigStore.fromObject(
            JANKSON.load(
                """
                {
                  material: "paper",
                  displayName: "Hat",
                  dyeable: true,
                  lore: ["Description"],
                }
                """),
            CustomItemDefinition.class);

    assertEquals(List.of("paper"), definition.materials());
    assertEquals("Hat", definition.displayName);
    assertTrue(definition.isDyeable());
    assertEquals(List.of("Description"), definition.lore);
  }

  @Test
  void readsMaterialArray() throws Exception {
    CustomItemDefinition definition =
        Json5ConfigStore.fromObject(
            JANKSON.load("{ material: [\"diamond_sword\", \"netherite_sword\"] }"),
            CustomItemDefinition.class);

    assertEquals(List.of("diamond_sword", "netherite_sword"), definition.materials());
  }
}
