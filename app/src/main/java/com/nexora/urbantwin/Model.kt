package com.nexora.urbantwin

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

const val N = 24

enum class CellType { Ground, Road, Park, Beach, Lake }

enum class BType(
    val label: String,
    val perFloor: Int,
    val trips: Int,
    val heatFactor: Float,
    val runoffFactor: Float,
    val greenLossFactor: Float
) {
    Residential("Residential", 14, 28, 1.0f, 1.0f, 1.0f),
    Commercial("Commercial", 22, 75, 1.45f, 1.35f, 1.3f),
    Industrial("Industrial", 10, 55, 2.1f, 1.7f, 1.8f),
    Hospital("Hospital", 18, 95, 1.3f, 1.25f, 1.1f),
    EcoTower("Green Eco-Tower", 16, 30, 0.45f, 0.5f, 0.3f)
}

data class Building(
    val id: Int,
    val gx: Int,
    val gz: Int,
    val floors: Int,
    val type: BType,
    val proposed: Boolean = false
)

fun idx(x: Int, z: Int) = x * N + z

data class DistrictInfo(
    val id: Int,
    val name: String,
    val tagline: String,
    val x0: Int,
    val z0: Int,
    val x1: Int,
    val z1: Int,
    val avgElevationM: Float,
    val soilType: String,
    val drainageCapacityMmHr: Int,
    val baselineAqi: Int,
    val treeCanopyPct: Int,
    val avgTempC: Float,
    val peakTrafficVehHr: Int,
    val avgSpeedKmh: Int,
    val transitScore: Int,
    val population: Int,
    val vulnerabilityNote: String
)

data class AreaAnalysis(
    val districtName: String,
    val tagline: String,
    val cellCount: Int,
    val existingBuildings: Int,
    val roadCells: Int,
    val parkCells: Int,
    val avgElevationM: Float,
    val soilType: String,
    val drainageMmHr: Int,
    val baseAqi: Int,
    val projectedAqi: Int,
    val baseCanopyPct: Float,
    val projectedCanopyPct: Float,
    val baseTempC: Float,
    val projectedTempC: Float,
    val baseTrafficVehHr: Int,
    val projectedTrafficVehHr: Int,
    val baseSpeedKmh: Int,
    val projectedSpeedKmh: Int,
    val baseRunoffIndex: Int,
    val projectedRunoffIndex: Int,
    val summaryNote: String
)

object City {
    val RoadLines = setOf(3, 7, 11, 15, 19)

    val cells: Array<Array<CellType>> = Array(N) { x ->
        Array(N) { z ->
            when {
                x >= 21 -> CellType.Lake
                x == 20 -> CellType.Beach
                x <= 19 && (x in RoadLines || z in RoadLines) -> CellType.Road
                (x in 4..6 && z in 8..10) ||
                    (x in 12..14 && z in 4..6) ||
                    (x in 8..10 && z in 16..18) ||
                    (x in 16..18 && z in 12..14) -> CellType.Park
                else -> CellType.Ground
            }
        }
    }

