package ua.zefir.servercosmetics.data;

public final class TestCosmetics {
  public static AutoCloseable register(CustomItemEntry entry) throws ReflectiveOperationException {
    var field = CustomItemRegistry.class.getDeclaredField("catalog");
    field.setAccessible(true);
    var catalog = (CustomItemCatalog) field.get(null);
    catalog.add(entry);
    return () -> catalog.removeIf(candidate -> candidate == entry);
  }
}
