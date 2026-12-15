package zone.vao.nexoAddon.populators.structures;

import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.World;
import zone.vao.nexoAddon.populators.BiomeFilter;
import zone.vao.nexoAddon.populators.PopulatorRange;

import java.util.List;
import java.util.Random;

public record StructurePopulator(List<Variant> variants, List<String> worlds, BiomeFilter biomes,
                                 PopulatorRange iterations, double chance, int minY, int maxY,
                                 List<Material> placeOn, boolean replaceBlocks, int minDistance, int yOffset) {
  public record Variant(List<Schematic> rotations, int weight) {}

  public boolean appliesToWorld(String name) {
    return worlds.stream().anyMatch(world -> world.equalsIgnoreCase("all") || world.equals(name));
  }

  public void populate(World world, int chunkX, int chunkZ, Random random) {
    if (!appliesToWorld(world.getName())) return;
    int attempts = iterations.sample(random);
    for (int i = 0; i < attempts; i++) {
      if (random.nextDouble() >= chance) continue;
      int x = (chunkX << 4) + random.nextInt(16);
      int z = (chunkZ << 4) + random.nextInt(16);
      Schematic schematic = choose(random);
      int surface = world.getHighestBlockYAt(x, z, HeightMap.WORLD_SURFACE);
      if (surface < world.getMinHeight() || surface + 1 >= world.getMaxHeight()) continue;
      if (surface + 1 < minY || surface + 1 > maxY) continue;
      if (!placeOn.contains(world.getBlockAt(x, surface, z).getType())) continue;
      if (!biomes.matches(world.getBiome(x, surface + 1, z))) continue;
      place(world, schematic, x, surface, z);
    }
  }

  Schematic choose(Random random) {
    long total = 0;
    for (Variant variant : variants) total += variant.weight;
    long roll = random.nextLong(total);
    for (Variant variant : variants) {
      roll -= variant.weight;
      if (roll < 0) return variant.rotations.get(random.nextInt(variant.rotations.size()));
    }
    throw new IllegalStateException("Missing schematic variant");
  }

  boolean place(World world, Schematic schematic, int x, int surface, int z) {
    long bottom = (long) surface + 1 + yOffset;
    if (bottom < world.getMinHeight() || bottom + schematic.height() > world.getMaxHeight()) return false;
    StructureFootprint footprint = StructureFootprint.at(x, z, schematic);
    var chunks = footprint.availableChunks(world, minDistance);
    if (chunks.isEmpty()) return false;
    if (!replaceBlocks && !fits(world, schematic, x, (int) bottom, z, surface)) return false;
    chunks.forEach(footprint::reserve);
    for (var cell : schematic.blocks()) {
      world.getBlockAt(x + cell.x(), (int) bottom + cell.y(), z + cell.z()).setBlockData(cell.data(), false);
    }
    return true;
  }

  private boolean fits(World world, Schematic schematic, int x, int y, int z, int surface) {
    for (var cell : schematic.blocks()) {
      int targetY = y + cell.y();
      Material type = world.getBlockAt(x + cell.x(), targetY, z + cell.z()).getType();
      if (!type.isAir() && !(targetY <= surface && placeOn.contains(type))) return false;
    }
    return true;
  }
}
