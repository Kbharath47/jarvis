package com.example.radar

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAG = "FlightRadarRepository"

data class RadarSector(
    val id: String,
    val name: String,
    val code: String,
    val lat: Double,
    val lon: Double,
)

val DEFAULT_RADAR_SECTORS = listOf(
    RadarSector("hyd", "Hyderabad", "HYD", 17.3850, 78.4867),
    RadarSector("viz", "Visakhapatnam", "VTZ", 17.6868, 83.2185),
    RadarSector("blr", "Bengaluru", "BLR", 12.9716, 77.5946),
    RadarSector("bom", "Mumbai", "BOM", 19.0760, 72.8777),
    RadarSector("del", "New Delhi", "DEL", 28.6139, 77.2090),
    RadarSector("sfo", "San Francisco", "SFO", 37.7749, -122.4194),
)

data class AircraftBlip(
    val icao24: String,
    val callsign: String,
    val country: String,
    val lat: Double,
    val lon: Double,
    val altitudeMeters: Double,
    val velocityMs: Double,
    val headingDeg: Float,
    val distanceKm: Double,
    val bearingDeg: Float,
)

sealed interface RadarUiState {
    data object Idle : RadarUiState
    data object Scanning : RadarUiState
    data class Live(
        val aircraft: List<AircraftBlip>,
        val sectorName: String,
        val lastUpdatedMs: Long,
        val rangeKm: Double,
    ) : RadarUiState
    data class Unavailable(val message: String, val sectorName: String) : RadarUiState
}

class FlightRadarRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun scanAirspace(
        centerLat: Double,
        centerLon: Double,
        sectorName: String,
        radiusDegrees: Double = 2.0,
    ): RadarUiState = withContext(Dispatchers.IO) {
        val laMin = (centerLat - radiusDegrees).coerceIn(-90.0, 90.0)
        val laMax = (centerLat + radiusDegrees).coerceIn(-90.0, 90.0)
        val loMin = (centerLon - radiusDegrees).coerceIn(-180.0, 180.0)
        val loMax = (centerLon + radiusDegrees).coerceIn(-180.0, 180.0)

        val url = "https://opensky-network.org/api/states/all?lamin=$laMin&lomin=$loMin&lamax=$laMax&lomax=$loMax"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "JarvisAndroidHUD/1.0")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val reason = when (response.code) {
                        429 -> "OpenSky public rate limit reached. Try again in a moment."
                        else -> "OpenSky uplink returned HTTP ${response.code}."
                    }
                    return@withContext RadarUiState.Unavailable(reason, sectorName)
                }

                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    return@withContext RadarUiState.Unavailable("Empty transponder response.", sectorName)
                }

                val json = JSONObject(body)
                val states = json.optJSONArray("states")
                val aircraftList = mutableListOf<AircraftBlip>()

                if (states != null) {
                    for (i in 0 until states.length()) {
                        val row = states.optJSONArray(i) ?: continue
                        val icao24 = row.optString(0, "").trim()
                        val callsign = row.optString(1, "").trim().ifBlank { icao24.uppercase() }
                        val country = row.optString(2, "Unknown").trim()
                        val lon = if (!row.isNull(5)) row.optDouble(5) else continue
                        val lat = if (!row.isNull(6)) row.optDouble(6) else continue
                        val alt = if (!row.isNull(7)) row.optDouble(7) else if (!row.isNull(13)) row.optDouble(13) else 0.0
                        val velocity = if (!row.isNull(9)) row.optDouble(9) else 0.0
                        val heading = if (!row.isNull(10)) row.optDouble(10).toFloat() else 0f

                        val distanceKm = haversineKm(centerLat, centerLon, lat, lon)
                        val bearingDeg = initialBearingDeg(centerLat, centerLon, lat, lon)

                        aircraftList.add(
                            AircraftBlip(
                                icao24 = icao24,
                                callsign = callsign,
                                country = country,
                                lat = lat,
                                lon = lon,
                                altitudeMeters = alt,
                                velocityMs = velocity,
                                headingDeg = heading,
                                distanceKm = distanceKm,
                                bearingDeg = bearingDeg,
                            )
                        )
                    }
                }

                val sorted = aircraftList.sortedBy { it.distanceKm }.take(30)
                val rangeKm = (radiusDegrees * 111.0).coerceAtLeast(100.0)
                RadarUiState.Live(
                    aircraft = sorted,
                    sectorName = sectorName,
                    lastUpdatedMs = System.currentTimeMillis(),
                    rangeKm = rangeKm,
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "OpenSky radar scan failed", e)
            RadarUiState.Unavailable(
                message = e.localizedMessage ?: "Unable to reach OpenSky live flight radar.",
                sectorName = sectorName,
            )
        }
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    private fun initialBearingDeg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val deltaLambda = Math.toRadians(lon2 - lon1)
        val y = sin(deltaLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(deltaLambda)
        val deg = Math.toDegrees(atan2(y, x))
        return ((deg + 360.0) % 360.0).toFloat()
    }
}
