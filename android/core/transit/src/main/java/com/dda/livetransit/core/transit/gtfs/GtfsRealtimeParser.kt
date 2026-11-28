package com.dda.livetransit.core.transit.gtfs

import com.dda.livetransit.core.transit.model.PositionType
import com.dda.livetransit.core.transit.model.TransitVehicle
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Minimal GTFS-Realtime protobuf decoder for VehiclePosition feeds.
 * Based on GTFS-RT spec field numbers; unknown fields are skipped.
 * MIT-compatible implementation written for DDA Live Transit.
 */
class GtfsRealtimeParser {

    data class Feed(
        val timestamp: Long? = null,
        val vehicles: List<TransitVehicle> = emptyList(),
    )

    fun parseVehiclePositions(bytes: ByteArray, source: String): Feed {
        val reader = ProtoReader(bytes)
        var headerTimestamp: Long? = null
        val vehicles = mutableListOf<TransitVehicle>()
        while (!reader.eof()) {
            val tag = reader.readTag()
            if (tag == 0) break
            val field = tag ushr 3
            val wire = tag and 0x7
            when (field) {
                1 -> { // FeedHeader
                    val msg = reader.readBytes()
                    headerTimestamp = parseHeaderTimestamp(msg) ?: headerTimestamp
                }
                2 -> { // FeedEntity
                    val entity = reader.readBytes()
                    parseEntity(entity, source)?.let { vehicles += it }
                }
                else -> reader.skip(wire)
            }
        }
        return Feed(headerTimestamp, vehicles)
    }

    private fun parseHeaderTimestamp(bytes: ByteArray): Long? {
        val r = ProtoReader(bytes)
        var ts: Long? = null
        while (!r.eof()) {
            val tag = r.readTag()
            if (tag == 0) break
            val field = tag ushr 3
            val wire = tag and 0x7
            if (field == 3 && wire == 0) ts = r.readVarint64() else r.skip(wire)
        }
        return ts
    }

    private fun parseEntity(bytes: ByteArray, source: String): TransitVehicle? {
        val r = ProtoReader(bytes)
        var entityId: String? = null
        var vehicle: TransitVehicle? = null
        while (!r.eof()) {
            val tag = r.readTag()
            if (tag == 0) break
            val field = tag ushr 3
            val wire = tag and 0x7
            when (field) {
                1 -> entityId = r.readString()
                4 -> vehicle = parseVehiclePosition(r.readBytes(), source, entityId)
                else -> r.skip(wire)
            }
        }
        return vehicle
    }

    private fun parseVehiclePosition(bytes: ByteArray, source: String, entityId: String?): TransitVehicle? {
        val r = ProtoReader(bytes)
        var tripId: String? = null
        var routeId: String? = null
        var directionId: Int? = null
        var lat: Double? = null
        var lon: Double? = null
        var bearing: Float? = null
        var speedMps: Float? = null
        var timestamp: Long? = null
        var stopId: String? = null
        var vehicleId: String? = null
        var vehicleLabel: String? = null
        var currentStatus: Int? = null

        while (!r.eof()) {
            val tag = r.readTag()
            if (tag == 0) break
            val field = tag ushr 3
            val wire = tag and 0x7
            when (field) {
                1 -> {
                    val trip = ProtoReader(r.readBytes())
                    while (!trip.eof()) {
                        val t = trip.readTag(); if (t == 0) break
                        when (t ushr 3) {
                            1 -> tripId = trip.readString()
                            5 -> routeId = trip.readString()
                            6 -> directionId = trip.readVarint32()
                            else -> trip.skip(t and 0x7)
                        }
                    }
                }
                2 -> {
                    val pos = ProtoReader(r.readBytes())
                    while (!pos.eof()) {
                        val t = pos.readTag(); if (t == 0) break
                        when (t ushr 3) {
                            1 -> lat = pos.readFloat().toDouble()
                            2 -> lon = pos.readFloat().toDouble()
                            3 -> bearing = pos.readFloat()
                            5 -> speedMps = pos.readFloat()
                            else -> pos.skip(t and 0x7)
                        }
                    }
                }
                3 -> r.readVarint32() // current_stop_sequence
                4 -> currentStatus = r.readVarint32()
                5 -> timestamp = r.readVarint64()
                7 -> stopId = r.readString()
                8 -> {
                    val vd = ProtoReader(r.readBytes())
                    while (!vd.eof()) {
                        val t = vd.readTag(); if (t == 0) break
                        when (t ushr 3) {
                            1 -> vehicleId = vd.readString()
                            2 -> vehicleLabel = vd.readString()
                            else -> vd.skip(t and 0x7)
                        }
                    }
                }
                else -> r.skip(wire)
            }
        }

        if (lat == null || lon == null) return null
        if (lat == 0.0 && lon == 0.0) return null
        val id = vehicleId ?: entityId ?: return null
        val now = System.currentTimeMillis() / 1000
        val age = if (timestamp != null) now - timestamp else null
        val positionType = when {
            timestamp == null -> PositionType.LIVE_GPS
            age != null && age > 300 -> PositionType.STALE
            else -> PositionType.LIVE_GPS
        }
        return TransitVehicle(
            id = "$source:$id",
            operator = source,
            lineNumber = routeId?.substringAfterLast(':') ?: routeId,
            tripId = tripId,
            latitude = lat,
            longitude = lon,
            bearing = bearing,
            speedKmh = speedMps?.let { it * 3.6f },
            destination = null,
            previousStop = null,
            nextStop = stopId,
            expectedArrivalEpochSeconds = null,
            delaySeconds = null,
            lastUpdateEpochSeconds = timestamp,
            source = source,
            positionType = positionType,
            dataQuality = if (currentStatus != null) "status=$currentStatus" else null,
            routeId = routeId,
            directionId = directionId,
        )
    }

