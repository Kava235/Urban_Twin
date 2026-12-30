package com.nexora.urbantwin

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

val Navy = Color(0xFF0B1F3A)
val Cyan = Color(0xFF00B8D9)
val Blue = Color(0xFF1E88E5)
val Teal = Color(0xFF00ACC1)
val Orange = Color(0xFFFB8C00)
val Green = Color(0xFF00A86B)
val Red = Color(0xFFE53935)
val Grey = Color(0xFF5B6B7D)
val Light = Color(0xFFF2F6FA)
val Border = Color(0xFFD5DEE8)
val Gold = Color(0xFFFFD600)
val SandColor = Color(0xFFF5D782)
val SandWet = Color(0xFFE3C169)

fun Color.shade(f: Float): Color = Color(
    (red * f).coerceIn(0f, 1f), (green * f).coerceIn(0f, 1f), (blue * f).coerceIn(0f, 1f), alpha
)

fun riskColor(r: Risk?): Color? = when (r) {
    Risk.High -> Red
    Risk.Medium -> Orange
    Risk.Low -> Green
    else -> null
}

fun typeColor(t: BType): Color = when (t) {
    BType.Residential -> Color(0xFFC9D6E6)
    BType.Commercial -> Color(0xFF7FA3C9)
    BType.Industrial -> Color(0xFFB8B0A0)
    BType.Hospital -> Color(0xFFF2F6FA)
    BType.EcoTower -> Color(0xFF74C69D)
}

fun buildingColor(b: Building, outcome: Outcome?): Color {
    if (b.proposed) {
        return when (b.type) {
            BType.EcoTower -> Color(0xFF00E676)
            else -> Color(0xFF00E5FF)
        }
    }
    val rc = riskColor(outcome?.risks?.get(b.id))
    if (rc != null) return rc
    return typeColor(b.type)
}

// ---------- Stateful Live Traffic Fleet (Cars, Buses, Trucks that truly stop on Red) ----------

enum class VehicleKind(val len: Float, val wid: Float, val hgt: Float, val color: Color, val baseSpeed: Float) {
    Car(0.40f, 0.22f, 0.16f, Color(0xFFFF1744), 2.1f),
    Sedan(0.40f, 0.22f, 0.16f, Color(0xFFFFD600), 2.2f),
    ElectricCar(0.38f, 0.22f, 0.16f, Color(0xFF00E5FF), 2.3f),
    Bus(0.72f, 0.26f, 0.26f, Color(0xFFFF6D00), 1.6f),
    Truck(0.66f, 0.26f, 0.28f, Color(0xFFECEFF1), 1.5f)
}

class SimVehicle(
    val id: Int,
    val roadIdx: Int,
    val horizontal: Boolean, // true: moves along X on fixed Z=roadIdx (0.4..19.2, NEVER into beach/lake); false: moves along Z on fixed X=roadIdx
    val dir: Int,            // +1 or -1
    val kind: VehicleKind,
    var pos: Float,
    var stopped: Boolean = false
) {
    val maxBound: Float get() = if (horizontal) 19.2f else 23.4f
    val minBound: Float get() = 0.4f
    val laneOffset: Float get() = if (dir > 0) 0.28f else 0.72f
    val x: Float get() = if (horizontal) pos.coerceIn(minBound, maxBound) else roadIdx + laneOffset
    val z: Float get() = if (horizontal) roadIdx + laneOffset else pos.coerceIn(minBound, maxBound)
}

object TrafficSim {
    val roadCoords = listOf(3, 7, 11, 15, 19)
    private var lastSec = -1f

    val vehicles: List<SimVehicle> = buildList {
        var id = 0
        for ((rIdx, r) in roadCoords.withIndex()) {
            // Horizontal lanes (along X, fixed Z = r) — strictly stay in 0.5..19.0 (before beach at x=20)
            for (k in 0 until 4) {
                val kind = when ((id + k) % 5) {
                    0 -> VehicleKind.Bus
                    1 -> VehicleKind.Truck
                    2 -> VehicleKind.Car
                    3 -> VehicleKind.Sedan
                    else -> VehicleKind.ElectricCar
                }
                val startPos = (1.5f + k * 4.4f + rIdx * 0.9f) % 18.2f + 0.5f
                add(SimVehicle(id++, r, true, if (k % 2 == 0) 1 else -1, kind, startPos))
            }
            // Vertical lanes (along Z, fixed X = r) — x is at most 19, never in beach (20) or lake (>=21)
            for (k in 0 until 5) {
                val kind = when ((id + k) % 5) {
                    0 -> VehicleKind.Truck
                    1 -> VehicleKind.Bus
                    2 -> VehicleKind.Sedan
                    3 -> VehicleKind.Car
                    else -> VehicleKind.ElectricCar
                }
                val startPos = (1.2f + k * 4.5f + rIdx * 1.1f) % 22.4f + 0.5f
                add(SimVehicle(id++, r, false, if (k % 2 == 0) 1 else -1, kind, startPos))
            }
        }
    }

    // Traffic light state at intersection (rx, rz) at animation time tSec:
    // 0 = Green for Horizontal / Red for Vertical
    // 1 = Yellow (both directions prepare to stop)
    // 2 = Red for Horizontal / Green for Vertical
    fun intersectionLight(rx: Int, rz: Int, tSec: Float): Int {
        val cycle = ((tSec * 0.25f + (rx * 3 + rz * 5) * 0.07f) % 2.0f)
        return when {
            cycle < 0.82f -> 0
            cycle < 1.00f -> 1
            cycle < 1.82f -> 2
            else -> 1
        }
    }

