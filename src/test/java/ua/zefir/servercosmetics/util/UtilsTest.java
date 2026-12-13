package ua.zefir.servercosmetics.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.TestEnvironment;

class UtilsTest {

  @BeforeAll
  static void initializeParserEnvironment() {
    TestEnvironment.bootstrap();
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
}
