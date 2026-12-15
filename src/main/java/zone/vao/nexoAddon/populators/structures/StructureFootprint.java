package zone.vao.nexoAddon.populators.structures;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

record StructureFootprint(int x, int z, int minX, int maxX, int minZ, int maxZ) {
  private static final NamespacedKey KEY = new NamespacedKey("nexoaddon", "structure_footprints");
  private static final int SIZE = 6;

  static StructureFootprint at(int x, int z, Schematic schematic) {
    return new StructureFootprint(x, z, x + schematic.minX(), x + schematic.maxX(),
        z + schematic.minZ(), z + schematic.maxZ());
  }

  List<PersistentDataContainer> availableChunks(World world, int distance) {
    List<PersistentDataContainer> result = new ArrayList<>();
    int radius = Math.max(0, distance - 1);
    int startX = Math.min(minX, x - radius) >> 4;
    int endX = Math.max(maxX, x + radius) >> 4;
    int startZ = Math.min(minZ, z - radius) >> 4;
    int endZ = Math.max(maxZ, z + radius) >> 4;
    for (int cx = startX; cx <= endX; cx++) {
      for (int cz = startZ; cz <= endZ; cz++) {
        boolean occupied = cx >= (minX >> 4) && cx <= (maxX >> 4) && cz >= (minZ >> 4) && cz <= (maxZ >> 4);
        if (!occupied && !nearChunk(cx, cz, distance)) continue;
        if (!Bukkit.isOwnedByCurrentRegion(world, cx, cz) || !world.isChunkLoaded(cx, cz)) return List.of();
        var data = world.getChunkAt(cx, cz).getPersistentDataContainer();
        if (conflicts(data.get(KEY, PersistentDataType.INTEGER_ARRAY), distance)) return List.of();
        if (occupied) result.add(data);
      }
    }
    return result;
  }

  private boolean nearChunk(int cx, int cz, int distance) {
    int nearestX = Math.clamp(x, cx << 4, (cx << 4) + 15);
    int nearestZ = Math.clamp(z, cz << 4, (cz << 4) + 15);
    return tooClose(nearestX, nearestZ, distance);
  }

  private boolean tooClose(int otherX, int otherZ, int distance) {
    long dx = (long) otherX - x;
    long dz = (long) otherZ - z;
    return dx * dx + dz * dz < (long) distance * distance;
  }

  boolean conflicts(int[] saved, int distance) {
    if (saved == null) return false;
    if (saved.length % SIZE != 0) return true;
    for (int i = 0; i < saved.length; i += SIZE) {
      if (tooClose(saved[i], saved[i + 1], distance)) return true;
      if (minX <= saved[i + 3] && maxX >= saved[i + 2] && minZ <= saved[i + 5] && maxZ >= saved[i + 4]) return true;
    }
    return false;
  }

  void reserve(PersistentDataContainer data) {
    int[] previous = data.getOrDefault(KEY, PersistentDataType.INTEGER_ARRAY, new int[0]);
    int i = previous.length;
    int[] saved = Arrays.copyOf(previous, i + SIZE);
    saved[i] = x;
    saved[i + 1] = z;
    saved[i + 2] = minX;
    saved[i + 3] = maxX;
    saved[i + 4] = minZ;
    saved[i + 5] = maxZ;
    data.set(KEY, PersistentDataType.INTEGER_ARRAY, saved);
  }
}
