package zone.vao.nexoAddon.utils;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class ConfigUpdater {
  private ConfigUpdater() {}

  public static int addMissingDefaults(Path file, Reader resource) throws IOException, InvalidConfigurationException {
    Path target = file.toRealPath();
    YamlConfiguration current = new YamlConfiguration();
    current.load(target.toFile());
    YamlConfiguration defaults = new YamlConfiguration();
    defaults.load(resource);

    int added = merge(current, defaults);
    if (added == 0) return 0;

    Path temp = Files.createTempFile(target.getParent(), "config-", ".tmp");
    try {
      Files.copy(target, temp, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
      Files.writeString(temp, current.saveToString());
      try {
        Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } catch (AtomicMoveNotSupportedException e) {
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
      }
    } finally {
      Files.deleteIfExists(temp);
    }
    return added;
  }

  private static int merge(ConfigurationSection current, ConfigurationSection defaults) {
    int added = 0;
    for (String key : defaults.getKeys(false)) {
      boolean missing = !current.contains(key);
      ConfigurationSection section = defaults.getConfigurationSection(key);
      if (section != null) {
        ConfigurationSection child = missing ? current.createSection(key) : current.getConfigurationSection(key);
        if (child == null) continue;
        int childValues = merge(child, section);
        if (missing && childValues == 0) {
          current.set(key, null);
          continue;
        }
        added += childValues;
      } else if (missing) {
        current.set(key, defaults.get(key));
        added++;
      }
      if (missing) {
        current.setComments(key, defaults.getComments(key));
        current.setInlineComments(key, defaults.getInlineComments(key));
      }
    }
    return added;
  }
}
