package ua.zefir.servercosmetics.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;

public record CosmeticComponent(String id, Optional<Integer> color) {
  private static final Codec<String> ID_CODEC =
      Codec.STRING.validate(
          id ->
              isValidId(id)
                  ? DataResult.success(id)
                  : DataResult.error(() -> "Invalid cosmetic ID: " + id));
  private static final Codec<Integer> COLOR_CODEC =
      Codec.STRING.comapFlatMap(
          hex -> {
            if (hex.length() != 6) {
              return DataResult.error(() -> "Cosmetic color must contain six hex digits: " + hex);
            }
            try {
              return DataResult.success(HexFormat.fromHexDigits(hex));
            } catch (IllegalArgumentException exception) {
              return DataResult.error(() -> "Invalid cosmetic color: " + hex);
            }
          },
          rgb -> HexFormat.of().withUpperCase().toHexDigits(rgb, 6));
  public static final Codec<CosmeticComponent> CODEC =
      RecordCodecBuilder.create(
          instance ->
              instance
                  .group(
                      ID_CODEC.fieldOf("id").forGetter(CosmeticComponent::id),
                      COLOR_CODEC.optionalFieldOf("color").forGetter(CosmeticComponent::color))
                  .apply(instance, CosmeticComponent::new));

  public CosmeticComponent {
    if (!isValidId(id)) throw new IllegalArgumentException("Invalid cosmetic ID: " + id);
    Objects.requireNonNull(color, "color");
    if (color.isPresent() && (color.get() < 0 || color.get() > 0xFFFFFF)) {
      throw new IllegalArgumentException("Cosmetic color outside RGB range: " + color.get());
    }
  }

  private static boolean isValidId(String id) {
    return id != null && !id.isBlank() && id.indexOf('#') < 0;
  }
}
