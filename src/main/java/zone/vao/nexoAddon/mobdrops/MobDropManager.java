package zone.vao.nexoAddon.mobdrops;

import com.nexomc.nexo.api.NexoItems;
import com.nexomc.nexo.items.ItemBuilder;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.ItemStack;
import zone.vao.nexoAddon.NexoAddon;

import java.io.File;
import java.math.BigDecimal;
import java.util.*;

public class MobDropManager {

  private static final String DIRECTORY = "mob_drops";
  private static final String EXAMPLE_FILE = "example.yml";

  private final NexoAddon plugin;
  private volatile List<MobDropRule> rules = List.of();

  public MobDropManager(NexoAddon plugin) {
    this.plugin = plugin;
  }

  public void saveDefaults() {
    File directory = new File(plugin.getDataFolder(), DIRECTORY);
    if (directory.exists()) return;
    if (!directory.mkdirs()) {
      plugin.getLogger().severe("Failed to create " + DIRECTORY + " directory.");
      return;
    }
    plugin.saveResource(DIRECTORY + "/" + EXAMPLE_FILE, false);
  }

  public void load() {
    saveDefaults();
    if (!plugin.getGlobalConfig().getBoolean("mob_drops.enabled", true)) {
      rules = List.of();
      plugin.getLogger().info("Custom mob drops are disabled in config.yml.");
      return;
    }
    File dataFolder = plugin.getDataFolder();
    List<File> files = new ArrayList<>();
    collectYamlFiles(new File(dataFolder, DIRECTORY), files);

    List<MobDropRule> loaded = new ArrayList<>();
    Map<String, String> seenIds = new HashMap<>();
    for (File file : files) {
      String fileName = dataFolder.toPath().relativize(file.toPath()).toString();
      FileConfiguration config = YamlConfiguration.loadConfiguration(file);
      for (String id : config.getKeys(false)) {
        ConfigurationSection section = config.getConfigurationSection(id);
        if (section == null || !section.getBoolean("enabled", true)) continue;
        String previous = seenIds.putIfAbsent(id, fileName);
        if (previous != null)
          warn("Mob drop rule `" + id + "` in " + fileName + " has the same id as one in " + previous + ". Both are used.");
        MobDropRule rule = parseRule(id, section, fileName);
        if (rule != null) loaded.add(rule);
      }
    }

    rules = List.copyOf(loaded);
    plugin.getLogger().info("Loaded " + rules.size() + " mob drop rule(s).");
  }

  private static void collectYamlFiles(File directory, List<File> into) {
    File[] children = directory.listFiles();
    if (children == null) return;
    Arrays.sort(children);
    for (File child : children) {
      if (child.isDirectory()) collectYamlFiles(child, into);
      else if (child.getName().endsWith(".yml") || child.getName().endsWith(".yaml")) into.add(child);
    }
  }

  public boolean isEmpty() {
    return rules.isEmpty();
  }

  public List<MobDropRule> matching(LivingEntity entity, String mythicMobType) {
    List<MobDropRule> current = rules;
    if (current.isEmpty()) return List.of();
    List<MobDropRule> result = new ArrayList<>();
    for (MobDropRule rule : current) {
      if (rule.matches(entity, mythicMobType)) result.add(rule);
    }
    return result;
  }

  private MobDropRule parseRule(String id, ConfigurationSection section, String fileName) {
    String where = "mob drop rule `" + id + "` (" + fileName + ")";
    if (!hasValidFilters(section, where)) return null;

    Set<EntityType> entities = parseEntityTypes(section, where);
    Set<String> mythicMobs = parseMythicMobs(section, where);
    Set<String> tags = lowercase(section.getStringList("tags"));
    Set<String> worlds = lowercase(section.getStringList("worlds"));

    if (!hasValidSelector(section, entities, mythicMobs, tags)) {
      warn(where + " has no valid mob selector. Skipping.");
      return null;
    }

    int[] experience = parseRange(section.get("experience"), 0);
    if (experience == null) {
      warn("Invalid `experience` in " + where + ". Using 0.");
      experience = new int[]{0, 0};
    }

    boolean overrideDrops = section.getBoolean("override_default_drops", false);
    boolean overrideExperience = section.getBoolean("override_default_experience", false);
    List<MobDrop> drops = parseDrops(section, where, overrideDrops);
    if (drops == null) return null;
    if (drops.isEmpty() && !overrideDrops && !overrideExperience && experience[1] <= 0) {
      warn(where + " has no valid drops. Skipping.");
      return null;
    }

    return new MobDropRule(
        id,
        entities,
        mythicMobs,
        tags,
        worlds,
        section.getBoolean("require_player_kill", false),
        section.getBoolean("exclude_spawner_mobs", false),
        overrideDrops,
        overrideExperience,
        experience[0],
        experience[1],
        drops
    );
  }

  private boolean hasValidFilters(ConfigurationSection section, String where) {
    for (String key : List.of("entities", "mythic_mobs", "tags", "worlds")) {
      if (!section.contains(key)) continue;
      List<?> values = section.getList(key);
      if (values == null || !values.stream().allMatch(value -> value instanceof String && !value.toString().isBlank())) {
        warn("Expected a list of non-blank names for `" + key + "` in " + where + ". Skipping.");
        return false;
      }
    }
    for (String key : List.of("require_player_kill", "exclude_spawner_mobs")) {
      if (section.contains(key) && !section.isBoolean(key)) {
        warn("Expected true or false for `" + key + "` in " + where + ". Skipping.");
        return false;
      }
    }
    return true;
  }

