package zone.vao.nexoAddon.utils;

import com.nexomc.nexo.api.NexoBlocks;
import com.nexomc.nexo.api.NexoFurniture;
import com.nexomc.nexo.mechanics.custom_block.CustomBlockMechanic;
import com.nexomc.nexo.mechanics.custom_block.noteblock.NoteBlockMechanic;
import com.nexomc.nexo.mechanics.custom_block.stringblock.StringBlockMechanic;
import com.nexomc.nexo.mechanics.furniture.FurnitureMechanic;
import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import zone.vao.nexoAddon.populators.*;
import zone.vao.nexoAddon.populators.structures.SchematicLoader;
import zone.vao.nexoAddon.populators.structures.StructurePopulator;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.*;
import java.util.logging.Logger;

public class PopulatorsConfigUtil {

  private final File populatorsDir;
  private final File blocksDir;
  private final File biomesDir;
  private final File structuresDir;
  private final File schematicsDir;
  private final ClassLoader pluginClassLoader;
  private final Logger logger;
  private final boolean nexoItemsReady;

  public PopulatorsConfigUtil(File pluginDirectory, ClassLoader pluginClassLoader, Logger logger) {
    this(pluginDirectory, pluginClassLoader, logger, true);
  }

  public PopulatorsConfigUtil(File pluginDirectory, ClassLoader pluginClassLoader, Logger logger, boolean nexoItemsReady) {
    this.nexoItemsReady = nexoItemsReady;
    populatorsDir = new File(pluginDirectory, "populators");
    blocksDir = new File(populatorsDir, "blocks");
    biomesDir = new File(populatorsDir, "biomes");
    structuresDir = new File(populatorsDir, "structures");
    schematicsDir = new File(pluginDirectory, "schematics");
    this.pluginClassLoader = pluginClassLoader;
    this.logger = logger;
    createPopulatorFiles();
  }

  private void createPopulatorFiles() {
    try {
      Files.createDirectories(blocksDir.toPath());
      Files.createDirectories(biomesDir.toPath());
      Files.createDirectories(structuresDir.toPath());
      Files.createDirectories(schematicsDir.toPath());
      copyResourceIfAbsent("block_populator.yml");
      copyResourceIfAbsent("biome_populator.yml");
      copyResourceIfAbsent("structure_populator.yml");
    } catch (IOException exception) {
      logError("Failed to create populator files: " + exception.getMessage());
    }
  }

  private void copyResourceIfAbsent(String name) throws IOException {
    File file = new File(populatorsDir, name);
    if (file.exists()) return;
    try (InputStream input = pluginClassLoader.getResourceAsStream(name)) {
      if (input != null) Files.copy(input, file.toPath());
    }
  }

  public List<FileConfiguration> loadPopulatorConfigs() {
    List<FileConfiguration> configs = new ArrayList<>(loadDirectory(populatorsDir, "biome_populator.yml", "structure_populator.yml"));
    configs.addAll(loadDirectory(blocksDir));
    return configs;
  }

  private List<FileConfiguration> loadDirectory(File directory, String... excluded) {
    Set<String> skip = Set.of(excluded);
    File[] files = directory.listFiles(file -> file.isFile() && file.getName().endsWith(".yml") && !skip.contains(file.getName()));
    if (files == null) return List.of();
    Arrays.sort(files, Comparator.comparing(File::getName));
    return Arrays.stream(files).map(file -> (FileConfiguration) YamlConfiguration.loadConfiguration(file)).toList();
  }

  public List<PopulatorDefinition> loadBlockPopulators() {
    List<PopulatorDefinition> result = new ArrayList<>();
    for (FileConfiguration config : loadPopulatorConfigs()) {
      for (String id : config.getKeys(false)) {
        ConfigurationSection section = config.getConfigurationSection(id);
        if (section == null || !section.getBoolean("enabled", true)) continue;
        // Keep vanilla world generation available until NexoItemsLoadedEvent reloads all rules.
        if (!nexoItemsReady && Material.matchMaterial(id) == null) continue;
        try {
          int minY = integer(section, "minY", 0);
          int maxY = integer(section, "maxY", 0);
          if (minY > maxY) throw new IllegalArgumentException("minY must not exceed maxY");
          double chance = probability(section, "chance", 0.1);
          double clusterChance = probability(section, "cluster_chance", 0.0);
          PopulatorRange iterations = PopulatorRange.parse(section.get("iterations", 50), true);
          PopulatorRange veinSize = PopulatorRange.parse(section.get("vein_size", 0), false);
          List<String> worlds = worlds(section);
          BiomeFilter biomes = biomes(section);
          PlacementRules placement = new PlacementRules(materials(section, "replace"), materials(section, "place_on"),
              materials(section, "place_below"), materials(section, "place_side"), section.getBoolean("air_only", false));
          if (placement.isEmpty()) throw new IllegalArgumentException("Specify replace, place_on, place_below or place_side");
          result.add(new PopulatorDefinition(item(id), minY, maxY, chance, iterations, veinSize, clusterChance, worlds, biomes, placement));
        } catch (IllegalArgumentException exception) {
          logError("Invalid populator `" + id + "`: " + exception.getMessage() + ". Skipping.");
        }
      }
    }
    return List.copyOf(result);
  }