    fun step(tSec: Float, selection: Set<Int>, proposed: List<Building>, outcome: Outcome?) {
        val rawDt = if (lastSec < 0f || tSec < lastSec) 0.03f else (tSec - lastSec)
        lastSec = tSec
        val dt = rawDt.coerceIn(0.0f, 0.08f)
        if (dt <= 0.0001f) return

        for (v in vehicles) {
            var mustStop = false

            // 1. Check upcoming traffic signals in direction of travel
            for (cross in roadCoords) {
                val stopLine = if (v.dir > 0) cross - 0.15f else cross + 1.15f
                val distToStop = (stopLine - v.pos) * v.dir
                // Only stop BEFORE entering the intersection (0.0 .. 0.95 cells before stopLine)
                if (distToStop in -0.05f..0.95f) {
                    val rx = if (v.horizontal) cross else v.roadIdx
                    val rz = if (v.horizontal) v.roadIdx else cross
                    val light = intersectionLight(rx, rz, tSec)
                    val redOrYellowForMe = (v.horizontal && light != 0) || (!v.horizontal && light != 2)
                    if (redOrYellowForMe) {
                        mustStop = true
                        break
                    }
                }
            }

            // 2. Check vehicle ahead in the same lane so vehicles queue up behind red lights without overlapping
            if (!mustStop) {
                val minGap = v.kind.len * 0.6f + 0.52f
                for (other in vehicles) {
                    if (other.id != v.id && other.horizontal == v.horizontal && other.roadIdx == v.roadIdx && other.dir == v.dir) {
                        val gap = (other.pos - v.pos) * v.dir
                        if (gap > 0f && gap < minGap) {
                            mustStop = true
                            break
                        }
                    }
                }
            }

            v.stopped = mustStop
            if (!mustStop) {
                val cellX = v.x.toInt().coerceIn(0, N - 1)
                val cellZ = v.z.toInt().coerceIn(0, N - 1)
                val inSel = selection.contains(idx(cellX, cellZ))
                val nearProp = proposed.any { hypot((cellX - it.gx).toFloat(), (cellZ - it.gz).toFloat()) <= 3.5f }
                val slowFactor = when {
                    outcome != null && outcome.roadCongestion[idx(cellX, cellZ)] > 1.1f -> 0.42f
                    inSel && nearProp -> 0.50f
                    inSel -> 0.72f
                    else -> 1.0f
                }
                v.pos += v.dir * v.kind.baseSpeed * slowFactor * dt
                // Wrap cleanly within land bounds (never enters x=20 beach or x>=21 lake!)
                if (v.dir > 0 && v.pos > v.maxBound) {
                    v.pos = v.minBound
                } else if (v.dir < 0 && v.pos < v.minBound) {
                    v.pos = v.maxBound
                }
            }
        }
    }
}

// ---------- 3D Projection with Full 360 Yaw + Up/Down Pitch + Pan ----------

class Proj(
    val w: Float,
    val h: Float,
    yawDeg: Float,
    pitchDeg: Float,
    val zoom: Float,
    val panX: Float = 0f,
    val panY: Float = 0f
) {
    private val yr = Math.toRadians(yawDeg.toDouble())
    private val pr = Math.toRadians(pitchDeg.coerceIn(18f, 82f).toDouble())
    val cosY = cos(yr).toFloat()
    val sinY = sin(yr).toFloat()
    val sinP = sin(pr).toFloat()
    val cosP = cos(pr).toFloat()
    val s = (min(w, h) / (N * 1.35f)) * zoom
    val cx = w / 2f + panX
    val cy = h * 0.52f + panY

    fun zr(x: Float, z: Float): Float {
        val dx = x - N / 2f
        val dz = z - N / 2f
        return dx * sinY + dz * cosY
    }

    fun pt(x: Float, y: Float, z: Float): Offset {
        val dx = x - N / 2f
        val dz = z - N / 2f
        val xr = dx * cosY - dz * sinY
        val zr = dx * sinY + dz * cosY
        return Offset(cx + s * xr, cy + s * (zr * sinP - y * cosP))
    }

    fun cellAt(o: Offset): Pair<Int, Int>? {
        val xr = (o.x - cx) / s
        val zrr = (o.y - cy) / (s * max(0.2f, sinP))
        val dx = xr * cosY + zrr * sinY
        val dz = -xr * sinY + zrr * cosY
        val gx = floor(dx + N / 2f).toInt()
        val gz = floor(dz + N / 2f).toInt()
        if (gx < 0 || gx >= N || gz < 0 || gz >= N) return null
        return Pair(gx, gz)
    }
}

private fun DrawScope.poly(
    a: Offset, b: Offset, c: Offset, d: Offset,
    color: Color, outline: Color = Color(0x33000000), strokeWidth: Float = 1f
) {
    val p = Path()
    p.moveTo(a.x, a.y)
    p.lineTo(b.x, b.y)
    p.lineTo(c.x, c.y)
    p.lineTo(d.x, d.y)
    p.close()
    drawPath(p, color)
    if (outline.alpha > 0f) drawPath(p, outline, style = Stroke(width = strokeWidth))
}

