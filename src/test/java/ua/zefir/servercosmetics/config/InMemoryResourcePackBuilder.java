package ua.zefir.servercosmetics.config;

import eu.pb4.polymer.resourcepack.api.PackResource;
import eu.pb4.polymer.resourcepack.api.ResourcePackBuilder;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

final class InMemoryResourcePackBuilder extends HashMap<String, byte[]>
    implements ResourcePackBuilder {
  @Override
  public boolean addData(String path, PackResource resource) {
    put(path, resource.readAllBytes());
    return true;
  }

  @Override
  public byte[] getData(String path) {
    return get(path);
  }

  @Override
  public byte[] getDataOrSource(String path) {
    return get(path);
  }

  @Override
  public PackResource getResource(String path) {
    var data = get(path);
    return data == null ? null : PackResource.of(data);
  }

  @Override
  public void forEachResource(BiConsumer<String, PackResource> consumer) {
    forEach((path, data) -> consumer.accept(path, PackResource.of(data)));
  }

  @Override
  public boolean copyAssets(String modId) {
    throw new UnsupportedOperationException();
  }

  @Override
  public boolean copyFromPath(Path path, String target, boolean overwrite, String prefix) {
    throw new UnsupportedOperationException();
  }

  @Override
  public boolean addAssetsSource(String source) {
    throw new UnsupportedOperationException();
  }

  @Override
  public void addResourceConverter(ResourceConverter converter) {
    throw new UnsupportedOperationException();
  }

  @Override
  public void addPreFinishTask(Consumer<ResourcePackBuilder> task) {
    throw new UnsupportedOperationException();
  }
}
