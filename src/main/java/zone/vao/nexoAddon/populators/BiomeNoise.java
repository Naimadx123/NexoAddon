package zone.vao.nexoAddon.populators;

import org.bukkit.block.Biome;
import org.bukkit.util.noise.SimplexNoiseGenerator;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

final class BiomeNoise {
  private static final double[] QUANTILES = sampleDistribution();

  private final int scale;
  private final long seed;
  private final List<Band> bands;
  private final Map<Long, SimplexNoiseGenerator> generators = new ConcurrentHashMap<>();

  BiomeNoise(int scale, long seed, List<BiomePopulator> rules) {
    if (scale <= 0) throw new IllegalArgumentException("generation.scale must be positive");
    this.scale = scale;
    this.seed = seed;
    List<Band> ranges = new ArrayList<>();
    double total = 0;
    for (BiomePopulator rule : rules) {
      total += rule.getChance();
      if (total > 1.0 + 1e-12) throw new IllegalArgumentException("Combined group chance exceeds 1.0");
      if (rule.getChance() > 0) ranges.add(new Band(threshold(total), rule.getBiome()));
    }
    bands = List.copyOf(ranges);
  }

  SimplexNoiseGenerator generator(long worldSeed) {
    return generators.computeIfAbsent(worldSeed,
        key -> new SimplexNoiseGenerator(new SplittableRandom(key ^ seed).nextLong()));
  }

  Biome select(SimplexNoiseGenerator generator, int x, int z) {
    double value = generator.noise((double) x / scale, (double) z / scale);
    for (Band band : bands) {
      if (value < band.threshold()) return band.biome();
    }
    return null;
  }

  private static double threshold(double probability) {
    if (probability >= 1.0 - 1e-12) return Double.POSITIVE_INFINITY;
    return QUANTILES[(int) (probability * QUANTILES.length)];
  }

  private static double[] sampleDistribution() {
    SimplexNoiseGenerator generator = new SimplexNoiseGenerator(0L);
    SplittableRandom random = new SplittableRandom(0L);
    double[] samples = new double[65536];
    for (int i = 0; i < samples.length; i++) {
      samples[i] = generator.noise(random.nextDouble(256), random.nextDouble(256));
    }
    Arrays.sort(samples);
    return samples;
  }

  private record Band(double threshold, Biome biome) {}
}
