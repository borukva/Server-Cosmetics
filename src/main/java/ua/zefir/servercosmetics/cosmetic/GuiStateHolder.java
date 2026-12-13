package ua.zefir.servercosmetics.cosmetic;

import ua.zefir.servercosmetics.data.SortMode;
import ua.zefir.servercosmetics.gui.filters.CosmeticTypeFilter;

public interface GuiStateHolder {
  String getGuiSelectedSlotKey();

  void setGuiSelectedSlotKey(String key);

  int getGuiCurrentPage();

  void setGuiCurrentPage(int page);

  SortMode getGuiSortMode();

  void setGuiSortMode(SortMode mode);

  CosmeticTypeFilter getGuiTypeFilter();

  void setGuiTypeFilter(CosmeticTypeFilter filter);

  boolean isGuiAvailableOnly();

  void setGuiAvailableOnly(boolean availableOnly);
}
