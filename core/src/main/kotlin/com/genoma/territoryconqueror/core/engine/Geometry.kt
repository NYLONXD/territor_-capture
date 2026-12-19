package com.genoma.territoryconqueror.core.engine

/** Small plane-geometry helpers for trails and collisions. No allocations. */
internal object Geometry {

    fun distanceSquaredToSegment(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val abx = bx - ax
        val aby = by - ay
        val lengthSquared = abx * abx + aby * aby
        val t = if (lengthSquared == 0f) 0f else (((px - ax) * abx + (py - ay) * aby) / lengthSquared).coerceIn(0f, 1f)
        val dx = px - (ax + abx * t)
        val dy = py - (ay + aby * t)
        return dx * dx + dy * dy
    }

    /** True if the segments a-b and c-d properly cross (touching end points do not count). */
    fun segmentsCross(
        ax: Float, ay: Float, bx: Float, by: Float,
        cx: Float, cy: Float, dx: Float, dy: Float,
    ): Boolean {
        val d1 = side(cx, cy, dx, dy, ax, ay)
        val d2 = side(cx, cy, dx, dy, bx, by)
        val d3 = side(ax, ay, bx, by, cx, cy)
        val d4 = side(ax, ay, bx, by, dx, dy)
        return (d1 > 0) != (d2 > 0) && (d3 > 0) != (d4 > 0) && d1 != 0f && d2 != 0f && d3 != 0f && d4 != 0f
    }

    /** Which side of the line a-b the point p lies on (the sign of the cross product). */
    private fun side(ax: Float, ay: Float, bx: Float, by: Float, px: Float, py: Float): Float =
        (bx - ax) * (py - ay) - (by - ay) * (px - ax)
}