private fun DrawScope.drawBox(
    pr: Proj,
    x0: Float,
    z0: Float,
    x1: Float,
    z1: Float,
    hgt: Float,
    color: Color,
    isProposed: Boolean = false,
    floors: Int = 1
) {
    val outlineCol = if (isProposed) Gold else Color(0x33000000)
    val outlineW = if (isProposed) 2.4f else 1f
    val sides = listOf(
        floatArrayOf(x0, z0, x1, z0, 0f, -1f),
        floatArrayOf(x0, z1, x1, z1, 0f, 1f),
        floatArrayOf(x0, z0, x0, z1, -1f, 0f),
        floatArrayOf(x1, z0, x1, z1, 1f, 0f)
    )
    for (e in sides) {
        val nzr = e[4] * pr.sinY + e[5] * pr.cosY
        if (nzr > -0.05f) {
            val nxr = e[4] * pr.cosY - e[5] * pr.sinY
            val f = (0.78f + 0.22f * nxr).coerceIn(0.52f, 1f)
            poly(
                pr.pt(e[0], 0f, e[1]), pr.pt(e[2], 0f, e[3]),
                pr.pt(e[2], hgt, e[3]), pr.pt(e[0], hgt, e[1]),
                color.shade(f), outlineCol, outlineW
            )
            if (isProposed && floors > 1) {
                for (fl in 1 until floors) {
                    val fy = (hgt / floors) * fl
                    val p1 = pr.pt(e[0], fy, e[1])
                    val p2 = pr.pt(e[2], fy, e[3])
                    drawLine(Color.White.copy(alpha = 0.65f), p1, p2, strokeWidth = 1.5f)
                }
            }
        }
    }
    poly(
        pr.pt(x0, hgt, z0), pr.pt(x1, hgt, z0), pr.pt(x1, hgt, z1), pr.pt(x0, hgt, z1),
        color.shade(1.12f), outlineCol, outlineW
    )
    if (isProposed) {
        val roofCenter = pr.pt((x0 + x1) / 2f, hgt, (z0 + z1) / 2f)
        val beaconTop = pr.pt((x0 + x1) / 2f, hgt + 1.1f, (z0 + z1) / 2f)
        drawLine(Gold, roofCenter, beaconTop, strokeWidth = 4f)
        drawCircle(Gold, radius = 9f, center = beaconTop)
        drawCircle(Navy, radius = 5f, center = beaconTop)
    }
}

private class RenderItem(val depth: Float, val draw: DrawScope.() -> Unit)

