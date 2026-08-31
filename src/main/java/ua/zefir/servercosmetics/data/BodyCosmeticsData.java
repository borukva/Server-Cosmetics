package ua.zefir.servercosmetics.data;

import java.util.List;
import net.minecraft.resources.Identifier;

public record BodyCosmeticsData(
    Identifier modelWhenSneaking,
    boolean offsetWhenSneaking,
    List<Number> normalRotation,
    List<Number> normalTranslation,
    List<Number> sneakingRotation,
    List<Number> sneakingTranslation,
    List<Number> scale)
    implements CosmeticData {}
