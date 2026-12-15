package zone.vao.nexoAddon.populators;

import lombok.AccessLevel;
import lombok.Getter;
import org.bukkit.block.Biome;
import org.bukkit.generator.BlockPopulator;
import org.bukkit.generator.LimitedRegion;
import org.bukkit.generator.WorldInfo;
import org.bukkit.util.noise.SimplexNoiseGenerator;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Random;
import java.util.Set;

@Getter
public class BiomePopulator extends BlockPopulator {

  private final String id;
  private final Biome biome;
  private final List<String> worldNames;
  private final BiomeFilter biomes;
  private final int minY;
  private final int maxY;
  private final double chance;
  @Getter(AccessLevel.NONE)
  private final BiomeNoise noise;

  public BiomePopulator(String id, Biome biome, List<String> worldNames, BiomeFilter biomes, int minY, int maxY, double chance) {
    this(id, biome, worldNames, biomes, minY, maxY, chance, null);
  }

  private BiomePopulator(String id, Biome biome, List<String> worldNames, BiomeFilter biomes, int minY, int maxY,
                         double chance, BiomeNoise noise) {
    this.id = id;
    this.biome = biome;
    this.worldNames = List.copyOf(worldNames);
    this.biomes = biomes;
    this.minY = minY;
    this.maxY = maxY;
    this.chance = chance;
    this.noise = noise;
  }

  public static BiomePopulator noise(List<BiomePopulator> rules, int scale, long seed) {
    BiomePopulator first = rules.getFirst();
    for (BiomePopulator rule : rules) {
      if (rule.minY != first.minY || rule.maxY != first.maxY || !rule.biomes.equals(first.biomes)
          || !Set.copyOf(rule.worldNames).equals(Set.copyOf(first.worldNames))) {
        throw new IllegalArgumentException("Grouped rules must share worlds, biomes, minY and maxY");
      }
    }
    return new BiomePopulator(first.id, first.biome, first.worldNames, first.biomes, first.minY, first.maxY,
        rules.stream().mapToDouble(BiomePopulator::getChance).sum(), new BiomeNoise(scale, seed, rules));
  }

  public boolean appliesToWorld(String worldName) {
    return worldNames.stream().anyMatch(name -> name.equalsIgnoreCase("all") || name.equals(worldName));
  }

  @Override
  public void populate(@NotNull WorldInfo worldInfo, @NotNull Random random, int chunkX, int chunkZ, @NotNull LimitedRegion limitedRegion) {
    populate(worldInfo, random, chunkX, chunkZ, new LimitedPopulationRegion(limitedRegion));
  }

  public boolean populate(WorldInfo worldInfo, Random random, int chunkX, int chunkZ, PopulationRegion region) {
    if (!appliesToWorld(worldInfo.getName())) return false;
    if (noise == null && random.nextDouble() >= chance) return false;

    int bottom = Math.max(minY, worldInfo.getMinHeight());
    int top = Math.min(maxY, worldInfo.getMaxHeight() - 1);
    if (bottom > top) return false;

    int startX = chunkX << 4;
    int startZ = chunkZ << 4;
    int startY = (bottom >> 2) << 2;
    SimplexNoiseGenerator generator = noise == null ? null : noise.generator(worldInfo.getSeed());
    boolean changed = false;

    for (int x = startX; x < startX + 16; x += 4) {
      for (int z = startZ; z < startZ + 16; z += 4) {
        Biome target = noise == null ? biome : noise.select(generator, x, z);
        if (target == null) continue;
        for (int y = startY; y <= top; y += 4) {
          if (!region.contains(x, y, z)) continue;
          Biome original = region.getBiome(x, y, z);
          if (target.equals(original) || !biomes.matches(original)) continue;

          region.setBiome(x, y, z, target);
          changed = true;
        }
      }
    }
    return changed;
  }
}
