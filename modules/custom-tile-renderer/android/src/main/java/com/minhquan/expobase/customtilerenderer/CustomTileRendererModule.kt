package com.minhquan.expobase.customtilerenderer

import android.graphics.Color
import expo.modules.kotlin.Promise
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

class CustomTileRendererModule : Module() {
    private val renderer = TileRenderer()
    private val server = LocalTileServer(renderer)

    override fun definition() = ModuleDefinition {
        Name("CustomTileRenderer")

        OnCreate {
            try {
                server.start()
            } catch (_: Exception) {}
        }

        OnDestroy {
            server.stop()
        }

        Function("startServer") {
            val port = server.start()
            mapOf(
                "port" to port,
                "baseUrl" to "http://127.0.0.1:$port"
            )
        }

        Function("stopServer") {
            server.stop()
            true
        }

        Function("getTileUrlTemplate") { layerId: String ->
            server.getTileUrlTemplate(layerId)
        }

        AsyncFunction("setLayerPolygons") { layerId: String, rawPolygons: List<Map<String, Any?>>, promise: Promise ->
            try {
                val list = ArrayList<RenderPolygon>(rawPolygons.size)

                for (item in rawPolygons) {
                    val id = item["id"] as? String ?: continue
                    val coordsRaw = item["coordinates"] as? List<*> ?: continue

                    val coords = ArrayList<DoubleArray>(coordsRaw.size)
                    var minLat = 90.0
                    var maxLat = -90.0
                    var minLng = 180.0
                    var maxLng = -180.0

                    for (pt in coordsRaw) {
                        val ptMap = pt as? Map<*, *>
                        val lat = (ptMap?.get("latitude") as? Number)?.toDouble()
                        val lng = (ptMap?.get("longitude") as? Number)?.toDouble()
                        if (lat != null && lng != null) {
                            coords.add(doubleArrayOf(lat, lng))
                            if (lat < minLat) minLat = lat
                            if (lat > maxLat) maxLat = lat
                            if (lng < minLng) minLng = lng
                            if (lng > maxLng) maxLng = lng
                        }
                    }

                    if (coords.size < 3) continue

                    // Parse holes
                    var holes: ArrayList<List<DoubleArray>>? = null
                    val holesRaw = item["holes"] as? List<*>
                    if (!holesRaw.isNullOrEmpty()) {
                        holes = ArrayList()
                        for (holeItem in holesRaw) {
                            val hCoordsRaw = holeItem as? List<*> ?: continue
                            val hCoords = ArrayList<DoubleArray>(hCoordsRaw.size)
                            for (hPt in hCoordsRaw) {
                                val hMap = hPt as? Map<*, *>
                                val hLat = (hMap?.get("latitude") as? Number)?.toDouble()
                                val hLng = (hMap?.get("longitude") as? Number)?.toDouble()
                                if (hLat != null && hLng != null) {
                                    hCoords.add(doubleArrayOf(hLat, hLng))
                                }
                            }
                            if (hCoords.size >= 3) {
                                holes.add(hCoords)
                            }
                        }
                    }

                    val fillStr = item["fillColor"] as? String ?: "rgba(234, 179, 8, 0.32)"
                    val strokeStr = item["strokeColor"] as? String ?: "#eab308"
                    val strokeWidth = (item["strokeWidth"] as? Number)?.toFloat() ?: 1.2f

                    @Suppress("UNCHECKED_CAST")
                    val properties = (item["properties"] as? Map<String, Any?>) ?: emptyMap()

                    list.add(
                        RenderPolygon(
                            id = id,
                            coordinates = coords,
                            holes = holes,
                            fillColor = parseColor(fillStr),
                            strokeColor = parseColor(strokeStr),
                            strokeWidth = strokeWidth,
                            bbox = BoundingBox(minLat, maxLat, minLng, maxLng),
                            properties = properties
                        )
                    )
                }

                renderer.setLayerPolygons(layerId, list)
                val template = server.getTileUrlTemplate(layerId)
                promise.resolve(mapOf(
                    "layerId" to layerId,
                    "count" to list.size,
                    "urlTemplate" to template
                ))
            } catch (e: Exception) {
                promise.reject("SET_LAYER_ERROR", e.message, e)
            }
        }

        Function("findFeatureAt") { layerId: String, lat: Double, lng: Double ->
            val found = renderer.findFeatureAt(layerId, lat, lng)
            if (found != null) {
                // Convert back coordinates for highlight polygon
                val coordsList = found.coordinates.map {
                    mapOf("latitude" to it[0], "longitude" to it[1])
                }
                val holesList = found.holes?.map { hole ->
                    hole.map { mapOf("latitude" to it[0], "longitude" to it[1]) }
                }

                mapOf(
                    "id" to found.id,
                    "properties" to found.properties,
                    "coordinates" to coordsList,
                    "holes" to holesList
                )
            } else {
                null
            }
        }

        Function("clearLayer") { layerId: String ->
            renderer.clearLayer(layerId)
            true
        }
    }

    private fun parseColor(colorStr: String): Int {
        return try {
            if (colorStr.startsWith("#")) {
                Color.parseColor(colorStr)
            } else if (colorStr.startsWith("rgba(") || colorStr.startsWith("rgb(")) {
                val clean = colorStr.replace("rgba(", "").replace("rgb(", "").replace(")", "")
                val parts = clean.split(",")
                val r = parts[0].trim().toIntOrNull() ?: 0
                val g = parts[1].trim().toIntOrNull() ?: 0
                val b = parts[2].trim().toIntOrNull() ?: 0
                val a = if (parts.size >= 4) {
                    ((parts[3].trim().toFloatOrNull() ?: 1.0f) * 255).toInt().coerceIn(0, 255)
                } else 255
                Color.argb(a, r, g, b)
            } else {
                Color.YELLOW
            }
        } catch (_: Exception) {
            Color.YELLOW
        }
    }
}
