package ua.zefir.servercosmetics.data;

import eu.pb4.polymer.core.api.other.PolymerComponent;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import ua.zefir.servercosmetics.ModInit;

public class CosmeticComponents {
  public static final DataComponentType<CosmeticComponent> COSMETIC =
      DataComponentType.<CosmeticComponent>builder().persistent(CosmeticComponent.CODEC).build();

  public static void initialize() {
    Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, ModInit.id("cosmetic"), COSMETIC);
    PolymerComponent.registerDataComponent(COSMETIC);
  }
}
