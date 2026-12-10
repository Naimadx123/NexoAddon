package zone.vao.nexoAddon.fixes;

import com.nexomc.nexo.api.NexoBlocks;
import org.bukkit.Material;
import org.bukkit.block.Block;

import java.util.function.IntPredicate;

final class NoteBlockTarget {
  private NoteBlockTarget() {}

  static boolean matches(Block block) {
    var world = block.getWorld();
    return matches(block.getY(), world.getMinHeight(), world.getMaxHeight(), offset -> {
      Block candidate = offset == 0 ? block : block.getRelative(0, offset, 0);
      return candidate.getType() == Material.NOTE_BLOCK && NexoBlocks.isNexoNoteBlock(candidate);
    });
  }

  static boolean matches(int y, int minY, int maxY, IntPredicate customAtOffset) {
    return customAtOffset.test(0)
        || (y > minY && customAtOffset.test(-1))
        || (y < maxY - 1 && customAtOffset.test(1));
  }
}