    fun parseAlerts(bytes: ByteArray, source: String): List<com.dda.livetransit.core.transit.model.TransitAlert> {
        val reader = ProtoReader(bytes)
        val alerts = mutableListOf<com.dda.livetransit.core.transit.model.TransitAlert>()
        while (!reader.eof()) {
            val tag = reader.readTag(); if (tag==0) break
            val field = tag ushr 3; val wire = tag and 0x7
            if (field == 2) {
                val entity = reader.readBytes()
                parseAlertEntity(entity, source)?.let { alerts += it }
            } else reader.skip(wire)
        }
        return alerts
    }

    private fun parseAlertEntity(bytes: ByteArray, source: String): com.dda.livetransit.core.transit.model.TransitAlert? {
        val r = ProtoReader(bytes)
        var id: String? = null
        var header: String? = null
        var desc: String? = null
        var routeId: String? = null
        var stopId: String? = null
        while (!r.eof()) {
            val tag = r.readTag(); if (tag==0) break
            val field = tag ushr 3; val wire = tag and 0x7
            when (field) {
                1 -> id = r.readString()
                5 -> { // Alert
                    val a = ProtoReader(r.readBytes())
                    while (!a.eof()) {
                        val t=a.readTag(); if (t==0) break
                        val af=t ushr 3; val aw=t and 0x7
                        when (af) {
                            5 -> { // informed_entity
                                val ie = ProtoReader(a.readBytes())
                                while (!ie.eof()) {
                                    val it=ie.readTag(); if (it==0) break
                                    when (it ushr 3) {
                                        4 -> routeId = ie.readString()
                                        5 -> stopId = ie.readString()
                                        else -> ie.skip(it and 0x7)
                                    }
                                }
                            }
                            10 -> header = parseTranslatedString(a.readBytes()) ?: header
                            11 -> desc = parseTranslatedString(a.readBytes()) ?: desc
                            else -> a.skip(aw)
                        }
                    }
                }
                else -> r.skip(wire)
            }
        }
        val title = header ?: return null
        return com.dda.livetransit.core.transit.model.TransitAlert(
            id = "$source:${id ?: title.hashCode()}",
            routeId = routeId, stopId = stopId, title = title, description = desc, severity = null, source = source
        )
    }

    private fun parseTranslatedString(bytes: ByteArray): String? {
        val r = ProtoReader(bytes)
        var text: String? = null
        while (!r.eof()) {
            val tag=r.readTag(); if (tag==0) break
            val field=tag ushr 3; val wire=tag and 0x7
            if (field == 1) { // translation
                val tr = ProtoReader(r.readBytes())
                while (!tr.eof()) {
                    val t=tr.readTag(); if (t==0) break
                    if ((t ushr 3) == 1) text = tr.readString() else tr.skip(t and 0x7)
                }
            } else r.skip(wire)
        }
        return text
    }
}

private class ProtoReader(private val bytes: ByteArray) {
    private var pos = 0
    fun eof(): Boolean = pos >= bytes.size

    fun readTag(): Int = if (eof()) 0 else readVarint32()

    fun readVarint32(): Int {
        var result = 0
        var shift = 0
        while (!eof() && shift < 35) {
            val b = bytes[pos++].toInt() and 0xff
            result = result or ((b and 0x7f) shl shift)
            if ((b and 0x80) == 0) return result
            shift += 7
        }
        return result
    }

    fun readVarint64(): Long {
        var result = 0L
        var shift = 0
        while (!eof() && shift < 70) {
            val b = bytes[pos++].toLong() and 0xff
            result = result or ((b and 0x7f) shl shift)
            if ((b and 0x80L) == 0L) return result
            shift += 7
        }
        return result
    }

    fun readFixed32(): Int {
        if (pos + 4 > bytes.size) { pos = bytes.size; return 0 }
        val v = ByteBuffer.wrap(bytes, pos, 4).order(ByteOrder.LITTLE_ENDIAN).int
        pos += 4
        return v
    }

    fun readFixed64(): Long {
        if (pos + 8 > bytes.size) { pos = bytes.size; return 0L }
        val v = ByteBuffer.wrap(bytes, pos, 8).order(ByteOrder.LITTLE_ENDIAN).long
        pos += 8
        return v
    }

    fun readFloat(): Float = java.lang.Float.intBitsToFloat(readFixed32())
    fun readDouble(): Double = java.lang.Double.longBitsToDouble(readFixed64())

    fun readBytes(): ByteArray {
        val len = readVarint32()
        if (len < 0 || pos + len > bytes.size) { pos = bytes.size; return ByteArray(0) }
        val out = bytes.copyOfRange(pos, pos + len)
        pos += len
        return out
    }

    fun readString(): String = readBytes().toString(Charsets.UTF_8)

    fun skip(wire: Int) {
        when (wire) {
            0 -> readVarint64()
            1 -> { pos = minOf(bytes.size, pos + 8) }
            2 -> readBytes()
            5 -> { pos = minOf(bytes.size, pos + 4) }
            else -> pos = bytes.size
        }
    }
}
