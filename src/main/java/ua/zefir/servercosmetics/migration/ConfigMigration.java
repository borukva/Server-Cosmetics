package ua.zefir.servercosmetics.migration;

import java.nio.file.Path;

public final class ConfigMigration {

  private ConfigMigration() {}

  public static void migrate(Path configDirectory) {
    V1ConfigMigration.migrate(configDirectory);
  }
}
