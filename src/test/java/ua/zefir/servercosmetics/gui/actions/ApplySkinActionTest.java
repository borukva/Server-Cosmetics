package ua.zefir.servercosmetics.gui.actions;

import static org.junit.jupiter.api.Assertions.*;
import static ua.zefir.servercosmetics.datafixer.NbtDataFixer.NEW_NBT_KEY_CUSTOM_ITEM_ID;

import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.data.CustomItemEntry;

class ApplySkinActionTest {
  @BeforeAll
  static void bootstrap() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    var holder = Items.PAPER.builtInRegistryHolder();
    if (!holder.areComponentsBound()) {
      holder.bindComponents(DataComponentMap.EMPTY);
    }
  }

  @Test
  void applyingSkinPreservesOtherItemData() {
    var target = new ItemStack(Items.PAPER);
    var tag = new CompoundTag();
    tag.putBoolean("cosmeticSkinDisabled", true);
    tag.putString("unrelated", "preserved");
    target.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    var entry = entry(target);
    ApplySkinAction.applySkin(target, entry, null);
    var data = target.get(DataComponents.CUSTOM_DATA).copyTag();
    assertEquals("new_skin", data.getString(NEW_NBT_KEY_CUSTOM_ITEM_ID).orElseThrow());
    assertFalse(data.contains("cosmeticSkinDisabled"));
    assertEquals("preserved", data.getString("unrelated").orElseThrow());
  }

  @Test
  void emptyTargetDoesNotApplySkinOrRefreshSelection() {
    new ApplySkinAction(ItemStack.EMPTY, 4).execute(null, entry(ItemStack.EMPTY), null);
    assertNull(ItemStack.EMPTY.get(DataComponents.CUSTOM_DATA));
  }

  @Test
  void coloredSkinCopiesOnlyColorAndIdAndPreservesTargetComponents() {
    var target = new ItemStack(Items.PAPER);
    target.set(DataComponents.CUSTOM_NAME, Component.literal("My sword"));
    target.set(DataComponents.DAMAGE, 17);
    var tag = new CompoundTag();
    tag.putString("unrelated", "preserved");
    target.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    var colored = new ItemStack(Items.PAPER);
    colored.set(DataComponents.DYED_COLOR, new DyedItemColor(0x3498DB));
    colored.set(DataComponents.CUSTOM_NAME, Component.literal("Picker template"));
    ApplySkinAction.applySkin(target, entry(colored), colored);

    assertEquals(0x3498DB, target.get(DataComponents.DYED_COLOR).rgb());
    assertEquals("My sword", target.get(DataComponents.CUSTOM_NAME).getString());
    assertEquals(17, target.get(DataComponents.DAMAGE));
    var data = target.get(DataComponents.CUSTOM_DATA).copyTag();
    assertEquals("new_skin", data.getString(NEW_NBT_KEY_CUSTOM_ITEM_ID).orElseThrow());
    assertEquals("preserved", data.getString("unrelated").orElseThrow());
  }

  private static CustomItemEntry entry(ItemStack stack) {
    return new CustomItemEntry(
        "new_skin",
        "",
        Component.literal("Skin"),
        () -> stack,
        null,
        "paper",
        0,
        null,
        false,
        null);
  }
}