    val districts = listOf(
        DistrictInfo(
            id = 0,
            name = "Old Town",
            tagline = "Dense heritage zone · Narrow drains & older roads",
            x0 = 0, z0 = 0, x1 = 7, z1 = 7,
            avgElevationM = 4.2f,
            soilType = "Compacted Clay (Low absorption)",
            drainageCapacityMmHr = 65,
            baselineAqi = 74,
            treeCanopyPct = 14,
            avgTempC = 31.2f,
            peakTrafficVehHr = 1420,
            avgSpeedKmh = 24,
            transitScore = 62,
            population = 4800,
            vulnerabilityNote = "Old clay pipes overflow quickly above 70 mm/hr rain; narrow intersections bottleneck with >300 extra trips/hr."
        ),
        DistrictInfo(
            id = 1,
            name = "Central District",
            tagline = "High-rise commercial core · Heavy arterial traffic",
            x0 = 8, z0 = 8, x1 = 15, z1 = 15,
            avgElevationM = 3.1f,
            soilType = "Impervious Concrete (88% sealed)",
            drainageCapacityMmHr = 85,
            baselineAqi = 88,
            treeCanopyPct = 11,
            avgTempC = 32.8f,
            peakTrafficVehHr = 2650,
            avgSpeedKmh = 19,
            transitScore = 84,
            population = 7250,
            vulnerabilityNote = "High urban heat island (+2.4°C) and peak-hour gridlock along Central Ave (x=11, z=11)."
        ),
        DistrictInfo(
            id = 2,
            name = "Lakeside",
            tagline = "Low-lying waterfront · High flood surge sensitivity",
            x0 = 16, z0 = 0, x1 = 20, z1 = 23,
            avgElevationM = 1.1f,
            soilType = "Alluvial Silt (High water table: 0.9m)",
            drainageCapacityMmHr = 55,
            baselineAqi = 48,
            treeCanopyPct = 29,
            avgTempC = 28.9f,
            peakTrafficVehHr = 980,
            avgSpeedKmh = 36,
            transitScore = 58,
            population = 5400,
            vulnerabilityNote = "Directly borders the lake; water levels >1.8m cause immediate shoreline overtopping and basement flooding."
        ),
        DistrictInfo(
            id = 3,
            name = "Eco & Tech Park",
            tagline = "Green campus · Sponge-city swales & wide boulevards",
            x0 = 8, z0 = 0, x1 = 15, z1 = 7,
            avgElevationM = 3.8f,
            soilType = "Loamy Permeable Soil (Bioswales)",
            drainageCapacityMmHr = 120,
            baselineAqi = 42,
            treeCanopyPct = 44,
            avgTempC = 28.4f,
            peakTrafficVehHr = 1150,
            avgSpeedKmh = 38,
            transitScore = 78,
            population = 3600,
            vulnerabilityNote = "High green cover absorbs runoff well, but large commercial blocks cut wind corridors and raise local AQI."
        ),
        DistrictInfo(
            id = 4,
            name = "Industrial Belt",
            tagline = "Freight logistics hub · Heavy truck traffic & emissions",
            x0 = 0, z0 = 16, x1 = 7, z1 = 23,
            avgElevationM = 3.5f,
            soilType = "Gravel Fill (Medium runoff)",
            drainageCapacityMmHr = 75,
            baselineAqi = 112,
            treeCanopyPct = 8,
            avgTempC = 33.6f,
            peakTrafficVehHr = 1890,
            avgSpeedKmh = 26,
            transitScore = 41,
            population = 2900,
            vulnerabilityNote = "High truck share (34%) and low tree cover make air quality and heat island critical concerns."
        ),
        DistrictInfo(
            id = 5,
            name = "Hillview Heights",
            tagline = "Elevated residential slopes · Fast downhill surface runoff",
            x0 = 0, z0 = 8, x1 = 7, z1 = 15,
            avgElevationM = 5.6f,
            soilType = "Rocky Laterite (Fast surface sheet flow)",
            drainageCapacityMmHr = 95,
            baselineAqi = 52,
            treeCanopyPct = 36,
            avgTempC = 29.1f,
            peakTrafficVehHr = 920,
            avgSpeedKmh = 34,
            transitScore = 66,
            population = 4100,
            vulnerabilityNote = "Safe from direct lake surge, but new impervious roofs accelerate downhill runoff into Central District."
        )
    )

    val buildings: List<Building> = buildList {
        var id = 1
        for (x in 0 until N) for (z in 0 until N) {
            if (cells[x][z] == CellType.Ground) {
                val h = ((x * 73856093) xor (z * 19349663) xor (x * z * 12347)) and 0x7fffffff
                // Leave ~30% of ground cells open so user has plenty of spots to place buildings
                if (h % 100 >= 30) {
                    val isCenter = x in 8..15 && z in 8..15
                    val isIndustrial = x in 0..7 && z in 16..23
                    val floors = when {
                        isCenter -> 5 + (h / 100) % 11
                        isIndustrial -> 2 + (h / 100) % 5
                        else -> 2 + (h / 100) % 8
                    }
                    val r = (h / 1300) % 10
                    val type = when {
                        isIndustrial && r < 6 -> BType.Industrial
                        isCenter && r < 6 -> BType.Commercial
                        r < 6 -> BType.Residential
                        r < 8 -> BType.Commercial
                        else -> BType.Industrial
                    }
                    add(Building(id++, x, z, floors, type))
                }
            }
        }
    }

