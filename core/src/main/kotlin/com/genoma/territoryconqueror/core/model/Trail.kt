package com.genoma.territoryconqueror.core.model

/**
 * The line a player is drawing: an ordered list of points in board coordinates, from where they
 * left their territory to (almost) where they are now. Grows as needed; no per-point objects.
 *
 * Points are stored in steps of 1/[PRECISION] of a cell, the precision used over the network, so a
 * client's copy is exactly the server's.
 */
class Trail {
    private var xs = FloatArray(64)
    private var ys = FloatArray(64)

    var size: Int = 0
        private set

    // Bounding box, so that far-away trails are skipped without looking at every point.
    private var minX = 0f
    private var minY = 0f
    private var maxX = 0f
    private var maxY = 0f

    fun x(index: Int): Float = xs[index]
    fun y(index: Int): Float = ys[index]

    fun add(x: Float, y: Float) {
        if (size == xs.size) {
            xs = xs.copyOf(size * 2)
            ys = ys.copyOf(size * 2)
        }
        val px = quantize(x)
        val py = quantize(y)
        if (size == 0) {
            minX = px; maxX = px; minY = py; maxY = py
        } else {
            if (px < minX) minX = px
            if (px > maxX) maxX = px
            if (py < minY) minY = py
            if (py > maxY) maxY = py
        }
        xs[size] = px
        ys[size] = py
        size++
    }

    fun clear() {
        size = 0
    }

    /** Keeps only the first [count] points. (The bounding box may stay larger than needed.) */
    fun truncate(count: Int) {
        require(count in 0..size) { "Cannot keep $count of $size points" }
        size = count
    }

    /** False if (x, y) is certainly more than [margin] away from every point. */
    fun mayBeNear(x: Float, y: Float, margin: Float): Boolean =
        size > 0 && x >= minX - margin && x <= maxX + margin && y >= minY - margin && y <= maxY + margin

    companion object {
        const val PRECISION = 256f

        fun quantize(value: Float): Float = (value * PRECISION + 0.5f).toInt() / PRECISION
    }
}
