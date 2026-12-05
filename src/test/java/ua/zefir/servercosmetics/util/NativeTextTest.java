package ua.zefir.servercosmetics.util;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.launch.FabricLauncherBase;
import net.fabricmc.loader.impl.launch.knot.Knot;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class NativeTextTest {
  @BeforeAll
  static void initialize() {
    if (FabricLauncherBase.getLauncher() == null) new Knot(EnvType.SERVER);
    net.minecraft.SharedConstants.tryDetectVersion();
    net.minecraft.server.Bootstrap.bootStrap();
  }

  @Test
  void langLeavesLocalizationAndFallbackToTheClient() {
    Component result = Utils.formatDisplayName("<lang 'servercosmetics.type.hat'>");
    var translation = TranslationTextTest.translations(result).getFirst();
    assertEquals("servercosmetics.type.hat", translation.getKey());
    assertNull(translation.getFallback());
    assertFalse(result.getStyle().isItalic());
  }

  @Test
  void namedArgumentsRemainStyledComponentsInsideLang() {
    Component slot = Component.translatable("slot.test").withStyle(ChatFormatting.BOLD);
    Component name = Component.literal("<red>Not markup").withStyle(ChatFormatting.AQUA);
    Component result =
        Utils.formatDisplayName(
            "<gray><lang 'test.preset' '${slot}' '${cosmetic}'>",
            Map.of("slot", slot, "cosmetic", name));
    var translation = TranslationTextTest.translations(result).getFirst();
    assertEquals("test.preset", translation.getKey());
    assertNull(translation.getFallback());
    assertEquals(slot, ((Component) translation.getArgs()[0]).getSiblings().getFirst());
    assertEquals(name, ((Component) translation.getArgs()[1]).getSiblings().getFirst());
    assertEquals("<red>Not markup", ((Component) translation.getArgs()[1]).getString());
  }

  @Test
  void literalTemplatesSupportRepeatedNamesAndPercentWithoutReparsingArguments() {
    Component name = Component.translatable("cosmetic.test").withStyle(ChatFormatting.BOLD);
    Component result =
        Utils.formatDisplayName("<green>100%: ${name} / ${name}</green>", Map.of("name", name));
    assertEquals("100%: cosmetic.test / cosmetic.test", result.getString());
    assertEquals(2, TranslationTextTest.translations(result).size());
    assertTrue(name.getStyle().isBold());
    Component plain =
        Utils.formatDisplayName(
            "${first} / ${second}",
            Map.of("first", Component.literal("A"), "second", Component.literal("B")));
    assertEquals("A / B", plain.getString());
  }

  @Test
  void hoverAndNestedTranslationsUseTheSameNamedArguments() {
    Component name = Component.translatable("cosmetic.test").withStyle(ChatFormatting.AQUA);
    Component result =
        Utils.formatDisplayName(
            "<hover 'show_text' '${name}'><lang 'test.outer' \"<lang 'test.inner' '${name}'>\"></hover>",
            Map.of("name", name));
    var outer = TranslationTextTest.translations(result).getFirst();
    var inner = TranslationTextTest.translations((Component) outer.getArgs()[0]).getFirst();
    assertEquals("test.inner", inner.getKey());
    assertEquals(name, ((Component) inner.getArgs()[0]).getSiblings().getFirst());
    java.util.concurrent.atomic.AtomicBoolean hasHover =
        new java.util.concurrent.atomic.AtomicBoolean();
    result.visit(
        (style, text) -> {
          if (style.getHoverEvent() != null) hasHover.set(true);
          return java.util.Optional.empty();
        },
        net.minecraft.network.chat.Style.EMPTY);
    assertTrue(hasHover.get());
  }

  @Test
  void legacyTemplateColorFlowsAcrossNamedArgumentAndSuffix() {
    for (String pattern : java.util.List.of("&8${slot}: None", "§8${slot}: None")) {
      Component result = Utils.formatDisplayName(pattern, Map.of("slot", Component.literal("Hat")));
      java.util.List<Integer> colors = new java.util.ArrayList<>();
      net.minecraft.util.StringDecomposer.iterateFormatted(
          result,
          net.minecraft.network.chat.Style.EMPTY,
          (index, style, point) -> {
            colors.add(style.getColor() == null ? -1 : style.getColor().getValue());
            return true;
          });
      assertEquals("Hat: None", net.minecraft.util.StringDecomposer.getPlainText(result));
      assertEquals(java.util.Collections.nCopies(9, 0x555555), colors, pattern);
    }
  }

  @Test
  void scopedNativeStylesResetBeforeNamedArguments() {
    for (String pattern :
        java.util.List.of("<bold>A</bold>${slot}", "<bold>A<bold false>${slot}</bold></bold>")) {
      Component result = Utils.formatDisplayName(pattern, Map.of("slot", Component.literal("B")));
      java.util.List<Boolean> bold = new java.util.ArrayList<>();
      net.minecraft.util.StringDecomposer.iterateFormatted(
          result,
          net.minecraft.network.chat.Style.EMPTY,
          (index, style, point) -> {
            bold.add(style.isBold());
            return true;
          });
      assertEquals(java.util.List.of(true, false), bold, pattern);
    }
  }

  @Test
  void legacyTemplateColorDoesNotOverrideExplicitArgumentStyles() {
    Component explicit = Component.literal("B").withStyle(ChatFormatting.BOLD, ChatFormatting.AQUA);
    Component result = Utils.formatDisplayName("&8${slot}", Map.of("slot", explicit));
    result.visit(
        (style, text) -> {
          if (!text.isEmpty()) {
            assertTrue(style.isBold());
            assertEquals(0x55FFFF, style.getColor().getValue());
          }
          return java.util.Optional.empty();
        },
        net.minecraft.network.chat.Style.EMPTY);
  }
}
