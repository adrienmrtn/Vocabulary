package com.vikstudios.bovary.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.nio.ByteBuffer
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos

/** The outlines of the countries, for the small maps of the glossary: `atlas.bin`, written by tools/make_atlas.py. */
class Atlas(val lands: List<Land>) {
    /** One outline: longitudes and latitudes in turn, in degrees. */
    class Land(val country: String?, val points: FloatArray) {
        val west = (points.indices step 2).minOf { points[it] }
        val east = (points.indices step 2).maxOf { points[it] }
        val south = (1 until points.size step 2).minOf { points[it] }
        val north = (1 until points.size step 2).maxOf { points[it] }

        fun holds(lat: Double, lon: Double): Boolean {
            if (lon < west || lon > east || lat < south || lat > north) return false
            var inside = false
            var before = points.size - 2
            for (at in points.indices step 2) {
                val y = points[at + 1]
                val z = points[before + 1]
                if ((y > lat) != (z > lat) && lon < (points[before] - points[at]) * (lat - y) / (z - y) + points[at]) inside = !inside
                before = at
            }
            return inside
        }
    }

    /** The two letters of the country a place is in; the smallest outline wins, for a country inside another. */
    fun countryAt(lat: Double, lon: Double): String? =
        // A land cut by the date line goes past 180 degrees.
        lands.filter { it.holds(lat, lon) || it.holds(lat, lon + 360) || it.holds(lat, lon - 360) }
            .minByOrNull { (it.east - it.west) * (it.north - it.south) }?.country

    companion object {
        private var kept: Atlas? = null

        /** Null when it cannot be read: the place is then only named. */
        suspend fun load(context: Context): Atlas? = kept ?: withContext(Dispatchers.IO) {
            runCatching { context.assets.open("atlas.bin").use(::read) }.getOrNull()
        }?.also { kept = it }

        fun read(input: InputStream): Atlas {
            val bytes = ByteBuffer.wrap(input.readBytes())
            val lands = mutableListOf<Land>()
            while (bytes.hasRemaining()) {
                val letters = ByteArray(2).also { bytes.get(it) }
                val count = bytes.short.toInt() and 0xFFFF
                val points = FloatArray(count * 2) { bytes.short / 100f }
                lands += Land(String(letters, Charsets.US_ASCII).takeIf { letters[0] > 0 }, points)
            }
            return Atlas(lands)
        }

        fun countryName(code: String, locale: Locale): String =
            Locale.Builder().setRegion(code).build().getDisplayCountry(locale)
    }
}

/** Lays the Earth flat around a place: the scale is true at its centre, `widthKm` across `width` pixels. */
class PlaceProjection(private val lat: Double, private val lon: Double, widthKm: Double, private val width: Float, private val height: Float) {
    val pixelsPerKm: Float = (width / widthKm).toFloat()
    private val perLatitude = KM_PER_DEGREE * pixelsPerKm
    private val perLongitude = perLatitude * cos(lat * PI / 180)

    /** `turn` is -360, 0 or 360: the same land seen from the other side of the date line. */
    fun x(longitude: Float, turn: Int = 0): Float = (width / 2 + (longitude + turn - lon) * perLongitude).toFloat()

    fun y(latitude: Float): Float = (height / 2 - (latitude - lat) * perLatitude).toFloat()

    fun shows(land: Atlas.Land, turn: Int): Boolean =
        x(land.east, turn) >= 0 && x(land.west, turn) <= width && y(land.south) >= 0 && y(land.north) <= height

    private companion object {
        const val KM_PER_DEGREE = 111.2
    }
}
