package ua.zefir.servercosmetics.gui;

import static ua.zefir.servercosmetics.config.ConfigManager.COSMETICS_GUI_CONFIG;

import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SignGui;
import eu.pb4.sgui.api.gui.SimpleGui;
import java.awt.Color;
import java.util.List;
import java.util.function.Consumer;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import org.apache.commons.lang3.mutable.MutableBoolean;
import org.apache.commons.lang3.mutable.MutableFloat;
import org.apache.commons.lang3.mutable.MutableInt;
import ua.zefir.servercosmetics.ModInit;
import ua.zefir.servercosmetics.config.CosmeticsGuiConfig;
import ua.zefir.servercosmetics.cosmetic.CosmeticHolder;
import ua.zefir.servercosmetics.data.CustomItemEntry;
import ua.zefir.servercosmetics.data.ItemType;
import ua.zefir.servercosmetics.datagen.ui.GuiTextures;
import ua.zefir.servercosmetics.gui.actions.ApplySkinAction;
import ua.zefir.servercosmetics.gui.actions.EquipCosmeticAction;
import ua.zefir.servercosmetics.util.GuiUtils;
import ua.zefir.servercosmetics.util.Utils;

// TODO: remove mutable variables, refactor
public class ColorPickerComponent {

  private final ServerPlayer player;
  private final ItemStack itemToColor;
  private final Consumer<ItemStack> onColorSelectCallback;

  public ColorPickerComponent(
      ServerPlayer player, ItemStack itemToColor, Consumer<ItemStack> onColorSelectCallback) {
    this.player = player;
    this.itemToColor = itemToColor.copy();
    this.onColorSelectCallback = onColorSelectCallback;
  }

  public void open() {
    try {
      new ColorPickerScreen(player, itemToColor, onColorSelectCallback, COSMETICS_GUI_CONFIG)
          .open();
    } catch (Exception e) {
      player.sendSystemMessage(
          Component.translatable("servercosmetics.message.color_picker_open_error"));
      ModInit.LOGGER.error("Failed to open ColorPickerComponent", e);
    }
  }

  public static void openForEquipped(
      ServerPlayer player,
      CustomItemEntry entry,
      ItemStack equippedStack,
      ItemType type,
      CosmeticsGui parentGui) {
    if (entry == null
        || !entry.dyeable()
        || equippedStack == null
        || equippedStack.isEmpty()
        || !Permissions.check(player, entry.permission(), PermissionLevel.OWNERS)) {
      return;
    }
    ItemStack original = equippedStack.copy();
    var cosmetic = ((CosmeticHolder) player).getCosmeticFor(type);
    new ColorPickerComponent(
            player,
            original,
            colored -> {
              ItemStack confirmed =
                  prepareEquippedColor(original, cosmetic.getCosmeticItemStack(), colored);
              if (!confirmed.isEmpty()) {
                new EquipCosmeticAction().execute(player, entry, confirmed, type);
              }
              parentGui.reopenAfterColorSelection();
            })
        .open();
  }

  static ItemStack prepareEquippedColor(ItemStack original, ItemStack current, ItemStack colored) {
    if (current == null
        || current.isEmpty()
        || !ItemStack.isSameItemSameComponents(original, current)) {
      return ItemStack.EMPTY;
    }
    return colored.copy();
  }

  public static void openForItemSkin(
      ServerPlayer player, CustomItemEntry entry, ItemStack target, PagedItemDisplayGui parentGui) {
    if (target.isEmpty()
        || !Permissions.check(player, entry.permission(), PermissionLevel.OWNERS)) {
      return;
    }
    ItemStack original = target.copy();
    new ColorPickerComponent(
            player,
            itemSkinColorPreview(entry, target),
            colored -> {
              boolean applied =
                  applyItemSkinColor(
                      target, original, findLiveTarget(player, target), entry, colored);
              if (applied) {
                ItemSkinsGui.refreshSelectedItem(parentGui, target);
                parentGui.open();
              }
            })
        .open();
  }

  static ItemStack itemSkinColorPreview(CustomItemEntry entry, ItemStack target) {
    var preview = entry.itemStack().copy();
    if (entry == ItemSkinsGui.getRecolorableSkin(target) && target.has(DataComponents.DYED_COLOR)) {
      preview.set(DataComponents.DYED_COLOR, target.get(DataComponents.DYED_COLOR));
    }
    return preview;
  }