    val occupied: Set<Int> = buildings.map { idx(it.gx, it.gz) }.toSet()

    fun elevation(x: Int, z: Int): Float {
        if (cells[x][z] == CellType.Lake) return 0f
        val base = maxOf(0.25f, (20 - x) * 0.27f)
        val hillBoost = if (x in 0..7 && z in 8..15) 1.1f else 0f
        val micro = ((x * 7 + z * 13) % 5) * 0.05f
        return base + hillBoost + micro
    }

    fun districtForCell(x: Int, z: Int): DistrictInfo {
        return districts.firstOrNull { x in it.x0..it.x1 && z in it.z0..it.z1 } ?: districts[1]
    }

    fun districtCells(d: DistrictInfo): Set<Int> {
        val s = HashSet<Int>()
        for (x in d.x0..d.x1) for (z in d.z0..d.z1) {
            if (cells[x][z] != CellType.Lake) s.add(idx(x, z))
        }
        return s
    }

    fun analyzeArea(selection: Set<Int>, proposed: List<Building>): AreaAnalysis {
        val cellsToCheck = if (selection.isEmpty()) {
            (0 until N * N).filter { cells[it / N][it % N] != CellType.Lake }.toSet()
        } else selection

        val cx = cellsToCheck.map { it / N }.average().toInt().coerceIn(0, N - 1)
        val cz = cellsToCheck.map { it % N }.average().toInt().coerceIn(0, N - 1)
        val d = if (selection.isEmpty()) {
            DistrictInfo(
                id = -1,
                name = "Entire UrbanTwin City",
                tagline = "All 6 urban districts · Full metropolitan twin",
                x0 = 0, z0 = 0, x1 = N - 1, z1 = N - 1,
                avgElevationM = 3.4f,
                soilType = "Mixed Urban / Alluvial",
                drainageCapacityMmHr = 82,
                baselineAqi = 69,
                treeCanopyPct = 24,
                avgTempC = 30.6f,
                peakTrafficVehHr = 2150,
                avgSpeedKmh = 28,
                transitScore = 68,
                population = 28050,
                vulnerabilityNote = "Lakeside (East) faces flood surge risk; Central & Industrial zones face traffic & heat pressure."
            )
        } else {
            districtForCell(cx, cz)
        }

        val existingInArea = buildings.count { cellsToCheck.contains(idx(it.gx, it.gz)) }
        val roadsInArea = cellsToCheck.count { cells[it / N][it % N] == CellType.Road }
        val parksInArea = cellsToCheck.count { cells[it / N][it % N] == CellType.Park }
        val avgElev = cellsToCheck.map { elevation(it / N, it % N) }.average().toFloat()

        // Relevant proposed buildings (inside or within 5 cells of selection)
        val relevantProposed = if (selection.isEmpty()) proposed else proposed.filter { pb ->
            cellsToCheck.contains(idx(pb.gx, pb.gz)) ||
                cellsToCheck.any { c -> hypot((c / N - pb.gx).toFloat(), (c % N - pb.gz).toFloat()) <= 5f }
        }

        val addedTripsHr = relevantProposed.sumOf { (it.floors * it.type.trips) / 8 }
        val heatDelta = relevantProposed.sumOf { (it.floors * 0.065 * it.type.heatFactor) }.toFloat()
        val aqiDelta = relevantProposed.sumOf { (it.floors * 1.4 * it.type.heatFactor).toInt() }
        val canopyDelta = relevantProposed.sumOf { (it.floors * 0.35 * it.type.greenLossFactor) }.toFloat()
        val runoffDelta = relevantProposed.sumOf { (it.floors * 2.2 * it.type.runoffFactor).toInt() }

        val projTraffic = d.peakTrafficVehHr + addedTripsHr
        val speedDrop = min(14, addedTripsHr / 95)
        val projSpeed = max(8, d.avgSpeedKmh - speedDrop)
        val projTemp = d.avgTempC + heatDelta
        val projAqi = (d.baselineAqi + aqiDelta).coerceAtMost(240)
        val projCanopy = (d.treeCanopyPct - canopyDelta).coerceIn(3f, 65f)
        val baseRunoff = (100 - d.drainageCapacityMmHr / 2).coerceIn(20, 85)
        val projRunoff = (baseRunoff + runoffDelta).coerceAtMost(99)

        val summary = if (relevantProposed.isEmpty()) {
            d.vulnerabilityNote
        } else {
            "With ${relevantProposed.size} new building(s): peak traffic rises by +$addedTripsHr veh/hr (speed ${d.avgSpeedKmh}→$projSpeed km/h), local temp changes +${String.format("%.1f", heatDelta)}°C, surface runoff +$runoffDelta%, and AQI shifts ${d.baselineAqi}→$projAqi."
        }

        return AreaAnalysis(
            districtName = d.name,
            tagline = d.tagline,
            cellCount = cellsToCheck.size,
            existingBuildings = existingInArea,
            roadCells = roadsInArea,
            parkCells = parksInArea,
            avgElevationM = avgElev,
            soilType = d.soilType,
            drainageMmHr = d.drainageCapacityMmHr,
            baseAqi = d.baselineAqi,
            projectedAqi = projAqi,
            baseCanopyPct = d.treeCanopyPct.toFloat(),
            projectedCanopyPct = projCanopy,
            baseTempC = d.avgTempC,
            projectedTempC = projTemp,
            baseTrafficVehHr = d.peakTrafficVehHr,
            projectedTrafficVehHr = projTraffic,
            baseSpeedKmh = d.avgSpeedKmh,
            projectedSpeedKmh = projSpeed,
            baseRunoffIndex = baseRunoff,
            projectedRunoffIndex = projRunoff,
            summaryNote = summary
        )
    }
}