fun DrawScope.drawCity3D(
    pr: Proj,
    selection: Set<Int>,
    proposed: List<Building>,
    ghost: Building?,
    outcome: Outcome?,
    simType: SimType,
    layers: Layers,
    animSec: Float
) {
    TrafficSim.step(animSec, selection, proposed, outcome)
    val wave = sin(animSec * 3.2f) * 0.08f
    val pulse = 0.55f + 0.35f * sin(animSec * 4.5f)

    // Storm sky backdrop when flood rain is active
    if (outcome != null && simType == SimType.Flood && layers.water) {
        drawRect(Color(0xFF9EB4C8), Offset.Zero, size)
    }

    // 1. Ground tiles, sand beach, roads, lake, selection, water/heat/congestion overlays
    for (x in 0 until N) for (z in 0 until N) {
        val ct = City.cells[x][z]
        val i = idx(x, z)
        val fx = x.toFloat()
        val fz = z.toFloat()

        val baseCol = when (ct) {
            CellType.Lake -> Color(0xFF1E88E5).shade(0.95f + wave * 0.4f)
            CellType.Beach -> SandColor
            CellType.Road -> if (layers.roads) Color(0xFF455468) else Color(0xFFE3EBF3)
            CellType.Park -> Color(0xFF81C784)
            CellType.Ground -> Color(0xFFE4ECF4)
        }
        poly(
            pr.pt(fx, 0f, fz), pr.pt(fx + 1, 0f, fz),
            pr.pt(fx + 1, 0f, fz + 1), pr.pt(fx, 0f, fz + 1),
            baseCol, Color(0x14000000)
        )

        // Sand beach wet shoreline & animated white surf foam right along the lake edge (x == 20)
        if (ct == CellType.Beach) {
            poly(
                pr.pt(fx + 0.68f, 0.005f, fz), pr.pt(fx + 1f, 0.005f, fz),
                pr.pt(fx + 1f, 0.005f, fz + 1), pr.pt(fx + 0.68f, 0.005f, fz + 1),
                SandWet, Color.Transparent
            )
            val foamX = fx + 0.90f + 0.06f * sin(animSec * 3.0f + z * 0.7f)
            val f1 = pr.pt(foamX, 0.015f, fz)
            val f2 = pr.pt(foamX, 0.015f, fz + 1f)
            drawLine(Color.White.copy(alpha = 0.85f), f1, f2, strokeWidth = 2.8f)
        }

        // Road dashed center line
        if (ct == CellType.Road && layers.roads) {
            if (x in City.RoadLines && z !in City.RoadLines) {
                val p1 = pr.pt(fx + 0.5f, 0.01f, fz + 0.2f)
                val p2 = pr.pt(fx + 0.5f, 0.01f, fz + 0.8f)
                drawLine(Color(0x99FFF59D), p1, p2, strokeWidth = 1.4f)
            } else if (z in City.RoadLines && x !in City.RoadLines) {
                val p1 = pr.pt(fx + 0.2f, 0.01f, fz + 0.5f)
                val p2 = pr.pt(fx + 0.8f, 0.01f, fz + 0.5f)
                drawLine(Color(0x99FFF59D), p1, p2, strokeWidth = 1.4f)
            }
        }

        // Selected area highlight
        if (layers.selection && selection.contains(i)) {
            poly(
                pr.pt(fx, 0.015f, fz), pr.pt(fx + 1, 0.015f, fz),
                pr.pt(fx + 1, 0.015f, fz + 1), pr.pt(fx, 0.015f, fz + 1),
                Cyan.copy(alpha = 0.28f), Cyan.copy(alpha = 0.55f), 1.2f
            )
        }

        // Simulation-specific ground overlays
        if (outcome != null) {
            when (simType) {
                SimType.Flood -> {
                    if (layers.water && outcome.depth[i] > 0.05f && ct != CellType.Lake) {
                        val dep = min(outcome.depth[i], 2.5f)
                        val waterH = 0.05f + dep * 0.14f + wave * 0.04f
                        val a = (0.48f + 0.14f * dep).coerceIn(0.45f, 0.85f)
                        poly(
                            pr.pt(fx, waterH, fz), pr.pt(fx + 1, waterH, fz),
                            pr.pt(fx + 1, waterH, fz + 1), pr.pt(fx, waterH, fz + 1),
                            Color(0xFF1565C0).copy(alpha = a), Color(0x6682B1FF)
                        )
                        // Animated rain splash ripple on flooded cells
                        if ((x + z) % 3 == 0) {
                            val ripPhase = (animSec * 2.2f + (x * 7 + z * 13) * 0.17f) % 1.0f
                            val centerPt = pr.pt(fx + 0.5f, waterH + 0.02f, fz + 0.5f)
                            drawCircle(
                                Color(0xFFE1F5FE).copy(alpha = (1f - ripPhase) * 0.85f),
                                radius = 3f + ripPhase * 12f,
                                center = centerPt,
                                style = Stroke(width = 1.8f)
                            )
                        }
                    }
                }
                SimType.Traffic -> {
                    if (ct == CellType.Road && outcome.roadCongestion[i] > 0.75f) {
                        val c = outcome.roadCongestion[i]
                        val jamCol = if (c > 1.25f) Red.copy(alpha = 0.55f * pulse + 0.2f)
                        else Orange.copy(alpha = 0.50f)
                        poly(
                            pr.pt(fx, 0.02f, fz), pr.pt(fx + 1, 0.02f, fz),
                            pr.pt(fx + 1, 0.02f, fz + 1), pr.pt(fx, 0.02f, fz + 1),
                            jamCol, Color.Transparent
                        )
                    }
                }
                SimType.Environment -> {
                    val h = outcome.cellHeat[i]
                    if (h > 0.5f && ct != CellType.Lake) {
                        val envCol = when {
                            h > 1.25f -> Color(0xFFD84315).copy(alpha = 0.45f)
                            h > 0.80f -> Color(0xFFFF8F00).copy(alpha = 0.35f)
                            else -> Color(0xFF66BB6A).copy(alpha = 0.28f)
                        }
                        poly(
                            pr.pt(fx, 0.02f, fz), pr.pt(fx + 1, 0.02f, fz),
                            pr.pt(fx + 1, 0.02f, fz + 1), pr.pt(fx, 0.02f, fz + 1),
                            envCol, Color.Transparent
                        )
                    }
                }
            }
        }
    }

    // 2. Collect depth-sorted 3D objects: buildings, beach umbrellas, traffic lights, vehicles
    val items = ArrayList<RenderItem>(360)

    // Beach umbrellas along x == 20
    for (z in 1 until N step 3) {
        val d = pr.zr(20.4f, z + 0.5f)
        items.add(RenderItem(d) {
            val base = pr.pt(20.42f, 0f, z + 0.5f)
            val top = pr.pt(20.42f, 0.32f, z + 0.5f)
            drawLine(Color(0xFF5D4037), base, top, strokeWidth = 2.2f)
            val umbCol = if (z % 2 == 0) Color(0xFFFF5252) else Color(0xFF29B6F6)
            drawCircle(umbCol, radius = 6.5f, center = top)
            drawCircle(Color.White, radius = 2.2f, center = top)
        })
    }

    if (layers.buildings) {
        for (b in City.buildings) {
            val d = pr.zr(b.gx + 0.5f, b.gz + 0.5f)
            items.add(RenderItem(d) {
                val fx = b.gx.toFloat()
                val fz = b.gz.toFloat()
                val col = buildingColor(b, outcome)
                drawBox(pr, fx + 0.14f, fz + 0.14f, fx + 0.86f, fz + 0.86f, b.floors * 0.16f, col, false, b.floors)
            })
        }
        for (b in proposed) {
            val d = pr.zr(b.gx + 0.5f, b.gz + 0.5f)
            items.add(RenderItem(d) {
                val fx = b.gx.toFloat()
                val fz = b.gz.toFloat()
                poly(
                    pr.pt(fx - 0.08f, 0.03f, fz - 0.08f),
                    pr.pt(fx + 1.08f, 0.03f, fz - 0.08f),
                    pr.pt(fx + 1.08f, 0.03f, fz + 1.08f),
                    pr.pt(fx - 0.08f, 0.03f, fz + 1.08f),
                    Gold.copy(alpha = 0.35f + 0.25f * pulse), Gold, 2f
                )
                drawBox(
                    pr, fx + 0.10f, fz + 0.10f, fx + 0.90f, fz + 0.90f,
                    b.floors * 0.18f, buildingColor(b, outcome), true, b.floors
                )
            })
        }
        if (ghost != null) {
            val d = pr.zr(ghost.gx + 0.5f, ghost.gz + 0.5f)
            items.add(RenderItem(d) {
                val fx = ghost.gx.toFloat()
                val fz = ghost.gz.toFloat()
                poly(
                    pr.pt(fx - 0.1f, 0.03f, fz - 0.1f),
                    pr.pt(fx + 1.1f, 0.03f, fz - 0.1f),
                    pr.pt(fx + 1.1f, 0.03f, fz + 1.1f),
                    pr.pt(fx - 0.1f, 0.03f, fz + 1.1f),
                    Cyan.copy(alpha = 0.45f * pulse + 0.2f), Gold, 2.5f
                )
                drawBox(
                    pr, fx + 0.10f, fz + 0.10f, fx + 0.90f, fz + 0.90f,
                    ghost.floors * 0.18f, Color(0xFF00E5FF).copy(alpha = 0.82f), true, ghost.floors
                )
            })
        }
    }

    // 3. Live Traffic Lights & Vehicles (Cars, Buses, Trucks) in 3D
    if (layers.roads && layers.traffic) {
        for (rx in TrafficSim.roadCoords) for (rz in TrafficSim.roadCoords) {
            if (City.cells[rx][rz] != CellType.Road) continue
            val d = pr.zr(rx + 0.1f, rz + 0.1f)
            items.add(RenderItem(d) {
                val st = TrafficSim.intersectionLight(rx, rz, animSec)
                val sigCol = when (st) {
                    0 -> Color(0xFF00E676)
                    1 -> Color(0xFFFFEA00)
                    else -> Color(0xFFFF1744)
                }
                val base = pr.pt(rx + 0.08f, 0f, rz + 0.08f)
                val top = pr.pt(rx + 0.08f, 0.48f, rz + 0.08f)
                drawLine(Color(0xFF102027), base, top, strokeWidth = 3.5f)
                drawCircle(Color(0xFF102027), radius = 7.5f, center = top)
                drawCircle(sigCol, radius = 5.5f, center = top)
            })
        }

        for (v in TrafficSim.vehicles) {
            val vx = v.x
            val vz = v.z
            val d = pr.zr(vx, vz)
            items.add(RenderItem(d) {
                val hl = v.kind.len / 2f
                val hw = v.kind.wid / 2f
                val x0 = if (v.horizontal) vx - hl else vx - hw
                val x1 = if (v.horizontal) vx + hl else vx + hw
                val z0 = if (v.horizontal) vz - hw else vz - hl
                val z1 = if (v.horizontal) vz + hw else vz + hl
                drawBox(pr, x0, z0, x1, z1, v.kind.hgt, v.kind.color, false, 1)
                if (v.stopped) {
                    // Glowing red brake indicator when stopped at a red signal or in a traffic queue
                    val roof = pr.pt(vx, v.kind.hgt + 0.10f, vz)
                    drawCircle(Color(0xFFFF1744), radius = 4.5f, center = roof)
                }
            })
        }
    }

    items.sortBy { it.depth }
    for (it in items) {
        it.draw(this)
    }

    // 4. Super Visible Rain Drops & Storm Streaks during Flood Simulation
    if (outcome != null && simType == SimType.Flood && layers.water) {
        for (k in 0 until 110) {
            val seedX = (k * 73 + 19) % 1000 / 1000f
            val seedY = (k * 137 + 43) % 1000 / 1000f
            val fall = (animSec * 2.6f + seedY * 4f) % 1.0f
            val sx = ((seedX + fall * 0.12f) % 1.0f) * size.width
            val sy = fall * size.height
            val len = 28f + (k % 3) * 10f
            val p1 = Offset(sx, sy)
            val p2 = Offset(sx - len * 0.25f, sy + len)
            // High-contrast dark blue outer casing + bright cyan-white raindrop core
            drawLine(Navy.copy(alpha = 0.65f), p1, p2, strokeWidth = 4.5f)
            drawLine(Color(0xFFE0F7FA), p1, p2, strokeWidth = 2.4f)
        }
    } else if (outcome != null && simType == SimType.Environment) {
        for (k in 0 until 22) {
            val zLine = (k * 1.1f + 0.8f) % (N - 2)
            val prog = (animSec * 3.2f + k * 1.4f) % (N - 5)
            val p1 = pr.pt(prog, 1.1f, zLine)
            val p2 = pr.pt(prog + 1.8f, 1.1f, zLine + 0.25f * sin(animSec * 2f + k))
            drawLine(Navy.copy(alpha = 0.55f), p1, p2, strokeWidth = 4.5f)
            drawLine(Color(0xFF00E676), p1, p2, strokeWidth = 2.5f)
            drawCircle(Color(0xFF69F0AE), radius = 4f, center = p2)
        }
    }
}

