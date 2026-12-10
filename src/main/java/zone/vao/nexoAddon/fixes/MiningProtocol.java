package zone.vao.nexoAddon.fixes;

import com.github.retrooper.packetevents.protocol.player.ClientVersion;

final class MiningProtocol {
  private MiningProtocol() {}

  static boolean supports(int protocol) {
    return protocol >= ClientVersion.V_1_21_4.getProtocolVersion()
        && protocol <= ClientVersion.getLatest().getProtocolVersion()
        && ClientVersion.getById(protocol).getProtocolVersion() == protocol;
  }
}
