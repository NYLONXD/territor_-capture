package com.genoma.territoryconqueror.online

import com.genoma.territoryconqueror.core.model.GameConfig
import com.genoma.territoryconqueror.core.net.SnapshotFrame
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * An online match as this phone sees it: the server's config, everyone's names, which player is
 * ours, and the snapshots received so far. The network thread adds frames; the game thread
 * ([com.genoma.territoryconqueror.game.NetworkDriver]) takes them.
 *
 * A reconnect during a match creates a new NetworkMatch (the server resends the start and a full
 * snapshot), so each instance sees one gap-free stream.
 */
class NetworkMatch(
    val config: GameConfig,
    val names: List<String>,
    /** Character ids, indexed by player id. */
    val characters: List<String>,
    val localPlayerId: Int,
) {
    val frames = ConcurrentLinkedQueue<SnapshotFrame>()
}