enum class SimType(val label: String) {
    Flood("Flood"), Traffic("Traffic"), Environment("Environment")
}

enum class Risk { None, Low, Medium, High }

data class Tile(val label: String, val value: String)

data class Params(
    val type: SimType = SimType.Flood,
    // Flood params
    val waterLevel: Float = 2.8f,
    val rainfall: Int = 120,
    val history: Int = 1,
    // Traffic params
    val trafficMultiplier: Float = 1.4f,
    val signalTimingOpt: Boolean = false,
    val transitBoost: Boolean = false,
    // Environment params
    val windSpeedKmh: Float = 12f,
    val greenBufferPct: Int = 20,
    val solarReflectiveRoofs: Boolean = false
)

val HISTORY_OPTIONS = listOf("None", "Past 10 years (Average)", "Past 50 years (Maximum)")

class Outcome(
    val tiles: List<Tile>,
    val risks: Map<Int, Risk>,
    val depth: FloatArray,
    val cellHeat: FloatArray,
    val roadCongestion: FloatArray,
    val high: Int,
    val medium: Int,
    val low: Int,
    val affected: Int,
    val people: Int,
    val areaAnalysis: AreaAnalysis
)

object Sim {
    fun run(p: Params, proposed: List<Building>, scope: Set<Int>): Outcome {
        val all = City.buildings + proposed
        val list = if (scope.isEmpty()) all else all.filter { scope.contains(idx(it.gx, it.gz)) }
        val scopeCells: Set<Int> = if (scope.isEmpty()) (0 until N * N).toSet() else scope
        val risks = HashMap<Int, Risk>()
        val depth = FloatArray(N * N)
        val cellHeat = FloatArray(N * N)
        val roadCongestion = FloatArray(N * N)
        val analysis = City.analyzeArea(scope, proposed)
        val tiles: List<Tile>

        when (p.type) {
            SimType.Flood -> {
                val hf = floatArrayOf(1f, 1.18f, 1.45f)[p.history.coerceIn(0, 2)]
                val surge = (p.waterLevel * 0.55f + p.rainfall / 100f * 0.65f) * hf
                for (x in 0 until N) for (z in 0 until N) {
                    val dInfo = City.districtForCell(x, z)
                    val drainRelief = (dInfo.drainageCapacityMmHr - 75) * 0.005f
                    var d = surge - City.elevation(x, z) - drainRelief
                    // Local localized ponding in selected area if rain exceeds district drainage
                    if (scope.contains(idx(x, z)) && p.rainfall > dInfo.drainageCapacityMmHr) {
                        d = maxOf(d, (p.rainfall - dInfo.drainageCapacityMmHr) * 0.012f)
                    }
                    // Impervious runoff spike around proposed buildings
                    for (pb in proposed) {
                        val dist = hypot((x - pb.gx).toFloat(), (z - pb.gz).toFloat())
                        if (dist < 5.5f) {
                            d += 0.26f * sqrt(pb.floors.toFloat()) * pb.type.runoffFactor * (1f - dist / 5.5f)
                        }
                    }
                    depth[idx(x, z)] = d
                }
                for (b in list) {
                    val d = depth[idx(b.gx, b.gz)]
                    risks[b.id] = when {
                        d > 1.1f -> Risk.High
                        d > 0.45f -> Risk.Medium
                        d > 0.05f -> Risk.Low
                        else -> Risk.None
                    }
                }
                val flooded = scopeCells.count { c ->
                    City.cells[c / N][c % N] != CellType.Lake && depth[c] > 0.05f
                }
                val aff = risks.values.count { it != Risk.None }
                val ppl = list.filter { (risks[it.id] ?: Risk.None) != Risk.None }
                    .sumOf { it.floors * it.type.perFloor }
                tiles = listOf(
                    Tile("Affected Buildings", "$aff"),
                    Tile("Flooded Area", String.format("%.1f km²", flooded * 0.08f)),
                    Tile("People Affected", String.format("%,d", ppl))
                )
            }

            SimType.Traffic -> {
                val mult = p.trafficMultiplier *
                    (if (p.signalTimingOpt) 0.82f else 1.0f) *
                    (if (p.transitBoost) 0.78f else 1.0f)

                for (x in 0 until N) for (z in 0 until N) {
                    val i = idx(x, z)
                    val inScope = scope.isEmpty() || scope.contains(i)
                    val dInfo = City.districtForCell(x, z)
                    val nearestRoadDist = City.RoadLines.minOf { r -> min( kotlin.math.abs(x - r), kotlin.math.abs(z - r) ) }
                    var cong = (dInfo.peakTrafficVehHr / 3400f) * mult * (1f - nearestRoadDist * 0.18f).coerceAtLeast(0.3f)
                    if (scope.isNotEmpty() && scope.contains(i)) {
                        cong += 0.18f * mult
                    }
                    for (pb in proposed) {
                        val dist = hypot((x - pb.gx).toFloat(), (z - pb.gz).toFloat())
                        if (dist < 6.5f) {
                            val tripLoad = (pb.floors * pb.type.trips) / 360f
                            cong += tripLoad * mult * (1f - dist / 6.5f)
                        }
                    }
                    roadCongestion[i] = if (inScope) cong.coerceIn(0f, 2.5f) else (cong * 0.35f).coerceIn(0f, 1.5f)
                }

                for (b in list) {
                    val c = roadCongestion[idx(b.gx, b.gz)]
                    risks[b.id] = when {
                        c > 1.25f -> Risk.High
                        c > 0.85f -> Risk.Medium
                        c > 0.50f -> Risk.Low
                        else -> Risk.None
                    }
                }
                val baseTrips = (analysis.baseTrafficVehHr * mult).toInt()
                val addedTrips = proposed.sumOf { (it.floors * it.type.trips * mult).toInt() }
                val congestedRoads = scopeCells.count { c ->
                    City.cells[c / N][c % N] == CellType.Road && roadCongestion[c] > 0.9f
                }
                val avgDelayMin = max(2, (congestedRoads * 0.6f + addedTrips / 180f).toInt())
                tiles = listOf(
                    Tile("Jam Road Segments", "$congestedRoads"),
                    Tile("Peak Volume", String.format("%,d/hr", baseTrips + addedTrips / 6)),
                    Tile("Avg Jct Delay", "+$avgDelayMin min")
                )
            }

            SimType.Environment -> {
                val greenMitigation = 1f - (p.greenBufferPct / 100f) * 0.35f - (if (p.solarReflectiveRoofs) 0.18f else 0f)
                val windFactor = (20f / max(5f, p.windSpeedKmh)).coerceIn(0.6f, 1.6f)

                for (x in 0 until N) for (z in 0 until N) {
                    val i = idx(x, z)
                    val dInfo = City.districtForCell(x, z)
                    var envLoad = ((dInfo.baselineAqi - 42) / 95f) * windFactor + ((x * 3 + z * 5) % 7) * 0.06f
                    if (City.cells[x][z] == CellType.Park) envLoad -= 0.45f
                    if (scope.isNotEmpty() && scope.contains(i)) {
                        envLoad += 0.14f * greenMitigation
                    }
                    for (pb in proposed) {
                        val dist = hypot((x - pb.gx).toFloat(), (z - pb.gz).toFloat())
                        if (dist < 6f) {
                            envLoad += (pb.floors * 0.12f * pb.type.heatFactor * greenMitigation * windFactor) * (1f - dist / 6f)
                        }
                    }
                    cellHeat[i] = envLoad.coerceIn(0f, 2.5f)
                }

                for (b in list) {
                    val h = cellHeat[idx(b.gx, b.gz)] + b.floors * 0.025f
                    risks[b.id] = when {
                        h > 1.25f -> Risk.High
                        h > 0.88f -> Risk.Medium
                        h > 0.52f -> Risk.Low
                        else -> Risk.None
                    }
                }
                val heatDelta = (analysis.projectedTempC - analysis.baseTempC + 0.8f * greenMitigation).coerceAtLeast(0.2f)
                val aqiVal = (analysis.projectedAqi * greenMitigation * (0.85f + 0.15f * windFactor)).toInt().coerceAtLeast(32)
                val canopyVal = (analysis.projectedCanopyPct + p.greenBufferPct * 0.25f).toInt().coerceIn(5, 75)
                tiles = listOf(
                    Tile("Local Heat Shift", String.format("+%.1f °C", heatDelta)),
                    Tile("Projected AQI", "$aqiVal AQI"),
                    Tile("Green Canopy", "$canopyVal%")
                )
            }
        }

        val high = risks.values.count { it == Risk.High }
        val med = risks.values.count { it == Risk.Medium }
        val low = risks.values.count { it == Risk.Low }
        val people = list.filter { (risks[it.id] ?: Risk.None) != Risk.None }
            .sumOf { it.floors * it.type.perFloor }
        return Outcome(tiles, risks, depth, cellHeat, roadCongestion, high, med, low, high + med + low, people, analysis)
    }
}

