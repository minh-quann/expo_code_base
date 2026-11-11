package com.minhquan.expobase.customtilerenderer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.LruCache
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap

data class RenderPolygon(
    val id: String,
    val coordinates: List<DoubleArray>, // [lat, lng]
    val holes: List<List<DoubleArray>>?,
    val fillColor: Int,
    val strokeColor: Int,
    val strokeWidth: Float,
    val bbox: BoundingBox,
    val properties: Map<String, Any?>
)

class TileRenderer {
    private val layerPolygons = ConcurrentHashMap<String, List<RenderPolygon>>()

    // In-memory 40MB LRU Cache for rendered tile PNG bytes
    private val tileCache = object : LruCache<String, ByteArray>(40 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ByteArray): Int {
            return value.size
        }
    }

    private val emptyTilePng: ByteArray

    init {
        // Pre-generate 256x256 empty transparent PNG
        val emptyBitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val stream = ByteArrayOutputStream()
        emptyBitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        emptyTilePng = stream.toByteArray()
        emptyBitmap.recycle()
    }

    fun setLayerPolygons(layerId: String, polygons: List<RenderPolygon>) {
        layerPolygons[layerId] = polygons
        // Clear cached tiles for this layer
        clearCacheForLayer(layerId)
    }

    fun clearLayer(layerId: String) {
        layerPolygons.remove(layerId)
        clearCacheForLayer(layerId)
    }

    private fun clearCacheForLayer(layerId: String) {
        val prefix = "$layerId:"
        val snapshot = tileCache.snapshot()
        for (key in snapshot.keys) {
            if (key.startsWith(prefix)) {
                tileCache.remove(key)
            }
        }
    }

    fun renderTile(layerId: String, x: Int, y: Int, zoom: Int): ByteArray {
        val cacheKey = "$layerId:$zoom:$x:$y"
        tileCache.get(cacheKey)?.let { return it }

        val polygons = layerPolygons[layerId]
        if (polygons.isNullOrEmpty()) {
            return emptyTilePng
        }

        val tileBounds = TileUtils.tileToBounds(x, y, zoom)

        // Spatial filter: keep only polygons intersecting current tile bounds
        val candidates = ArrayList<RenderPolygon>()
        for (p in polygons) {
            if (p.bbox.intersects(tileBounds)) {
                candidates.add(p)
            }
        }

        if (candidates.isEmpty()) {
            tileCache.put(cacheKey, emptyTilePng)
            return emptyTilePng
        }

        val bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        val path = Path()

        for (poly in candidates) {
            val outer = poly.coordinates
            if (outer.size < 3) continue

            path.reset()
            path.fillType = Path.FillType.EVEN_ODD

            // Outer ring
            val firstPt = TileUtils.latLngToTilePixel(outer[0][0], outer[0][1], x, y, zoom)
            path.moveTo(firstPt.first, firstPt.second)
            for (i in 1 until outer.size) {
                val pt = TileUtils.latLngToTilePixel(outer[i][0], outer[i][1], x, y, zoom)
                path.lineTo(pt.first, pt.second)
            }
            path.close()

            // Holes
            poly.holes?.forEach { hole ->
                if (hole.size >= 3) {
                    val hFirst = TileUtils.latLngToTilePixel(hole[0][0], hole[0][1], x, y, zoom)
                    path.moveTo(hFirst.first, hFirst.second)
                    for (j in 1 until hole.size) {
                        val pt = TileUtils.latLngToTilePixel(hole[j][0], hole[j][1], x, y, zoom)
                        path.lineTo(pt.first, pt.second)
                    }
                    path.close()
                }
            }

            // Fill pass
            fillPaint.color = poly.fillColor
            canvas.drawPath(path, fillPaint)

            // Stroke pass
            if (poly.strokeWidth > 0f) {
                strokePaint.color = poly.strokeColor
                strokePaint.strokeWidth = poly.strokeWidth
                canvas.drawPath(path, strokePaint)
            }
        }

        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        val bytes = stream.toByteArray()
        bitmap.recycle()

        tileCache.put(cacheKey, bytes)
        return bytes
    }

    /**
     * Find polygon at specific geographical coordinate (lat, lng).
     */
    fun findFeatureAt(layerId: String, lat: Double, lng: Double): RenderPolygon? {
        val polygons = layerPolygons[layerId] ?: return null

        for (poly in polygons) {
            if (!poly.bbox.contains(lat, lng)) continue

            // Point in polygon test
            if (TileUtils.isPointInRing(lat, lng, poly.coordinates)) {
                // Check if inside holes
                var inHole = false
                poly.holes?.forEach { hole ->
                    if (TileUtils.isPointInRing(lat, lng, hole)) {
                        inHole = true
                    }
                }
                if (!inHole) {
                    return poly
                }
            }
        }
        return null
    }
}