@Composable
fun City3D(
    modifier: Modifier,
    yaw: MutableState<Float>,
    pitch: MutableState<Float>,
    zoom: MutableState<Float>,
    panX: MutableState<Float>,
    panY: MutableState<Float>,
    selection: Set<Int>,
    proposed: List<Building>,
    ghost: Building?,
    outcome: Outcome?,
    simType: SimType = SimType.Flood,
    layers: Layers,
    onTapCell: ((Int, Int) -> Unit)? = null
) {
    val tapCb by rememberUpdatedState(onTapCell)
    val inf = rememberInfiniteTransition(label = "city3dAnim")
    val animSec by inf.animateFloat(
        initialValue = 0f,
        targetValue = 120f,
        animationSpec = infiniteRepeatable(tween(120000, easing = LinearEasing), RepeatMode.Restart),
        label = "sec"
    )

    Canvas(
        modifier
            .clipToBounds()
            .background(Color(0xFFD6E6F2))
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, z, _ ->
                    if (abs(z - 1f) > 0.015f) {
                        zoom.value = (zoom.value * z).coerceIn(0.55f, 3.4f)
                        panX.value = (panX.value + pan.x).coerceIn(-size.width * 0.6f, size.width * 0.6f)
                        panY.value = (panY.value + pan.y).coerceIn(-size.height * 0.5f, size.height * 0.5f)
                    } else {
                        yaw.value = (yaw.value - pan.x * 0.45f) % 360f
                        pitch.value = (pitch.value + pan.y * 0.28f).coerceIn(18f, 82f)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { off ->
                    val cb = tapCb
                    if (cb != null) {
                        val pr = Proj(
                            size.width.toFloat(), size.height.toFloat(),
                            yaw.value, pitch.value, zoom.value, panX.value, panY.value
                        )
                        val c = pr.cellAt(off)
                        if (c != null) cb(c.first, c.second)
                    }
                }
            }
    ) {
        val pr = Proj(size.width, size.height, yaw.value, pitch.value, zoom.value, panX.value, panY.value)
        drawCity3D(pr, selection, proposed, ghost, outcome, simType, layers, animSec)
    }
}

