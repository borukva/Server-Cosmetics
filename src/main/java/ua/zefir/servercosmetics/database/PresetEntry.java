package ua.zefir.servercosmetics.database;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

@DatabaseTable(tableName = "presets")
public class PresetEntry {
  @DatabaseField(generatedId = true)
  private int id;

  @DatabaseField(uniqueCombo = true, columnName = "uuid")
  private String uuid;

  @DatabaseField(uniqueCombo = true, columnName = "slot")
  private int slot;

  @DatabaseField(columnName = "cosmetic_ids")
  private String cosmeticIds;

  public PresetEntry() {}

  public void setUuid(String uuid) {
    this.uuid = uuid;
  }

  public void setSlot(int slot) {
    this.slot = slot;
  }

  public String getCosmeticIds() {
    return cosmeticIds;
  }

  public void setCosmeticIds(String cosmeticIds) {
    this.cosmeticIds = cosmeticIds;
  }
}