  private List<FileConfiguration> configs(String name, File directory) {
    List<FileConfiguration> configs = new ArrayList<>();
    File root = new File(populatorsDir, name);
    if (root.exists()) configs.add(YamlConfiguration.loadConfiguration(root));
    configs.addAll(loadDirectory(directory));
    return configs;
  }

  public List<StructurePopulator> loadStructurePopulators() {
    List<StructurePopulator> result = new ArrayList<>();
    var loader = new SchematicLoader(schematicsDir.toPath());
    for (FileConfiguration config : configs("structure_populator.yml", structuresDir)) {
      for (String id : config.getKeys(false)) {
        ConfigurationSection section = config.getConfigurationSection(id);
        if (section == null || !section.getBoolean("enabled", true)) continue;
        try {
          result.add(structureRule(section, loader));
        } catch (IOException | RuntimeException | LinkageError exception) {
          logError("Invalid structure populator `" + id + "`: " + exception + ". Skipping.");
        }
      }
    }
    return List.copyOf(result);
  }

  private StructurePopulator structureRule(ConfigurationSection section, SchematicLoader loader) throws IOException {
    int minY = integer(section, "minY", Integer.MIN_VALUE);
    int maxY = integer(section, "maxY", Integer.MAX_VALUE);
    if (minY > maxY) throw new IllegalArgumentException("minY must not exceed maxY");
    int distance = integer(section, "min_distance", 0);
    if (distance < 0 || distance > 60000000) throw new IllegalArgumentException("Invalid min_distance");
    List<Material> ground = materials(section, "place_on");
    if (ground.isEmpty()) throw new IllegalArgumentException("Specify place_on");
    List<String> worlds = worlds(section);
    BiomeFilter biomes = biomes(section);
    PopulatorRange iterations = PopulatorRange.parse(section.get("iterations", 1), false);
    double chance = probability(section, "chance", 1);
    int offset = integer(section, "y_offset", 0);
    return new StructurePopulator(loader.load(section), worlds, biomes, iterations, chance, minY, maxY,
        ground, section.getBoolean("replace_blocks", false), distance, offset);
  }

  public List<BiomePopulator> loadBiomePopulatorsFromConfig() {
    List<FileConfiguration> configs = configs("biome_populator.yml", biomesDir);
    Map<String, List<ConfigurationSection>> groups = new LinkedHashMap<>();
    for (FileConfiguration config : configs) {
      for (String id : config.getKeys(false)) {
        ConfigurationSection section = config.getConfigurationSection(id);
        if (section == null || !section.getBoolean("enabled", true)) continue;
        String group = section.getString("generation.group", "").trim();
        String key = group.isEmpty() ? "rule:" + groups.size() : "group:" + group;
        groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(section);
      }
    }

    List<BiomePopulator> result = new ArrayList<>();
    for (List<ConfigurationSection> sections : groups.values()) {
      try {
        result.add(biomePopulator(sections));
      } catch (IllegalArgumentException exception) {
        List<String> ids = sections.stream().map(ConfigurationSection::getName).toList();
        logError("Invalid biome populator `" + String.join(", ", ids) + "`: " + exception.getMessage() + ". Skipping.");
      }
    }
    return List.copyOf(result);
  }

  private BiomePopulator biomePopulator(List<ConfigurationSection> sections) {
    ConfigurationSection first = sections.getFirst();
    BiomeGeneration generation = biomeGeneration(first);
    if (!generation.noise()) return biomeRule(first);
    List<BiomePopulator> rules = new ArrayList<>();
    rules.add(biomeRule(first));
    for (int i = 1; i < sections.size(); i++) {
      ConfigurationSection section = sections.get(i);
      if (!generation.equals(biomeGeneration(section))) {
        throw new IllegalArgumentException("Grouped rules must share generation.scale and generation.seed");
      }
      rules.add(biomeRule(section));
    }
    return BiomePopulator.noise(rules, generation.scale(), generation.seed());
  }

  private BiomePopulator biomeRule(ConfigurationSection section) {
    Biome target = biome(section.getString("biome", ""));
    int minY = integer(section, "minY", Integer.MIN_VALUE);
    int maxY = integer(section, "maxY", Integer.MAX_VALUE);
    if (minY > maxY) throw new IllegalArgumentException("minY must not exceed maxY");
    return new BiomePopulator(section.getName(), target, worlds(section), biomes(section), minY, maxY,
        probability(section, "chance", 1.0));
  }