  private Set<EntityType> parseEntityTypes(ConfigurationSection section, String where) {
    Set<EntityType> entities = new HashSet<>();
    for (String name : section.getStringList("entities")) {
      EntityType type = parseEntityType(name);
      if (type == null) warn("Unknown entity type `" + name + "` in " + where + ".");
      else entities.add(type);
    }
    return Set.copyOf(entities);
  }

  private Set<String> parseMythicMobs(ConfigurationSection section, String where) {
    Set<String> mythicMobs = lowercase(section.getStringList("mythic_mobs"));
    if (!mythicMobs.isEmpty() && !plugin.isMythicMobsLoaded())
      warn("MythicMobs is not loaded, `mythic_mobs` in " + where + " will never match.");
    return mythicMobs;
  }

  static boolean hasValidSelector(ConfigurationSection section, Set<EntityType> entities, Set<String> mythicMobs, Set<String> tags) {
    if (!entities.isEmpty() || !mythicMobs.isEmpty()) return true;
    if (tags.isEmpty()) return false;
    if (!section.contains("entities")) return true;

    List<?> configuredEntities = section.getList("entities");
    return configuredEntities != null && configuredEntities.isEmpty();
  }

  private List<MobDrop> parseDrops(ConfigurationSection section, String where, boolean overrideDrops) {
    List<MobDrop> drops = new ArrayList<>();
    List<Map<?, ?>> dropMaps = section.getMapList("drops");
    for (int i = 0; i < dropMaps.size(); i++) {
      MobDrop drop = parseDrop(dropMaps.get(i), where + " drop #" + (i + 1));
      if (drop != null) drops.add(drop);
    }
    if (overrideDrops && drops.isEmpty() && section.contains("drops")) {
      List<?> configuredDrops = section.getList("drops");
      if (configuredDrops == null || !configuredDrops.isEmpty()) {
        warn(where + " has no valid replacement drops. Skipping.");
        return null;
      }
    }
    return List.copyOf(drops);
  }

  private MobDrop parseDrop(Map<?, ?> map, String where) {
    Object rawItem = map.get("item");
    if (rawItem == null) {
      warn("Missing `item` in " + where + ".");
      return null;
    }
    String itemId = rawItem.toString().trim();
    ItemStack template = resolveItem(itemId);
    if (template == null) {
      warn("Unknown item `" + itemId + "` in " + where + ". It is neither a Nexo item nor a vanilla material.");
      return null;
    }

    int[] amount = parseRange(map.get("amount"), 1);
    if (amount == null) {
      warn("Invalid `amount` in " + where + ". Using 1.");
      amount = new int[]{1, 1};
    }

    double chance = parseDouble(map.get("chance"), 1.0);
    double lootingBonus = parseDouble(map.get("looting_bonus"), 0.0);
    if (!Double.isFinite(chance) || chance < 0.0 || chance > 1.0) {
      warn("`chance` in " + where + " must be between 0.0 and 1.0. Skipping.");
      return null;
    }

    return new MobDrop(itemId, template, amount[0], amount[1], chance, Double.isFinite(lootingBonus) ? lootingBonus : 0.0);
  }

  public static ItemStack resolveItem(String id) {
    String lower = id.toLowerCase(Locale.ROOT);
    if (lower.startsWith("nexo:")) return nexoItem(id.substring(5));
    if (lower.startsWith("minecraft:")) return vanillaItem(id.substring(10));

    ItemStack nexo = nexoItem(id);
    return nexo != null ? nexo : vanillaItem(id);
  }

  private static ItemStack nexoItem(String id) {
    if (!NexoItems.exists(id)) return null;
    ItemBuilder builder = NexoItems.itemFromId(id);
    return builder == null ? null : builder.build();
  }

  private static ItemStack vanillaItem(String name) {
    Material material = Material.matchMaterial(name);
    if (material == null || !material.isItem() || material.isAir()) return null;
    return new ItemStack(material);
  }

  private static EntityType parseEntityType(String name) {
    String normalized = name.trim().toLowerCase(Locale.ROOT);
    NamespacedKey key = NamespacedKey.fromString(normalized);
    if (key == null) return null;
    return Registry.ENTITY_TYPE.get(key);
  }

  private static int[] parseRange(Object value, int defaultValue) {
    if (value == null) return new int[]{defaultValue, defaultValue};
    String text = value.toString().trim();
    try {
      if (value instanceof Number) {
        int amount = new BigDecimal(text).intValueExact();
        return amount < 0 ? null : new int[]{amount, amount};
      }
      int separator = text.indexOf('-', 1);
      if (separator < 0) {
        int amount = Integer.parseInt(text);
        return amount < 0 ? null : new int[]{amount, amount};
      }
      int first = Integer.parseInt(text.substring(0, separator).trim());
      int second = Integer.parseInt(text.substring(separator + 1).trim());
      int min = Math.min(first, second);
      int max = Math.max(first, second);
      return min < 0 ? null : new int[]{min, max};
    } catch (NumberFormatException | ArithmeticException e) {
      return null;
    }
  }

  private static double parseDouble(Object value, double defaultValue) {
    if (value == null) return defaultValue;
    if (value instanceof Number number) return number.doubleValue();
    try {
      return Double.parseDouble(value.toString().trim());
    } catch (NumberFormatException e) {
      return Double.NaN;
    }
  }

  private static Set<String> lowercase(List<String> values) {
    Set<String> result = new HashSet<>();
    for (String value : values) {
      if (value != null && !value.isBlank()) result.add(value.trim().toLowerCase(Locale.ROOT));
    }
    return Set.copyOf(result);
  }

  private void warn(String message) {
    plugin.getLogger().warning(message);
  }
}
