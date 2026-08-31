package ua.zefir.servercosmetics.database;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

@DatabaseTable(tableName = "recent_cosmetics")
public class RecentCosmeticEntry {
  @DatabaseField(generatedId = true)
  private int id;

  @DatabaseField(uniqueCombo = true, columnName = "uuid")
  private String uuid;

  @DatabaseField(uniqueCombo = true, columnName = "cosmetic_id")
  private String cosmeticId;

  @DatabaseField(columnName = "last_used")
  private long lastUsed;

  public RecentCosmeticEntry() {}

  public void setUuid(String uuid) {
    this.uuid = uuid;
  }

  public String getCosmeticId() {
    return cosmeticId;
  }

  public void setCosmeticId(String cosmeticId) {
    this.cosmeticId = cosmeticId;
  }

  public long getLastUsed() {
    return lastUsed;
  }

  public void setLastUsed(long lastUsed) {
    this.lastUsed = lastUsed;
  }
}
