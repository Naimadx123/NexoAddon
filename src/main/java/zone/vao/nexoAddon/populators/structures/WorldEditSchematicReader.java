package zone.vao.nexoAddon.populators.structures;

import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats;
import com.sk89q.worldedit.world.block.BlockState;
import org.bukkit.Bukkit;
import org.bukkit.block.data.BlockData;

import java.io.Closeable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;

final class WorldEditSchematicReader {
  static Schematic read(Path file) throws IOException {
    var format = ClipboardFormats.findByFile(file.toFile());
    if (format == null) throw new IOException("Unknown schematic format: " + file.getFileName());
    try (var stream = Files.newInputStream(file); var reader = format.getReader(stream)) {
      var clipboard = reader.read();
      try {
        return convert(clipboard);
      } finally {
        if (clipboard instanceof Closeable resource) resource.close();
      }
    }
  }

  private static Schematic convert(Clipboard clipboard) {
    var palette = new HashMap<BlockState, BlockData>();
    var builder = new Schematic.Builder();
    for (var point : clipboard.getRegion()) {
      BlockData data = palette.computeIfAbsent(clipboard.getBlock(point),
          state -> Bukkit.createBlockData(state.getAsString()));
      builder.add(point.getX(), point.getY(), point.getZ(), data);
    }
    var origin = clipboard.getOrigin();
    return builder.build(origin.getX(), origin.getZ());
  }
}
