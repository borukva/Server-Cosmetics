package ua.zefir.servercosmetics.gui;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.zefir.servercosmetics.mixin.ServerPlayerEntityMixin_cosmetics;

class UnlockedFilterIconTest {
  @BeforeAll
  static void bootstrapMinecraft() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
  }

  @Test
  void freshPlayerStateShowsAllCosmetics() {
    var state = new ServerPlayerEntityMixin_cosmetics() {};
    assertFalse(state.isGuiAvailableOnly());
  }

  @Test
  void unlockedUsesPersonalChestAndAllUsesRegularChest() {
    assertSame(Items.ENDER_CHEST, CosmeticsGui.availabilityFilterIcon(true));
    assertSame(Items.CHEST, CosmeticsGui.availabilityFilterIcon(false));
  }
}
