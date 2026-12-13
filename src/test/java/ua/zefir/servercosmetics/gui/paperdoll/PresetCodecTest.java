package ua.zefir.servercosmetics.gui.paperdoll;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class PresetCodecTest {

  @Test
  void roundTripsColorsAndEmptySlots() {
    var cosmetics =
        List.of(
            new PresetCodec.Cosmetic("hat", 0xFF00FF),
            new PresetCodec.Cosmetic("boots", 0),
            new PresetCodec.Cosmetic("body", null),
            new PresetCodec.Cosmetic("", null));

    assertEquals(cosmetics, PresetCodec.decodeCosmetics(PresetCodec.encodeCosmetics(cosmetics)));
  }

  @Test
  void readsLegacyPresetsWithoutOverridingDefaultColors() {
    assertEquals(
        List.of(
            new PresetCodec.Cosmetic("hat", null),
            new PresetCodec.Cosmetic("", null),
            new PresetCodec.Cosmetic("boots", null)),
        PresetCodec.decodeCosmetics(" hat ,,boots"));
  }

  @Test
  void encodesIdsByConfiguredPosition() {
    assertEquals("hat,,boots,", PresetCodec.encode(List.of("hat", "", "boots", "")));
  }

  @Test
  void preservesInternalEmptyPositionsWhenDecoding() {
    assertEquals(List.of("hat", "", "boots"), PresetCodec.decode("hat,,boots"));
  }

  @Test
  void preservesTrailingEmptyPositionsWhenDecoding() {
    assertEquals(List.of("hat", "", ""), PresetCodec.decode("hat,,"));
    assertEquals(List.of("", "", ""), PresetCodec.decode(",,"));
    assertEquals(
        List.of(
            new PresetCodec.Cosmetic("hat", null),
            new PresetCodec.Cosmetic("", null),
            new PresetCodec.Cosmetic("", null)),
        PresetCodec.decodeCosmetics("hat,,"));
  }

  @Test
  void preservesWhitespaceForCallersToTrim() {
    assertEquals(List.of(" hat ", " boots "), PresetCodec.decode(" hat , boots "));
  }
}
