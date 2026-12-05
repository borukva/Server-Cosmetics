package ua.zefir.servercosmetics.cosmetic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SyncedDataHolder;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.Bootstrap;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BodyCosmeticTest {
  @BeforeAll
  static void bootstrapMinecraft() {
    SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
  }

  @Test
  void respawnIncludesUnchangedMetadataAfterDirtyValuesWereConsumed() {
    SynchedEntityData data = new TestDataHolder().data;
    data.set(TestDataHolder.INVISIBLE, true);
    data.set(TestDataHolder.NO_GRAVITY, true);
    assertNotNull(data.packDirty());

    var packet = BodyCosmetic.createSpawnDataPacket(42, data);

    assertNotNull(packet);
    assertEquals(42, packet.id());
    assertNotNull(packet.packedItems(), "Respawn must include metadata even without dirty values");
    assertEquals(2, packet.packedItems().size());
    assertEquals(0, packet.packedItems().get(0).id());
    assertEquals(true, packet.packedItems().get(0).value());
    assertEquals(1, packet.packedItems().get(1).id());
    assertEquals(true, packet.packedItems().get(1).value());
  }

  @Test
  void respawnIncludesPreviouslySentValuesAlongsideNewChanges() {
    SynchedEntityData data = new TestDataHolder().data;
    data.set(TestDataHolder.INVISIBLE, true);
    data.packDirty();
    data.set(TestDataHolder.NO_GRAVITY, true);

    var packet = BodyCosmetic.createSpawnDataPacket(42, data);

    assertNotNull(packet);
    assertEquals(2, packet.packedItems().size());
    assertEquals(true, packet.packedItems().get(0).value());
    assertEquals(true, packet.packedItems().get(1).value());
  }

  @Test
  void defaultMetadataDoesNotProduceAPacketWithNullItems() {
    assertNull(BodyCosmetic.createSpawnDataPacket(42, new TestDataHolder().data));
  }

  private static final class TestDataHolder implements SyncedDataHolder {
    private static final EntityDataAccessor<Boolean> INVISIBLE =
        SynchedEntityData.defineId(TestDataHolder.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> NO_GRAVITY =
        SynchedEntityData.defineId(TestDataHolder.class, EntityDataSerializers.BOOLEAN);
    private final SynchedEntityData data =
        new SynchedEntityData.Builder(this)
            .define(INVISIBLE, false)
            .define(NO_GRAVITY, false)
            .build();

    @Override
    public void onSyncedDataUpdated(@NonNull EntityDataAccessor<?> accessor) {}

    @Override
    public void onSyncedDataUpdated(@NonNull List<SynchedEntityData.DataValue<?>> values) {}
  }
}
