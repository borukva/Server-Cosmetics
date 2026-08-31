package ua.zefir.servercosmetics.database;

import com.j256.ormlite.field.DatabaseField;
import com.j256.ormlite.table.DatabaseTable;

@DatabaseTable(tableName = "cosmetics")
public class CosmeticEntry {
  @DatabaseField(generatedId = true)
  private int id;

  @DatabaseField(uniqueCombo = true, columnName = "uuid")
  private String uuid;

  @DatabaseField(uniqueCombo = true, columnName = "cosmetic_type")
  private String cosmeticType;

  @DatabaseField(columnName = "cosmetic_id")
  private String cosmeticId;

  @DatabaseField(columnName = "dyed_color")
  private Integer dyedColor;

  public CosmeticEntry() {}

  public void setUuid(String uuid) {
    this.uuid = uuid;
  }

  public void setCosmeticType(String cosmeticType) {
    this.cosmeticType = cosmeticType;
  }

  public String getCosmeticId() {
    return cosmeticId;
  }

  public void setCosmeticId(String cosmeticId) {
    this.cosmeticId = cosmeticId;
  }

  public Integer getDyedColor() {
    return dyedColor;
  }

  public void setDyedColor(Integer dyedColor) {
    this.dyedColor = dyedColor;
  }
}
