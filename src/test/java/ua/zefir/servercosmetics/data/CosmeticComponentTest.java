package ua.zefir.servercosmetics.data;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CosmeticComponentTest {
  @Test
  void absentColorStaysAbsent() {
    var json = JsonParser.parseString("{\"id\":\"removed_skin\"}");
    var component = CosmeticComponent.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
    assertEquals(new CosmeticComponent("removed_skin", Optional.empty()), component);
    assertEquals(
        json, CosmeticComponent.CODEC.encodeStart(JsonOps.INSTANCE, component).getOrThrow());
  }

  @ParameterizedTest
  @ValueSource(strings = {"000000", "001234", "FFFFFF", "aBcDeF"})
  void hexColorRoundTripsWithSixUppercaseDigits(String hex) {
    var json =
        JsonParser.parseString("{\"id\":\"axe_minecraft:diamond_axe\",\"color\":\"" + hex + "\"}");
    var component = CosmeticComponent.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
    assertEquals(Integer.parseInt(hex, 16), component.color().orElseThrow());
    json.getAsJsonObject().addProperty("color", hex.toUpperCase(java.util.Locale.ROOT));
    assertEquals(
        json, CosmeticComponent.CODEC.encodeStart(JsonOps.INSTANCE, component).getOrThrow());
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "{}",
        "{\"id\":\"\"}",
        "{\"id\":\"skin#123456\"}",
        "{\"id\":\"skin\",\"color\":\"12345\"}",
        "{\"id\":\"skin\",\"color\":\"1234567\"}",
        "{\"id\":\"skin\",\"color\":\"#123456\"}",
        "{\"id\":\"skin\",\"color\":\"GGGGGG\"}",
        "{\"id\":\"skin\",\"color\":0}"
      })
  void malformedDataIsRejected(String json) {
    assertTrue(
        CosmeticComponent.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).isError());
  }

  @Test
  void outOfRangeRgbCannotBeStored() {
    assertThrows(
        IllegalArgumentException.class, () -> new CosmeticComponent("skin", Optional.of(-1)));
    assertThrows(
        IllegalArgumentException.class,
        () -> new CosmeticComponent("skin", Optional.of(0x1000000)));
  }
}