// ---------- 2D Interactive Map with Sand Beach, Stopping Vehicles & Traffic Signals ----------

enum class Tool { Lasso, Rect, Circle, PanZoom }

private fun pointInPoly(p: Offset, poly: List<Offset>): Boolean {
    var inside = false
    var j = poly.size - 1
    for (i in poly.indices) {
        val a = poly[i]
        val b = poly[j]
        if ((a.y > p.y) != (b.y > p.y) &&
            p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x
        ) inside = !inside
        j = i
    }
    return inside
}

private fun mapLayout(w: Float, h: Float, zoom: Float, panX: Float, panY: Float): Triple<Float, Float, Float> {
    // Fit full 24x24 grid including sand beach (x=20) and lake (x=21..23) cleanly on screen by default
    val baseCell = min(w / N, h / N) * zoom
    val ox = (w - baseCell * N) / 2f + panX
    val oy = (h - baseCell * N) / 2f + panY
    return Triple(baseCell, ox, oy)
}

private fun cellsFor(
    tool: Tool,
    start: Offset,
    cur: Offset,
    lasso: List<Offset>,
    c: Float,
    ox: Float,
    oy: Float
): Set<Int> {
    val res = HashSet<Int>()
    for (x in 0 until N) for (z in 0 until N) {
        if (City.cells[x][z] == CellType.Lake) continue
        val ctr = Offset(ox + (x + 0.5f) * c, oy + (z + 0.5f) * c)
        val ok = when (tool) {
            Tool.Rect -> ctr.x >= min(start.x, cur.x) && ctr.x <= max(start.x, cur.x) &&
                ctr.y >= min(start.y, cur.y) && ctr.y <= max(start.y, cur.y)
            Tool.Circle -> hypot(ctr.x - start.x, ctr.y - start.y) <= hypot(cur.x - start.x, cur.y - start.y)
            Tool.Lasso -> lasso.size > 2 && pointInPoly(ctr, lasso)
            Tool.PanZoom -> false
        }
        if (ok) res.add(idx(x, z))
    }
    return res
}