data class HistoryItem(
    val id: Long,
    val time: Long,
    val title: String,
    val type: SimType,
    val tiles: List<Tile>,
    val high: Int,
    val medium: Int,
    val low: Int,
    val proposedCount: Int,
    val note: String
)

object Store {
    private const val PREFS = "urbantwin"
    private const val KEY = "history"

    fun load(ctx: Context): List<HistoryItem> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
            ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val t = o.getJSONArray("tiles")
                HistoryItem(
                    o.getLong("id"), o.getLong("time"), o.getString("title"),
                    SimType.valueOf(o.getString("type")),
                    (0 until t.length()).map { j ->
                        val to = t.getJSONObject(j)
                        Tile(to.getString("l"), to.getString("v"))
                    },
                    o.getInt("high"), o.getInt("medium"), o.getInt("low"),
                    o.getInt("proposed"), o.getString("note")
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(ctx: Context, items: List<HistoryItem>) {
        val arr = JSONArray()
        for (h in items) {
            val o = JSONObject()
            o.put("id", h.id)
            o.put("time", h.time)
            o.put("title", h.title)
            o.put("type", h.type.name)
            val t = JSONArray()
            for (tile in h.tiles) {
                val to = JSONObject()
                to.put("l", tile.label)
                to.put("v", tile.value)
                t.put(to)
            }
            o.put("tiles", t)
            o.put("high", h.high)
            o.put("medium", h.medium)
            o.put("low", h.low)
            o.put("proposed", h.proposedCount)
            o.put("note", h.note)
            arr.put(o)
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}
