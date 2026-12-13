package ua.zefir.servercosmetics.util;

import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SimpleGui;
import ua.zefir.servercosmetics.config.ButtonConfig;

public class GuiUtils {
  public static int clampPage(int currentPage, int itemCount, int pageSize) {
    int lastPage = itemCount > 0 && pageSize > 0 ? (itemCount - 1) / pageSize : 0;
    return Math.max(0, Math.min(currentPage, lastPage));
  }

  public static void setUpButton(SimpleGui gui, ButtonConfig buttonConfig, Runnable callback) {
    setUpButton(gui, buttonConfig, callback, buttonConfig.slotIndex);
  }

  public static void setUpButton(
      SimpleGui gui, ButtonConfig buttonConfig, Runnable callback, int slotIndex) {
    if (buttonConfig != null) {
      GuiElementBuilder builder =
          new GuiElementBuilder(buttonConfig.resolvedItem)
              .setName(buttonConfig.nameComponent)
              .setLore(buttonConfig.loreComponents)
              .setCallback((index, clickType, actionType, slotGui) -> callback.run());

      if (buttonConfig.modelPath != null) {
        builder.model(buttonConfig.modelPath);
      }

      gui.setSlot(slotIndex, builder);
    }
  }
}
