package com.genoma.territoryconqueror.core.model

/**
 * How large the round page is. The order is part of the network protocol: only add at the end.
 *
 * @property cells the page's diameter in cells ([GameConfig.boardSize]; the protocol allows 255 at most).
 */
enum class MapSize(val cells: Int) {
    SMALL(150),

    /** The page every match was played on before there was a choice. */
    MEDIUM(200),
    LARGE(240),
}
