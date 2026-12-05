package ua.zefir.servercosmetics.util;

import eu.pb4.placeholders.api.ParserContext;
import eu.pb4.placeholders.api.node.DynamicTextNode;
import eu.pb4.placeholders.api.parsers.LegacyFormattingParser;
import eu.pb4.placeholders.api.parsers.NodeParser;
import eu.pb4.placeholders.api.parsers.TagLikeParser;
import eu.pb4.placeholders.api.parsers.TagParser;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.network.chat.Component;

public class TextParser {
  private static final ParserContext.Key<Function<String, Component>> ARGUMENTS =
      DynamicTextNode.key("servercosmetics:arguments");
  private static final NodeParser PARSER =
      NodeParser.merge(
          TagParser.QUICK_TEXT_WITH_STF,
          TagLikeParser.placeholderText(TagLikeParser.PLACEHOLDER_USER, ARGUMENTS),
          LegacyFormattingParser.ALL);

  public static Component format(String content) {
    return format(content, Map.of());
  }

  public static Component format(String content, Map<String, Component> arguments) {
    return PARSER.parseComponent(
        content.replace('§', '&'), ParserContext.of(ARGUMENTS, arguments::get));
  }
}
