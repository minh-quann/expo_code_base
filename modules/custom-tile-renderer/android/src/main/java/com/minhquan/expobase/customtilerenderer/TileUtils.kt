package com.minhquan.expobase.customtilerenderer

import kotlin.math.*

data class BoundingBox(
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double
) {
    fun intersects(other: BoundingBox): Boolean {
        return this.maxLat >= other.minLat &&
                this.minLat <= other.maxLat &&
                this.maxLng >= other.minLng &&
                this.minLng <= other.maxLng
    }

    fun contains(lat: Double, lng: Double): Boolean {
        return lat in minLat..maxLat && lng in minLng..maxLng
    }
}

object TileUtils {
    const val TILE_SIZE = 256.0

    /**
     * Compute geographical bounding box (lat/lng) for a Slippy map tile (x, y, zoom).
     */
    fun tileToBounds(x: Int, y: Int, zoom: Int): BoundingBox {
        val n = 2.0.pow(zoom.toDouble())
        val minLng = x / n * 360.0 - 180.0
        val maxLng = (x + 1) / n * 360.0 - 180.0

        val maxLatRad = atan(sinh(Math.PI * (1.0 - 2.0 * y / n)))
        val maxLat = maxLatRad * 180.0 / Math.PI

        val minLatRad = atan(sinh(Math.PI * (1.0 - 2.0 * (y + 1) / n)))
        val minLat = minLatRad * 180.0 / Math.PI

        return BoundingBox(
            minLat = min(minLat, maxLat),
            maxLat = max(minLat, maxLat),
            minLng = min(minLng, maxLng),
            maxLng = max(minLng, maxLng)
        )
    }

    /**
     * Convert geographical coordinate (latitude, longitude) to local pixel coordinates
     * inside the tile (x, y) at the specified zoom level.
     */
    fun latLngToTilePixel(lat: Double, lng: Double, tileX: Int, tileY: Int, zoom: Int): Pair<Float, Float> {
        val n = 2.0.pow(zoom.toDouble())
        val xWorld = (lng + 180.0) / 360.0 * n

        val latRad = Math.toRadians(lat.coerceIn(-85.05112878, 85.05112878))
        val yRad = ln(tan(Math.PI / 4.0 + latRad / 2.0))
        val yWorld = (1.0 - yRad / Math.PI) / 2.0 * n

        val px = ((xWorld - tileX) * TILE_SIZE).toFloat()
        val py = ((yWorld - tileY) * TILE_SIZE).toFloat()

        return Pair(px, py)
    }

    /**
     * Standard Ray-Casting algorithm to test if a point is inside a polygon ring.
     * ring is an array of [lat, lng].
     */
    fun isPointInRing(lat: Double, lng: Double, ring: List<DoubleArray>): Boolean {
        var inside = false
        val n = ring.size
        if (n < 3) return false

        var j = n - 1
        for (i in 0 until n) {
            val xi = ring[i][1] // longitude
            val yi = ring[i][0] // latitude
            val xj = ring[j][1]
            val yj = ring[j][0]

            val intersect = ((yi > lat) != (yj > lat)) &&
                    (lng < (xj - xi) * (lat - yi) / (yj - yi) + xi)
            if (intersect) {
                inside = !inside
            }
            j = i
        }
        return inside
    }
}
