package zone.vao.nexoAddon.utils;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class VersionUtil {

  public static boolean isVersionLessThan(String targetVersion) {
    String version = Bukkit.getBukkitVersion();
    return compareVersions(version, targetVersion) < 0;
  }

  public static boolean nexoVersionLessThan(String targetVersion) {
    String version = pluginVersion("Nexo");
    return version != null && compareVersions(version, targetVersion) < 0;
  }

  public static boolean nexoVersionInRange(String minimum, String maximum) {
    String version = pluginVersion("Nexo");
    return version != null && version.matches("[0-9]+(?:\\.[0-9]+)*")
        && compareVersions(version, minimum) >= 0 && compareVersions(version, maximum) <= 0;
  }

  public static boolean pluginVersionMatches(String pluginName, String release) {
    String version = pluginVersion(pluginName);
    return release.equals(version) || (version != null
        && (version.startsWith(release + "-") || version.startsWith(release + "+")));
  }

  private static String pluginVersion(String pluginName) {
    Plugin plugin = Bukkit.getPluginManager().getPlugin(pluginName);
    return plugin != null && plugin.isEnabled() ? plugin.getPluginMeta().getVersion() : null;
  }

  private static int compareVersions(String version, String targetVersion) {
    List<Integer> currentVersionNumbers = extractVersionNumbers(version);
    List<Integer> targetVersionNumbers = extractVersionNumbers(targetVersion);

    int length = Math.max(currentVersionNumbers.size(), targetVersionNumbers.size());

    for (int i = 0; i < length; i++) {
      int current = i < currentVersionNumbers.size() ? currentVersionNumbers.get(i) : 0;
      int target = i < targetVersionNumbers.size() ? targetVersionNumbers.get(i) : 0;

      if (current != target) return Integer.compare(current, target);
    }

    return 0;
  }

  private static List<Integer> extractVersionNumbers(String version) {
    List<Integer> numbers = new ArrayList<>();

    if (version == null || version.isBlank()) {
      return numbers;
    }

    String cleanVersion = version.split(" ")[0];
    cleanVersion = cleanVersion.split("-")[0];

    Matcher matcher = Pattern.compile("\\d+").matcher(cleanVersion);

    while (matcher.find()) {
      numbers.add(Integer.parseInt(matcher.group()));
    }

    return numbers;
  }
}