  private static ItemStack findLiveTarget(ServerPlayer player, ItemStack target) {
    var inventory = player.getInventory();
    for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
      if (inventory.getItem(slot) == target) return target;
    }
    return ItemStack.EMPTY;
  }

  static boolean applyItemSkinColor(
      ItemStack target,
      ItemStack original,
      ItemStack current,
      CustomItemEntry entry,
      ItemStack colored) {
    if (target.isEmpty() || current != target || !ItemStack.matches(original, target)) {
      return false;
    }
    ApplySkinAction.applySkin(target, entry, colored);
    return true;
  }

  private static class ColorPickerScreen extends SimpleGui {
    private final ServerPlayer player;
    private final ItemStack hatItemStack;
    private final Consumer<ItemStack> onColorSelectCallback;
    private final CosmeticsGuiConfig config;

    private final MutableFloat saturation;
    private final MutableInt selectedBaseColorSlotIndex = new MutableInt(0);
    private final MutableBoolean usePaintBrushView = new MutableBoolean(true);
    private boolean initialGradientDrawn = false;

    public ColorPickerScreen(
        ServerPlayer player,
        ItemStack hatItemStack,
        Consumer<ItemStack> onColorSelectCallback,
        CosmeticsGuiConfig config) {
      super(config.colorPicker.menuType, player, config.colorPicker.replaceInventory);
      this.player = player;
      this.hatItemStack = hatItemStack.copy();
      this.onColorSelectCallback = onColorSelectCallback;
      this.config = config;
      this.saturation = new MutableFloat(config.colorPicker.saturation.initial);

      this.setTitle(GuiTextures.COLOR_PICKER_MENU.apply(config.colorPicker.nameComponent));
      populateGui();
    }

    private void populateGui() {
      this.setSlot(config.slots.colorInput, GuiElementBuilder.from(hatItemStack));
      drawBaseColorSlots();
      setupSaturationButtons();
      setupViewToggleButtons();
      setupColorInputButton();
    }

    public void drawBaseColorSlots() {
      ItemStack templateStack;
      if (usePaintBrushView.booleanValue() && config.paintItemStack() != null) {
        templateStack = new ItemStack(config.colorPicker.resolvedCarrierItem);
        templateStack.set(
            DataComponents.ITEM_MODEL, config.paintItemStack().get(DataComponents.ITEM_MODEL));
      } else {
        templateStack = hatItemStack.copy();
        templateStack.remove(DataComponents.DYED_COLOR);
      }

      List<Integer> baseColorDisplaySlots = config.slots.color;
      List<String> colorHexValues = config.colorPicker.hexValues;

      for (int i = 0; i < baseColorDisplaySlots.size() && i < colorHexValues.size(); i++) {
        ItemStack displayColorStack = templateStack.copy();
        try {
          int decimalColor = Integer.parseInt(colorHexValues.get(i), 16);
          displayColorStack.set(DataComponents.DYED_COLOR, new DyedItemColor(decimalColor));

          CompoundTag nbt = new CompoundTag();
          nbt.putInt("baseColorHexIndex", i);
          displayColorStack.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));

          final int finalI = i;
          this.setSlot(
              baseColorDisplaySlots.get(i),
              GuiElementBuilder.from(displayColorStack)
                  .setCallback(
                      () -> {
                        selectedBaseColorSlotIndex.setValue(finalI);
                        drawGradientSlots();
                      }));
        } catch (NumberFormatException e) {
          ModInit.LOGGER.warn("Invalid hex color in config: {}", colorHexValues.get(i));
        }
      }
      if (!initialGradientDrawn && !baseColorDisplaySlots.isEmpty()) {
        selectedBaseColorSlotIndex.setValue(0);
        drawGradientSlots();
        initialGradientDrawn = true;
      }
    }

    private void drawGradientSlots() {
      if (selectedBaseColorSlotIndex.intValue() < 0
          || selectedBaseColorSlotIndex.intValue() >= config.colorPicker.hexValues.size()) {
        return;
      }
      String baseHex = config.colorPicker.hexValues.get(selectedBaseColorSlotIndex.intValue());
      Color baseColor;
      try {
        baseColor = new Color(Integer.parseInt(baseHex, 16));
      } catch (NumberFormatException e) {
        ModInit.LOGGER.warn("Invalid base hex for gradient: {}", baseHex);
        return;
      }

      ItemStack gradientItem;
      if (usePaintBrushView.booleanValue() && config.paintItemStack() != null) {
        gradientItem = new ItemStack(config.colorPicker.resolvedCarrierItem);
        gradientItem.set(
            DataComponents.ITEM_MODEL, config.paintItemStack().get(DataComponents.ITEM_MODEL));
      } else {
        gradientItem = hatItemStack.copy();
      }

      float[] hsv =
          Color.RGBtoHSB(baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), null);
      List<Integer> gradientDisplaySlots = config.slots.colorGradient;

      for (int j = 0; j < gradientDisplaySlots.size(); j++) {
        float brightnessFactor = (1.0f / (gradientDisplaySlots.size() + 1)) * (j + 1.0f);
        brightnessFactor =
            Math.min(
                Math.max(brightnessFactor, config.colorPicker.brightness.minimum),
                config.colorPicker.brightness.maximum);

        Color gradientStepColor =
            (baseColor.getRed() == baseColor.getGreen()
                    && baseColor.getRed() == baseColor.getBlue())
                ? new Color(Color.HSBtoRGB(hsv[0], 0, brightnessFactor))
                : new Color(
                    Color.HSBtoRGB(hsv[0], saturation.floatValue() / 100F, brightnessFactor));

        int stepColorRgb = gradientStepColor.getRGB();
        gradientItem.set(DataComponents.DYED_COLOR, new DyedItemColor(stepColorRgb));

        this.setSlot(
            gradientDisplaySlots.get(j),
            GuiElementBuilder.from(gradientItem)
                .setCallback(
                    () -> {
                      ItemStack finalColoredHat = hatItemStack.copy();
                      finalColoredHat.set(
                          DataComponents.DYED_COLOR, new DyedItemColor(stepColorRgb));

                      this.setSlot(
                          config.slots.colorOutput,
                          GuiElementBuilder.from(finalColoredHat.copy())
                              .setName(config.colorPicker.messages.confirmComponent)
                              .setCallback(
                                  () -> {
                                    this.close();
                                    onColorSelectCallback.accept(finalColoredHat);
                                  }));
                    }));
      }
    }

    public void setupSaturationButtons() {
      GuiUtils.setUpButton(
          this,
          config.buttons.decreaseBrightness,
          () -> {
            saturation.subtract(config.colorPicker.saturationAdjustmentValue);
            if (saturation.floatValue() < config.colorPicker.saturation.minimum) {
              saturation.setValue(config.colorPicker.saturation.minimum);
            }
            drawGradientSlots();
          });

      GuiUtils.setUpButton(
          this,
          config.buttons.increaseBrightness,
          () -> {
            saturation.add(config.colorPicker.saturationAdjustmentValue);
            if (saturation.floatValue() > config.colorPicker.saturation.maximum) {
              saturation.setValue(config.colorPicker.saturation.maximum);
            }
            drawGradientSlots();
          });
    }

    public void setupViewToggleButtons() {
      GuiUtils.setUpButton(
          this,
          config.buttons.toggleColorView,
          () -> {
            usePaintBrushView.setValue(!usePaintBrushView.booleanValue());
            drawBaseColorSlots();
          });
    }

    public void setupColorInputButton() {
      GuiUtils.setUpButton(
          this,
          config.buttons.enterColor,
          () -> new ColorInputSign(player, hatItemStack, onColorSelectCallback).open());
    }
  }

  private static class ColorInputSign extends SignGui {
    private final ItemStack itemToColor;
    private final Consumer<ItemStack> onColorSelectCallback;
    private final CosmeticsGuiConfig config;

    public ColorInputSign(
        ServerPlayer player, ItemStack itemToColor, Consumer<ItemStack> onColorSelectCallback) {
      super(player);
      this.itemToColor = itemToColor;
      this.onColorSelectCallback = onColorSelectCallback;
      this.config = COSMETICS_GUI_CONFIG;

      this.setSignType(
          BuiltInRegistries.BLOCK.getValue(Identifier.parse(config.colorInput.signType)));
      this.setColor(config.colorInput.resolvedSignColor);
      List<String> lines = config.colorInput.textLines;
      for (int i = 0; i < lines.size() && i < 4; i++) {
        this.setLine(i, Utils.formatDisplayName(lines.get(i)));
      }
    }

    @Override
    public void onManualClose() {
      String colorString = this.getLine(0).getString().trim();

      if (colorString.isEmpty()) {
        return;
      }

      try {
        if (colorString.length() == 6 && !colorString.startsWith("#")) {
          colorString = "#" + colorString;
        }
        Color color = Color.decode(colorString);

        ItemStack coloredStack = itemToColor.copy();
        coloredStack.set(DataComponents.DYED_COLOR, new DyedItemColor(color.getRGB()));

        this.player.sendSystemMessage(config.colorInput.messages.successComponent);

        onColorSelectCallback.accept(coloredStack);

      } catch (NumberFormatException e) {
        this.player.sendSystemMessage(config.colorInput.messages.errorComponent);
      }
    }
  }
}
