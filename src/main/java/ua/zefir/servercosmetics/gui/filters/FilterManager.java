package ua.zefir.servercosmetics.gui.filters;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import ua.zefir.servercosmetics.config.ButtonConfig;
import ua.zefir.servercosmetics.config.FilterButtonPair;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.gui.PagedItemDisplayGui;
import ua.zefir.servercosmetics.util.GuiUtils;

public class FilterManager {
  private final PagedItemDisplayGui gui;
  private final Map<String, FilterRegistration> registeredFilters = new HashMap<>();
  private final Map<String, Boolean> activeStates = new HashMap<>();

  public record FilterRegistration(
      Predicate<CustomItemEntry> filter, FilterButtonPair buttons, boolean isHidden) {}

  public FilterManager(PagedItemDisplayGui gui) {
    this.gui = gui;
  }

  public void addFilter(
      String key,
      Predicate<CustomItemEntry> filter,
      FilterButtonPair buttons,
      boolean initiallyActive) {
    addFilter(key, filter, buttons, initiallyActive, false);
  }

  public void addFilter(
      String key,
      Predicate<CustomItemEntry> filter,
      FilterButtonPair buttons,
      boolean initiallyActive,
      boolean isHidden) {
    if (gui.getGuiConfig().getDisabledFilters() != null
        && gui.getGuiConfig().getDisabledFilters().contains(key)) {
      return;
    }
    registeredFilters.put(key, new FilterRegistration(filter, buttons, isHidden));
    activeStates.put(key, initiallyActive);
  }

  public FilterRegistration getFilter(String key) {
    return registeredFilters.get(key);
  }

  public Predicate<CustomItemEntry> getCombinedPredicate() {
    return entry ->
        registeredFilters.entrySet().stream()
            .filter(mapEntry -> activeStates.getOrDefault(mapEntry.getKey(), false))
            .allMatch(mapEntry -> mapEntry.getValue().filter().test(entry));
  }

  public void drawFilterButtons() {
    for (var entry : registeredFilters.entrySet()) {
      String key = entry.getKey();
      FilterRegistration reg = entry.getValue();
      boolean isActive = activeStates.getOrDefault(key, false);

      if (!reg.isHidden && reg.buttons() != null) {
        ButtonConfig button = isActive ? reg.buttons().inactive() : reg.buttons().active();
        GuiUtils.setUpButton(
            gui,
            button,
            () -> {
              activeStates.put(key, !isActive);
              gui.onFilterStateChanged();
            });
      }
    }
  }
}
