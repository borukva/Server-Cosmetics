package ua.zefir.servercosmetics.gui.paperdoll;

import com.google.gson.Gson;
import java.util.Arrays;
import java.util.List;

public final class PresetCodec {

  private static final Gson GSON = new Gson();

  public record Cosmetic(String id, Integer dyedColor) {}

  private PresetCodec() {}

  public static String encode(List<String> cosmeticIds) {
    return String.join(",", cosmeticIds);
  }

  public static List<String> decode(String presetData) {
    if (presetData.stripLeading().startsWith("[")) {
      return decodeCosmetics(presetData).stream().map(Cosmetic::id).toList();
    }
    return Arrays.asList(presetData.split(","));
  }

  public static String encodeCosmetics(List<Cosmetic> cosmetics) {
    return GSON.toJson(cosmetics);
  }

  public static List<Cosmetic> decodeCosmetics(String presetData) {
    if (presetData.stripLeading().startsWith("[")) {
      return Arrays.asList(GSON.fromJson(presetData, Cosmetic[].class));
    }
    return decode(presetData).stream().map(id -> new Cosmetic(id.trim(), null)).toList();
  }
}
