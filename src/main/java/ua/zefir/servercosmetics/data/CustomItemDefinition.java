package ua.zefir.servercosmetics.data;

import blue.endless.jankson.JsonArray;
import blue.endless.jankson.JsonElement;
import blue.endless.jankson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;

public class CustomItemDefinition {

  public String type;
  public JsonElement material;

  public String displayName;

  public List<String> lore = new ArrayList<>();
  public String permission;
  public int sortingPriority;
  public String sortGroup;
  public boolean dyeable;
  public boolean isMirrored;
  public boolean autoAlignment;
  public boolean autoscale;
  public boolean offsetWhenSneaking;
  public Rendering rendering = new Rendering();

  public boolean isDyeable() {
    return dyeable;
  }

  public List<String> materials() {
    return readMaterials(material);
  }

  private static List<String> readMaterials(JsonElement element) {
    if (element instanceof JsonPrimitive primitive) {
      return List.of(primitive.asString());
    }
    if (!(element instanceof JsonArray array)) {
      return List.of();
    }
    List<String> values = new ArrayList<>();
    for (JsonElement value : array) {
      if (value instanceof JsonPrimitive primitive) {
        values.add(primitive.asString());
      }
    }
    return values;
  }

  public static class Rendering {
    public Pose normal = new Pose();
    public Pose sneaking = new Pose();
    public List<Double> scale;
  }

  public static class Pose {
    public List<Double> rotation;
    public List<Double> translation;
  }
}