@Composable
fun CityMap2D(
    modifier: Modifier,
    tool: Tool,
    selection: Set<Int>,
    proposed: List<Building>,
    outcome: Outcome?,
    simType: SimType = SimType.Flood,
    filter: BType?,
    interactive: Boolean,
    mapZoom: MutableState<Float> = remember { mutableStateOf(1.05f) },
    mapPanX: MutableState<Float> = remember { mutableStateOf(0f) },
    mapPanY: MutableState<Float> = remember { mutableStateOf(0f) },
    onSelect: (Set<Int>) -> Unit
) {
    var start by remember { mutableStateOf<Offset?>(null) }
    var cur by remember { mutableStateOf<Offset?>(null) }
    val lasso = remember { mutableStateListOf<Offset>() }
    var live by remember { mutableStateOf<Set<Int>>(emptySet()) }
    val selectCb by rememberUpdatedState(onSelect)

    val inf = rememberInfiniteTransition(label = "map2dAnim")
    val animSec by inf.animateFloat(
        initialValue = 0f,
        targetValue = 120f,
        animationSpec = infiniteRepeatable(tween(120000, easing = LinearEasing), RepeatMode.Restart),
        label = "mapSec"
    )

    Canvas(
        modifier
            .clipToBounds()
            .background(Color(0xFFDCE7F2))
            .pointerInput(tool, interactive) {
                if (!interactive || tool == Tool.PanZoom) {
                    detectTransformGestures { _, pan, z, _ ->
                        mapZoom.value = (mapZoom.value * z).coerceIn(0.85f, 3.0f)
                        val maxPan = size.width * 0.8f * mapZoom.value
                        mapPanX.value = (mapPanX.value + pan.x).coerceIn(-maxPan, maxPan)
                        mapPanY.value = (mapPanY.value + pan.y).coerceIn(-maxPan, maxPan)
                    }
                } else {
                    detectDragGestures(
                        onDragStart = { o ->
                            start = o
                            cur = o
                            lasso.clear()
                            lasso.add(o)
                            live = emptySet()
                        },
                        onDrag = { change, _ ->
                            val s0 = start
                            if (s0 != null) {
                                cur = change.position
                                if (tool == Tool.Lasso) lasso.add(change.position)
                                val (c, ox, oy) = mapLayout(
                                    size.width.toFloat(), size.height.toFloat(),
                                    mapZoom.value, mapPanX.value, mapPanY.value
                                )
                                live = cellsFor(tool, s0, change.position, lasso, c, ox, oy)
                            }
                        },
                        onDragEnd = {
                            if (live.isNotEmpty()) selectCb(live)
                            start = null
                            cur = null
                            lasso.clear()
                            live = emptySet()
                        },
                        onDragCancel = {
                            start = null
                            cur = null
                            lasso.clear()
                            live = emptySet()
                        }
                    )
                }
            }
            .pointerInput(interactive) {
                if (interactive) {
                    detectTapGestures { o ->
                        val (c, ox, oy) = mapLayout(
                            size.width.toFloat(), size.height.toFloat(),
                            mapZoom.value, mapPanX.value, mapPanY.value
                        )
                        val gx = floor((o.x - ox) / c).toInt()
                        val gz = floor((o.y - oy) / c).toInt()
                        if (gx in 0 until N && gz in 0 until N && City.cells[gx][gz] != CellType.Lake) {
                            val spot = HashSet<Int>()
                            for (dx in -2..2) for (dz in -2..2) {
                                val nx = gx + dx
                                val nz = gz + dz
                                if (nx in 0 until N && nz in 0 until N && City.cells[nx][nz] != CellType.Lake) {
                                    spot.add(idx(nx, nz))
                                }
                            }
                            if (spot.isNotEmpty()) selectCb(spot)
                        }
                    }
                }
            }
    ) {
        val (c, ox, oy) = mapLayout(size.width, size.height, mapZoom.value, mapPanX.value, mapPanY.value)
        val showSel: Set<Int> = if (live.isNotEmpty()) live else selection

        TrafficSim.step(animSec, showSel, proposed, outcome)

        // 1. Cells (Ground, Road, Park, Sand Beach, Lake)
        for (x in 0 until N) for (z in 0 until N) {
            val ct = City.cells[x][z]
            val col = when (ct) {
                CellType.Lake -> Color(0xFF2986DF)
                CellType.Beach -> SandColor
                CellType.Road -> Color(0xFF455468)
                CellType.Park -> Color(0xFF81C784)
                CellType.Ground -> Color(0xFFE4ECF4)
            }
            val tl = Offset(ox + x * c, oy + z * c)
            drawRect(col, tl, Size(c, c))
            drawRect(Color(0x14000000), tl, Size(c, c), style = Stroke(1f))

            if (ct == CellType.Beach) {
                // Wet sand strip & white surf wave line along lake border
                drawRect(SandWet, Offset(tl.x + c * 0.68f, tl.y), Size(c * 0.32f, c))
                val waveX = tl.x + c * (0.90f + 0.06f * sin(animSec * 3.0f + z * 0.7f))
                drawLine(Color.White.copy(alpha = 0.9f), Offset(waveX, tl.y), Offset(waveX, tl.y + c), strokeWidth = 2.5f)
                if (z % 3 == 1) {
                    val umbCol = if (z % 2 == 0) Color(0xFFFF5252) else Color(0xFF29B6F6)
                    drawCircle(umbCol, radius = c * 0.22f, center = Offset(tl.x + c * 0.42f, tl.y + c * 0.5f))
                }
            }

            if (ct == CellType.Park) {
                drawCircle(Color(0xFF4CAF50), radius = c * 0.22f, center = Offset(tl.x + c * 0.35f, tl.y + c * 0.38f))
                drawCircle(Color(0xFF388E3C), radius = c * 0.18f, center = Offset(tl.x + c * 0.68f, tl.y + c * 0.65f))
            }

            if (ct == CellType.Road) {
                if (x in City.RoadLines && z !in City.RoadLines) {
                    drawLine(
                        Color(0x99FFF59D),
                        Offset(tl.x + c * 0.5f, tl.y + c * 0.15f),
                        Offset(tl.x + c * 0.5f, tl.y + c * 0.85f),
                        strokeWidth = 1.5f
                    )
                } else if (z in City.RoadLines && x !in City.RoadLines) {
                    drawLine(
                        Color(0x99FFF59D),
                        Offset(tl.x + c * 0.15f, tl.y + c * 0.5f),
                        Offset(tl.x + c * 0.85f, tl.y + c * 0.5f),
                        strokeWidth = 1.5f
                    )
                }
            }

            val i = idx(x, z)
            if (outcome != null) {
                when (simType) {
                    SimType.Flood -> if (outcome.depth[i] > 0.05f && ct != CellType.Lake) {
                        drawRect(Color(0xFF1565C0).copy(alpha = 0.48f), tl, Size(c, c))
                    }
                    SimType.Traffic -> if (ct == CellType.Road && outcome.roadCongestion[i] > 0.85f) {
                        val jc = if (outcome.roadCongestion[i] > 1.25f) Red else Orange
                        drawRect(jc.copy(alpha = 0.55f), tl, Size(c, c))
                    }
                    SimType.Environment -> if (outcome.cellHeat[i] > 0.6f && ct != CellType.Lake) {
                        val hc = if (outcome.cellHeat[i] > 1.2f) Red else Orange
                        drawRect(hc.copy(alpha = 0.38f), tl, Size(c, c))
                    }
                }
            }
        }

        // 2. Existing & Proposed Buildings
        val all = City.buildings + proposed
        for (b in all) {
            val rc = riskColor(outcome?.risks?.get(b.id))
            var col = rc ?: if (b.proposed) Color(0xFF00E5FF) else typeColor(b.type).shade(1f - b.floors * 0.02f)
            if (filter != null && b.type != filter && !b.proposed) col = col.copy(alpha = 0.22f)
            val pad = if (b.proposed) 0.08f else 0.16f
            val tl = Offset(ox + (b.gx + pad) * c, oy + (b.gz + pad) * c)
            val sz = Size(c * (1f - 2 * pad), c * (1f - 2 * pad))
            drawRect(col, tl, sz)
            if (b.proposed) {
                drawRect(Gold, tl, sz, style = Stroke(3.5f))
            }
        }

        // 3. Selection overlay
        for (i in showSel) {
            val tl = Offset(ox + (i / N) * c, oy + (i % N) * c)
            drawRect(
                (if (live.isNotEmpty()) Blue else Cyan).copy(alpha = 0.32f), tl, Size(c, c)
            )
            drawRect(Cyan.copy(alpha = 0.7f), tl, Size(c, c), style = Stroke(1.5f))
        }

        // 4. Intersection Traffic Lights (Red / Yellow / Green)
        for (rx in TrafficSim.roadCoords) for (rz in TrafficSim.roadCoords) {
            if (City.cells[rx][rz] != CellType.Road) continue
            val st = TrafficSim.intersectionLight(rx, rz, animSec)
            val hCol = when (st) {
                0 -> Color(0xFF00E676)
                1 -> Color(0xFFFFEA00)
                else -> Color(0xFFFF1744)
            }
            val vCol = when (st) {
                2 -> Color(0xFF00E676)
                1 -> Color(0xFFFFEA00)
                else -> Color(0xFFFF1744)
            }
            val ic = Offset(ox + (rx + 0.5f) * c, oy + (rz + 0.5f) * c)
            drawCircle(Color(0xFF102027), radius = c * 0.25f, center = ic)
            drawCircle(hCol, radius = c * 0.11f, center = Offset(ic.x - c * 0.09f, ic.y))
            drawCircle(vCol, radius = c * 0.11f, center = Offset(ic.x + c * 0.09f, ic.y))
        }

        // 5. Animated Cars, Buses & Trucks (strictly on land roads, stopping at red signals!)
        for (v in TrafficSim.vehicles) {
            val vx = v.x
            val vz = v.z
            val wVeh = (if (v.horizontal) v.kind.len else v.kind.wid) * c
            val hVeh = (if (v.horizontal) v.kind.wid else v.kind.len) * c
            val vtl = Offset(ox + vx * c - wVeh / 2f, oy + vz * c - hVeh / 2f)
            if (v.stopped) {
                drawCircle(Red.copy(alpha = 0.45f), radius = max(wVeh, hVeh) * 0.90f, center = Offset(ox + vx * c, oy + vz * c))
            }
            drawRect(v.kind.color, vtl, Size(wVeh, hVeh))
            drawRect(Navy, vtl, Size(wVeh, hVeh), style = Stroke(1.3f))
        }

        // 6. Visible rain streaks on 2D map when viewing Flood results
        if (outcome != null && simType == SimType.Flood) {
            for (k in 0 until 75) {
                val seedX = (k * 73 + 19) % 1000 / 1000f
                val seedY = (k * 137 + 43) % 1000 / 1000f
                val fall = (animSec * 2.5f + seedY * 4f) % 1.0f
                val sx = ((seedX + fall * 0.12f) % 1.0f) * size.width
                val sy = fall * size.height
                val p1 = Offset(sx, sy)
                val p2 = Offset(sx - 7f, sy + 26f)
                drawLine(Navy.copy(alpha = 0.6f), p1, p2, strokeWidth = 4f)
                drawLine(Color(0xFFE0F7FA), p1, p2, strokeWidth = 2f)
            }
        }

        // 7. Active drag selection shape
        val s0 = start
        val c0 = cur
        val dash = Stroke(width = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f)))
        if (s0 != null && c0 != null) {
            when (tool) {
                Tool.Rect -> drawRect(
                    Navy,
                    Offset(min(s0.x, c0.x), min(s0.y, c0.y)),
                    Size(abs(c0.x - s0.x), abs(c0.y - s0.y)),
                    style = dash
                )
                Tool.Circle -> drawCircle(Navy, hypot(c0.x - s0.x, c0.y - s0.y), s0, style = dash)
                Tool.Lasso -> {
                    if (lasso.size > 1) {
                        val p = Path()
                        p.moveTo(lasso[0].x, lasso[0].y)
                        for (k in 1 until lasso.size) p.lineTo(lasso[k].x, lasso[k].y)
                        drawPath(p, Navy, style = dash)
                    }
                }
                Tool.PanZoom -> {}
            }
        }
    }
}
