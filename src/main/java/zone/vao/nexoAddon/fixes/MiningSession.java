package zone.vao.nexoAddon.fixes;

import java.util.concurrent.atomic.AtomicReference;

final class MiningSession {
  private enum Phase { WAITING, CONFIRMED, FINISHING, DENIED, ENDED }

  private final AtomicReference<Phase> phase = new AtomicReference<>(Phase.WAITING);

  void confirm() {
    phase.compareAndSet(Phase.WAITING, Phase.CONFIRMED);
  }

  boolean beginFinish(float progress) {
    return progress >= 1 && phase.compareAndSet(Phase.CONFIRMED, Phase.FINISHING);
  }

  void end() {
    phase.set(Phase.ENDED);
  }

  boolean denyUntilRelease() {
    return phase.compareAndSet(Phase.FINISHING, Phase.DENIED);
  }

  boolean denied() {
    return phase.get() == Phase.DENIED;
  }

  boolean finishing() {
    return phase.get() == Phase.FINISHING;
  }

  boolean active() {
    Phase current = phase.get();
    return current == Phase.WAITING || current == Phase.CONFIRMED;
  }

  boolean waiting() {
    return phase.get() == Phase.WAITING;
  }
}
