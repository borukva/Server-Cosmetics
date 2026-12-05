package ua.zefir.servercosmetics.util;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.launch.FabricLauncherBase;
import net.fabricmc.loader.impl.launch.knot.Knot;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TranslationTextTest {
  @BeforeAll
  static void initialize() {
    if (FabricLauncherBase.getLauncher() == null) new Knot(EnvType.SERVER);
  }

  @Test
  void staticGradientsStillHaveMultipleColors() {
    Component result = Utils.formatDisplayName("<gradient red blue>ABCD</gradient>");
    java.util.Set<Integer> colors = new java.util.HashSet<>();
    result.visit(
        (style, text) -> {
          if (!text.isEmpty() && style.getColor() != null) colors.add(style.getColor().getValue());
          return java.util.Optional.empty();
        },
        net.minecraft.network.chat.Style.EMPTY);
    assertEquals("ABCD", result.getString());
    assertTrue(colors.size() > 1);
  }

  @Test
  void langTagsKeepExactRgbStylesForCustomCosmetics() {
    Component result =
        Utils.formatDisplayName("<color #8B4513><lang 'servercosmetics.local.chocolate.name'>");
    assertEquals(
        List.of("servercosmetics.local.chocolate.name"),
        translations(result).stream().map(TranslatableContents::getKey).toList());
    List<Integer> colors = new ArrayList<>();
    result.visit(
        (style, text) -> {
          if (!text.isEmpty()) colors.add(style.getColor().getValue());
          return java.util.Optional.empty();
        },
        net.minecraft.network.chat.Style.EMPTY);
    assertEquals(List.of(0x8B4513), colors);
  }

  @Test
  void existingLiteralFormattingAndUnicodeStillWork() {
    assertEquals("Hat", Utils.formatDisplayName("&a\\u0048at").getString());
    assertEquals("Hat", Utils.formatDisplayName("<green>Hat</green>").getString());
    assertEquals("", Utils.formatDisplayName("").getString());
  }

  @Test
  void equipConfirmationKeepsTheDeferredCosmeticName() {
    Component name = Component.translatable("cosmetic.test");
    for (boolean colored : List.of(false, true)) {
      var message =
          (TranslatableContents) Utils.equippedCosmeticMessage(name, colored).getContents();
      assertEquals(
          "servercosmetics.message.equipped" + (colored ? "_colored" : ""), message.getKey());
      assertNull(message.getFallback());
      assertEquals(name, message.getArgs()[0]);
    }
  }

  public static List<TranslatableContents> translations(Component component) {
    List<TranslatableContents> result = new ArrayList<>();
    if (component.getContents() instanceof TranslatableContents contents) result.add(contents);
    component.getSiblings().forEach(c -> result.addAll(translations(c)));
    return result;
  }
}
