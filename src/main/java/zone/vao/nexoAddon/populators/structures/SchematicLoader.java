package zone.vao.nexoAddon.populators.structures;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import zone.vao.nexoAddon.populators.structures.StructurePopulator.Variant;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class SchematicLoader {
  private final Path directory;
  private final Map<Path, List<Schematic>> cache = new HashMap<>();

  public SchematicLoader(Path directory) {
    this.directory = directory;
  }

  public List<Variant> load(ConfigurationSection section) throws IOException {
    boolean rotate = section.getBoolean("random_rotation", false);
    if (section.contains("schematic") == section.contains("schematics")) {
      throw new IllegalArgumentException("Specify either schematic or schematics");
    }
    if (section.isString("schematic")) return List.of(variant(section.getString("schematic"), 1, rotate));
    List<Variant> variants = new ArrayList<>();
    for (Object value : section.getList("schematics", List.of())) {
      if (!(value instanceof Map<?, ?> entry) || !(entry.get("file") instanceof String file)) {
        throw new IllegalArgumentException("Each schematic requires a file");
      }
      int weight = entry.containsKey("weight") ? Integer.parseInt(String.valueOf(entry.get("weight"))) : 1;
      if (weight <= 0) throw new IllegalArgumentException("Schematic weights must be positive");
      variants.add(variant(file, weight, rotate));
    }
    if (variants.isEmpty()) throw new IllegalArgumentException("No schematics specified");
    return List.copyOf(variants);
  }

  private Variant variant(String file, int weight, boolean rotate) throws IOException {
    String name = file.toLowerCase(Locale.ROOT);
    if (!name.endsWith(".schem") && !name.endsWith(".schematic")) {
      throw new IllegalArgumentException("Expected .schem or .schematic: " + file);
    }
    Path root = directory.toRealPath();
    Path path = root.resolve(file).normalize();
    if (!path.startsWith(root) || !Files.isRegularFile(path) || !path.toRealPath().startsWith(root)) {
      throw new IOException("Missing or invalid schematic: " + file);
    }
    var plugins = Bukkit.getPluginManager();
    if (!plugins.isPluginEnabled("WorldEdit") && !plugins.isPluginEnabled("FastAsyncWorldEdit")) {
      throw new IllegalArgumentException("Install WorldEdit or FastAsyncWorldEdit to load schematics");
    }
    List<Schematic> rotations = cache.get(path);
    if (rotations == null) {
      rotations = new ArrayList<>();
      rotations.add(WorldEditSchematicReader.read(path));
      cache.put(path, rotations);
    }
    if (rotate) {
      while (rotations.size() < 4) rotations.add(rotations.getLast().rotate());
    }
    return new Variant(rotate ? List.copyOf(rotations) : List.of(rotations.getFirst()), weight);
  }
}