  private BiomeGeneration biomeGeneration(ConfigurationSection section) {
    if (section.contains("generation") && !section.isConfigurationSection("generation")) {
      throw new IllegalArgumentException("generation must be a section");
    }
    String mode = section.getString("generation.mode", "RANDOM").trim();
    String group = section.getString("generation.group", "").trim();
    if (mode.equalsIgnoreCase("RANDOM")) {
      if (!group.isEmpty()) throw new IllegalArgumentException("generation.group requires NOISE mode");
      return new BiomeGeneration(false, 0, 0);
    }
    if (!mode.equalsIgnoreCase("NOISE")) throw new IllegalArgumentException("generation.mode must be RANDOM or NOISE");
    int scale = integer(section, "generation.scale", 256);
    String name = group.isEmpty() ? section.getName() : group;
    long seed = Long.parseLong(String.valueOf(section.get("generation.seed", name.hashCode())));
    return new BiomeGeneration(true, scale, seed);
  }

  private record BiomeGeneration(boolean noise, int scale, long seed) {}

  private PopulatorItem item(String id) {
    CustomBlockMechanic block = nexoItemsReady ? NexoBlocks.customBlockMechanic(id) : null;
    if (block != null) {
      // Nexo only assigns models to the children of a directional note block.
      if (block instanceof NoteBlockMechanic note && note.getDirectional() != null && note.getDirectional().isParentBlock()) {
        return PopulatorItem.directional(id, face -> {
          NoteBlockMechanic child = note.getDirectional().directionMechanic(face, null);
          return child == null ? null : child.getBlockData();
        });
      }
      StringBlockMechanic string = NexoBlocks.stringMechanic(id);
      if (block.getBlockData() == null) throw new IllegalArgumentException("Custom block has no block data");
      return new PopulatorItem(id, block.getBlockData().clone(),
          string != null && string.getTall() ? Material.TRIPWIRE.createBlockData() : null, null,
          string != null && string.isSapling() ? string.sapling().getNaturalGrowthTime() : null);
    }
    FurnitureMechanic furniture = nexoItemsReady ? NexoFurniture.furnitureMechanic(id) : null;
    if (furniture != null) return new PopulatorItem(id, null, null, furniture, null);
    Material material = Material.matchMaterial(id);
    if (material == null || !material.isBlock()) throw new IllegalArgumentException("Unknown block or furniture ID");
    return new PopulatorItem(id, material.createBlockData(), null, null, null);
  }

  private List<String> worlds(ConfigurationSection section) {
    List<String> names = strings(section, "worlds").stream().map(String::trim).filter(name -> !name.isEmpty()).distinct().toList();
    if (names.isEmpty()) throw new IllegalArgumentException("Specify at least one world");
    return names;
  }

  private BiomeFilter biomes(ConfigurationSection section) {
    Set<Biome> included = new HashSet<>();
    Set<Biome> excluded = new HashSet<>();
    for (String value : strings(section, "biomes")) {
      String name = value.trim();
      if (name.startsWith("!")) excluded.add(biome(name.substring(1)));
      else included.add(biome(name));
    }
    return new BiomeFilter(included, excluded);
  }

  private Biome biome(String name) {
    Biome biome = LiquidUtil.resolveBiome(name.trim().toLowerCase(Locale.ROOT));
    if (biome == null) throw new IllegalArgumentException("Unknown biome `" + name + "`");
    return biome;
  }

  private List<Material> materials(ConfigurationSection section, String key) {
    List<Material> result = new ArrayList<>();
    for (String name : strings(section, key)) {
      Material material = Material.matchMaterial(name.trim());
      if (material == null || !material.isBlock()) throw new IllegalArgumentException("Unknown block `" + name + "` in " + key);
      result.add(material);
    }
    return List.copyOf(result);
  }

  private int integer(ConfigurationSection section, String key, int defaultValue) {
    return Integer.parseInt(String.valueOf(section.get(key, defaultValue)));
  }

  private List<String> strings(ConfigurationSection section, String key) {
    Object value = section.get(key);
    if (value == null) return List.of();
    if (!(value instanceof List<?> list)) throw new IllegalArgumentException(key + " must be a list");
    List<String> result = new ArrayList<>();
    for (Object entry : list) {
      if (!(entry instanceof String text)) throw new IllegalArgumentException(key + " must contain strings");
      result.add(text);
    }
    return result;
  }

  private double probability(ConfigurationSection section, String key, double defaultValue) {
    double value = Double.parseDouble(String.valueOf(section.get(key, defaultValue)));
    if (!Double.isFinite(value) || value < 0.0 || value > 1.0) throw new IllegalArgumentException(key + " must be between 0.0 and 1.0");
    return value;
  }

  private void logError(String message) {
    logger.warning(message);
  }
}
