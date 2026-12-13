package ua.zefir.servercosmetics;

import java.nio.file.Path;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import net.fabricmc.loader.impl.launch.FabricLauncherBase;
import net.fabricmc.loader.impl.launch.knot.Knot;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;

public final class TestEnvironment {
  public static void initializeLoader() {
    if (FabricLauncherBase.getLauncher() == null) new Knot(EnvType.SERVER);
    try {
      var configDir = FabricLoaderImpl.class.getDeclaredField("configDir");
      configDir.setAccessible(true);
      configDir.set(FabricLoaderImpl.INSTANCE, Path.of("build", "test-config"));
    } catch (ReflectiveOperationException exception) {
      throw new AssertionError("Could not initialize Fabric test config directory", exception);
    }
  }

  public static void bootstrap() {
    initializeLoader();
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
  }

  public static void bindEmptyComponents(Item... items) {
    for (var item : items) {
      var holder = item.builtInRegistryHolder();
      if (!holder.areComponentsBound()) holder.bindComponents(DataComponentMap.EMPTY);
    }
  }
}
