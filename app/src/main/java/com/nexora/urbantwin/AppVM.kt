package com.nexora.urbantwin

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import kotlin.math.hypot

enum class Screen { Home, Map, Twin, Add, Setup, Results, Details, History }

data class Layers(
    val buildings: Boolean = true,
    val roads: Boolean = true,
    val water: Boolean = true,
    val selection: Boolean = true,
    val traffic: Boolean = true
)

class AppVM(app: Application) : AndroidViewModel(app) {
    var stack by mutableStateOf(listOf(Screen.Home))
        private set
    val screen: Screen get() = stack.last()

    // Pre-select Central District on startup so user immediately sees rich area info & traffic
    var selection by mutableStateOf<Set<Int>>(City.districtCells(City.districts[1]))
    var proposed by mutableStateOf<List<Building>>(emptyList())
    var params by mutableStateOf(Params())
    var outcome by mutableStateOf<Outcome?>(null)
    var baseline by mutableStateOf<Outcome?>(null)
    var saved by mutableStateOf(false)
    var history by mutableStateOf(Store.load(app))
    var layers by mutableStateOf(Layers())

    var draftType by mutableStateOf(BType.Commercial)
    var draftFloors by mutableStateOf(10)
    var ghostCell by mutableStateOf<Int?>(null)
    private var nextId = 1000

    fun go(s: Screen) {
        if (screen != s) stack = stack + s
    }

    fun back() {
        if (stack.size > 1) stack = stack.dropLast(1)
    }

    fun goHome() {
        stack = listOf(Screen.Home)
    }

    fun isFree(c: Int): Boolean {
        val x = c / N
        val z = c % N
        if (x < 0 || x >= N || z < 0 || z >= N) return false
        if (City.cells[x][z] != CellType.Ground) return false
        if (City.occupied.contains(c)) return false
        return proposed.none { idx(it.gx, it.gz) == c }
    }

    fun findSpot(): Int? {
        var cx = N / 2f
        var cz = N / 2f
        if (selection.isNotEmpty()) {
            cx = selection.map { it / N }.average().toFloat() + 0.5f
            cz = selection.map { it % N }.average().toFloat() + 0.5f
        }
        // Prefer a free spot inside the selected area first
        val inSelection = selection.filter { isFree(it) }
            .minByOrNull { hypot((it / N + 0.5f - cx), (it % N + 0.5f - cz)) }
        if (inSelection != null) return inSelection
        return (0 until N * N).filter { isFree(it) }
            .minByOrNull { hypot((it / N + 0.5f - cx), (it % N + 0.5f - cz)) }
    }

    fun ghost(): Building? {
        val g = ghostCell ?: return null
        return Building(999, g / N, g % N, draftFloors, draftType, true)
    }

    fun place(): Boolean {
        val g = ghostCell ?: findSpot() ?: return false
        if (!isFree(g)) return false
        val newB = Building(nextId++, g / N, g % N, draftFloors, draftType, true)
        proposed = proposed + newB
        // Make sure the newly placed building cell is included in selection if user had a selection
        if (selection.isNotEmpty() && !selection.contains(g)) {
            selection = selection + g
        }
        outcome = null
        ghostCell = findSpot()
        return true
    }

    // Called when user presses "Simulate" from Add Building screen: if they didn't press Place yet,
    // automatically place the previewed building so it always shows up in the simulation!
    fun ensurePlacedBeforeSimulate() {
        if (proposed.isEmpty()) {
            place()
        }
    }

    fun removeProposed(id: Int) {
        proposed = proposed.filter { it.id != id }
        outcome = null
        if (ghostCell == null) ghostCell = findSpot()
    }

    fun clearProposed() {
        proposed = emptyList()
        outcome = null
        ghostCell = findSpot()
    }

    fun runSimulation() {
        outcome = Sim.run(params, proposed, selection)
        baseline = Sim.run(params, emptyList(), selection)
        saved = false
        go(Screen.Results)
    }

    fun currentAreaAnalysis(): AreaAnalysis {
        return City.analyzeArea(selection, proposed)
    }

    fun title(): String {
        val dName = currentAreaAnalysis().districtName
        return when (params.type) {
            SimType.Flood -> "Flood · $dName (${String.format("%.1f", params.waterLevel)}m, ${params.rainfall}mm/h)"
            SimType.Traffic -> "Traffic · $dName (${String.format("%.1f", params.trafficMultiplier)}x Peak)"
            SimType.Environment -> "Environment · $dName (Wind ${params.windSpeedKmh.toInt()}km/h)"
        }
    }

    fun recommendation(): String {
        val o = outcome ?: return ""
        val b = baseline ?: return ""
        val area = o.areaAnalysis
        val diff = o.affected - b.affected
        return when (params.type) {
            SimType.Flood ->
                if (proposed.isEmpty()) {
                    "In ${area.districtName} (${area.soilType}), drainage handles up to ${area.drainageMmHr} mm/hr. Add permeable pavements and retention tanks near low-elevation cells (${String.format("%.1f", area.avgElevationM)}m)."
                } else if (diff > 0) {
                    "Your ${proposed.size} proposed building(s) in ${area.districtName} increase surface runoff (${area.baseRunoffIndex}% → ${area.projectedRunoffIndex}%) and add $diff flood-affected neighbor(s). Switch to a Green Eco-Tower, reduce footprint, or add a underground stormwater tank."
                } else {
                    "Proposed building(s) in ${area.districtName} are above the surge line, adding minimal flood risk. Maintain bioswales along adjacent roads."
                }
            SimType.Traffic ->
                "In ${area.districtName}, peak volume shifts from ${area.baseTrafficVehHr} to ${area.projectedTrafficVehHr} veh/hr and speed drops ${area.baseSpeedKmh} → ${area.projectedSpeedKmh} km/h. Enable Adaptive Signal Timing and add a dedicated bus/drop-off bay on the nearest arterial."
            SimType.Environment ->
                "In ${area.districtName}, micro-climate temperature shifts ${String.format("%.1f", area.baseTempC)}°C → ${String.format("%.1f", area.projectedTempC)}°C, canopy changes ${area.baseCanopyPct.toInt()}% → ${area.projectedCanopyPct.toInt()}%, and AQI shifts ${area.baseAqi} → ${area.projectedAqi}. Add rooftop solar/gardens and a 20% tree buffer."
        }
    }

    fun saveResult() {
        val o = outcome ?: return
        if (saved) return
        val item = HistoryItem(
            System.currentTimeMillis(), System.currentTimeMillis(), title(), params.type,
            o.tiles, o.high, o.medium, o.low, proposed.size, recommendation()
        )
        history = listOf(item) + history
        Store.save(getApplication(), history)
        saved = true
    }

    fun deleteHistory(id: Long) {
        history = history.filter { it.id != id }
        Store.save(getApplication(), history)
    }

    fun clearHistory() {
        history = emptyList()
        Store.save(getApplication(), history)
    }
}
