package com.example.routemate.utils

import com.example.routemate.data.remote.CoordinatesDto
import com.example.routemate.data.remote.DynamicRoutingEngine
import com.example.routemate.data.remote.OsrmRouteResultDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import kotlin.math.*

data class RiderStartInput(
    val riderId: Int,
    val name: String,
    val coords: CoordinatesDto,
    val speedKmh: Float
)

data class ConvergenceResult(
    val lat: Double,
    val lng: Double,
    val label: String,
    val hasNaturalMerge: Boolean,
    val message: String? = null
)

object RouteConvergenceEngine {

    private const val MERGE_THRESHOLD_METERS = 250.0
    private const val MIN_DISTANCE_FROM_START_METERS = 200.0
    private const val MIN_DISTANCE_FROM_DEST_METERS = 400.0

    /**
     * Computes the optimal Meeting Point where all connected riders' routes to the destination
     * intersect/merge, minimizing maximum rider ETA and inter-rider ETA difference.
     */
    suspend fun computeConvergenceMeetingPoint(
        riders: List<RiderStartInput>,
        destinationCoords: CoordinatesDto,
        destinationName: String
    ): ConvergenceResult? = withContext(Dispatchers.IO) {
        val validRiders = riders.filter { it.coords.lat != 0.0 && it.coords.lon != 0.0 }
        if (validRiders.size < 2) return@withContext null
        if (destinationCoords.lat == 0.0 && destinationCoords.lon == 0.0) return@withContext null

        // 1. Fetch each rider's OSRM route to destination in parallel
        val routePairs = validRiders.map { rider ->
            async {
                val res = DynamicRoutingEngine.fetchOsrmRoadRoute(listOf(rider.coords, destinationCoords))
                rider to res.getOrNull()
            }
        }.awaitAll()

        val riderRoutes = routePairs.mapNotNull { (r, route) ->
            if (route != null && route.coordinates.size >= 4) r to route else null
        }
        if (riderRoutes.size < 2) return@withContext null

        // Use the longest route as the reference corridor
        val longestPair = riderRoutes.maxByOrNull { it.second.distanceKm }!!
        val refRider = longestPair.first
        val refRoute = longestPair.second
        val refCoords = refRoute.coordinates

        data class Candidate(
            val lat: Double,
            val lng: Double,
            val maxEtaMins: Double,
            val etaSpreadMins: Double,
            val refIndex: Int
        )

        val candidates = mutableListOf<Candidate>()

        // Sample reference polyline points to keep O(N*M) fast on long routes
        val step = maxOf(1, refCoords.size / 80)
        for (i in 1 until refCoords.size step step) {
            val pt = refCoords[i]
            if (pt.size < 2) continue
            val candLat = pt[1]
            val candLng = pt[0]

            val distFromRefStart = haversineMeters(refRider.coords.lat, refRider.coords.lon, candLat, candLng)
            val distToDest = haversineMeters(candLat, candLng, destinationCoords.lat, destinationCoords.lon)
            if (distFromRefStart < MIN_DISTANCE_FROM_START_METERS || distToDest < MIN_DISTANCE_FROM_DEST_METERS) {
                continue
            }

            // Check spatial segment distance from this point to every other rider's polyline
            var allWithinThreshold = true
            val etas = mutableListOf<Double>()

            for ((rider, route) in riderRoutes) {
                val minSegDist = minDistanceToPolylineMeters(candLat, candLng, route.coordinates)
                if (minSegDist > MERGE_THRESHOLD_METERS) {
                    allWithinThreshold = false
                    break
                }
                val riderDistToCand = haversineMeters(rider.coords.lat, rider.coords.lon, candLat, candLng)
                val effSpeed = maxOf(rider.speedKmh, 40f)
                val etaMins = (riderDistToCand / 1000.0 / effSpeed) * 60.0
                etas.add(etaMins)
            }

            if (allWithinThreshold && etas.isNotEmpty()) {
                val maxEta = etas.maxOrNull() ?: 0.0
                val minEta = etas.minOrNull() ?: 0.0
                candidates.add(
                    Candidate(
                        lat = candLat,
                        lng = candLng,
                        maxEtaMins = maxEta,
                        etaSpreadMins = maxEta - minEta,
                        refIndex = i
                    )
                )
            }
        }

        if (candidates.isNotEmpty()) {
            // Pick earliest merge candidates that minimize max ETA and ETA spread
            val best = candidates.minByOrNull { c ->
                (c.maxEtaMins * 1.0) + (c.etaSpreadMins * 1.5) + (c.refIndex * 0.05)
            }!!

            val label = DynamicRoutingEngine.reverseGeocodeForMeetingPoint(best.lat, best.lng)
            return@withContext ConvergenceResult(
                lat = best.lat,
                lng = best.lng,
                label = label,
                hasNaturalMerge = true,
                message = null
            )
        }

        // Fallback: routes do not naturally merge before destination
        // Propose point along longest rider's route that minimizes ETA difference
        var bestFallback: Candidate? = null
        for (i in 1 until refCoords.size step step) {
            val pt = refCoords[i]
            if (pt.size < 2) continue
            val candLat = pt[1]
            val candLng = pt[0]
            val distToDest = haversineMeters(candLat, candLng, destinationCoords.lat, destinationCoords.lon)
            if (distToDest < MIN_DISTANCE_FROM_DEST_METERS) continue

            val etas = riderRoutes.map { (rider, _) ->
                val d = haversineMeters(rider.coords.lat, rider.coords.lon, candLat, candLng)
                val effSpeed = maxOf(rider.speedKmh, 40f)
                (d / 1000.0 / effSpeed) * 60.0
            }
            val maxEta = etas.maxOrNull() ?: 0.0
            val spread = maxEta - (etas.minOrNull() ?: 0.0)
            if (bestFallback == null || spread < bestFallback.etaSpreadMins) {
                bestFallback = Candidate(candLat, candLng, maxEta, spread, i)
            }
        }

        if (bestFallback != null) {
            val label = DynamicRoutingEngine.reverseGeocodeForMeetingPoint(bestFallback.lat, bestFallback.lng)
            return@withContext ConvergenceResult(
                lat = bestFallback.lat,
                lng = bestFallback.lng,
                label = label,
                hasNaturalMerge = false,
                message = "No natural meeting point; use Start Trip or adjust manually."
            )
        }

        ConvergenceResult(
            lat = destinationCoords.lat,
            lng = destinationCoords.lon,
            label = destinationName,
            hasNaturalMerge = false,
            message = "No natural meeting point; use Start Trip."
        )
    }

    private fun minDistanceToPolylineMeters(lat: Double, lon: Double, polyline: List<List<Double>>): Double {
        if (polyline.isEmpty()) return Double.MAX_VALUE
        var minDist = Double.MAX_VALUE
        for (i in 0 until polyline.size - 1) {
            val a = polyline[i]
            val b = polyline[i + 1]
            if (a.size < 2 || b.size < 2) continue
            val d = pointToSegmentMeters(lat, lon, a[1], a[0], b[1], b[0])
            if (d < minDist) minDist = d
        }
        return minDist
    }

    private fun pointToSegmentMeters(
        pLat: Double, pLon: Double,
        aLat: Double, aLon: Double,
        bLat: Double, bLon: Double
    ): Double {
        val dx = bLon - aLon
        val dy = bLat - aLat
        if (dx == 0.0 && dy == 0.0) return haversineMeters(pLat, pLon, aLat, aLon)
        val t = (((pLon - aLon) * dx + (pLat - aLat) * dy) / (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
        val projLon = aLon + t * dx
        val projLat = aLat + t * dy
        return haversineMeters(pLat, pLon, projLat, projLon)
    }

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        return r * 2 * atan2(sqrt(a), sqrt(1 - a))
    }
}
