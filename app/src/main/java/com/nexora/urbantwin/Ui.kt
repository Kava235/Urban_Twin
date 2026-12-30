package com.nexora.urbantwin

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------- shared components ----------

@Composable
fun Header(title: String, onBack: (() -> Unit)?, trailing: @Composable (() -> Unit)? = null) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Navy)
                .height(60.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
            }
            Text(
                title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (onBack == null) 16.dp else 0.dp)
            )
            if (trailing != null) trailing()
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(Cyan)
        )
    }
}

@Composable
fun ActionButton(
    text: String, icon: ImageVector, color: Color, modifier: Modifier = Modifier,
    enabled: Boolean = true, onClick: () -> Unit
) {
    Row(
        modifier
            .height(54.dp)
            .background(if (enabled) color else Grey)
            .border(2.dp, Navy)
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
fun SmallSquareButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .background(Color.White)
            .border(2.dp, Navy)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, desc, tint = Navy, modifier = Modifier.size(20.dp)) }
}

fun tileIcon(i: Int, type: SimType): ImageVector = when (i) {
    0 -> when (type) {
        SimType.Flood -> Icons.Filled.Home
        SimType.Traffic -> Icons.Filled.Traffic
        SimType.Environment -> Icons.Filled.Thermostat
    }
    1 -> when (type) {
        SimType.Flood -> Icons.Filled.WaterDrop
        SimType.Traffic -> Icons.Filled.DirectionsCar
        SimType.Environment -> Icons.Filled.Air
    }
    else -> when (type) {
        SimType.Flood -> Icons.Filled.People
        SimType.Traffic -> Icons.Filled.Schedule
        SimType.Environment -> Icons.Filled.Park
    }
}

@Composable
fun StatTile(icon: ImageVector, label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .height(102.dp)
            .background(Light)
            .border(2.dp, Navy)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = Blue, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, fontSize = 11.sp, color = Grey, textAlign = TextAlign.Center, lineHeight = 12.sp)
        Spacer(Modifier.height(2.dp))
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Navy, textAlign = TextAlign.Center)
    }
}

@Composable
fun SurroundingInfoSheet(area: AreaAnalysis, proposedCount: Int, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", fontWeight = FontWeight.Bold) }
        },
        title = {
            Column {
                Text("Surrounding Area Intelligence", fontSize = 13.sp, color = Blue, fontWeight = FontWeight.Bold)
                Text(area.districtName, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Navy)
                Text(area.tagline, fontSize = 12.sp, color = Grey)
            }
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Selected: ${area.cellCount} grid cells · ${area.existingBuildings} existing buildings · ${area.roadCells} road segments · ${area.parkCells} park cells",
                    fontSize = 12.sp, color = Navy, fontWeight = FontWeight.Medium
                )
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Light)
                        .border(1.5.dp, Border)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Pre-loaded Physical & Environmental Baseline", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Navy)
                    Text("• Elevation: ${String.format("%.1f m", area.avgElevationM)} above lake level", fontSize = 12.sp, color = Navy)
                    Text("• Soil & Ground: ${area.soilType}", fontSize = 12.sp, color = Navy)
                    Text("• Storm Drainage Capacity: ${area.drainageMmHr} mm/hr", fontSize = 12.sp, color = Navy)
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFE8F5E9))
                        .border(1.5.dp, Green)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        if (proposedCount > 0) "Before vs After ($proposedCount Proposed Building(s))"
                        else "Current Surroundings (Add a building to see shift)",
                        fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Navy
                    )
                    Text("• Peak Traffic: ${area.baseTrafficVehHr} → ${area.projectedTrafficVehHr} veh/hr", fontSize = 12.sp, color = Navy)
                    Text("• Avg Corridor Speed: ${area.baseSpeedKmh} → ${area.projectedSpeedKmh} km/h", fontSize = 12.sp, color = Navy)
                    Text("• Air Quality (AQI): ${area.baseAqi} → ${area.projectedAqi} AQI", fontSize = 12.sp, color = Navy)
                    Text("• Local Temperature: ${String.format("%.1f°C", area.baseTempC)} → ${String.format("%.1f°C", area.projectedTempC)}", fontSize = 12.sp, color = Navy)
                    Text("• Tree Canopy Cover: ${area.baseCanopyPct.toInt()}% → ${area.projectedCanopyPct.toInt()}%", fontSize = 12.sp, color = Navy)
                    Text("• Surface Runoff Index: ${area.baseRunoffIndex}% → ${area.projectedRunoffIndex}%", fontSize = 12.sp, color = Navy)
                }
                Text(area.summaryNote, fontSize = 12.sp, color = Grey)
            }
        }
    )
}

@Composable
fun CompactAreaBanner(
    area: AreaAnalysis,
    proposedCount: Int,
    onMoreInfo: () -> Unit,
    onPrimaryAction: (() -> Unit)? = null,
    primaryLabel: String = "Open 3D ›"
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Navy.copy(alpha = 0.95f))
            .border(1.5.dp, Cyan)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${area.districtName}  (${area.cellCount} cells · ${area.existingBuildings} bldgs" +
                        (if (proposedCount > 0) " · +$proposedCount new)" else ")"),
                    color = Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp
                )
                Text(area.tagline, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
            }
            Text(
                "Info",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .border(1.dp, Cyan)
                    .clickable(onClick = onMoreInfo)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
            if (onPrimaryAction != null) {
                Spacer(Modifier.width(6.dp))
                Text(
                    primaryLabel,
                    color = Navy,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(Cyan)
                        .clickable(onClick = onPrimaryAction)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Elev: ${String.format("%.1fm", area.avgElevationM)}", color = Color.White, fontSize = 11.sp)
            Text("Drain: ${area.drainageMmHr}mm/h", color = Color.White, fontSize = 11.sp)
            Text("AQI: ${area.baseAqi}→${area.projectedAqi}", color = Color(0xFF80CBC4), fontSize = 11.sp)
            Text("Traffic: ${area.projectedTrafficVehHr}/h", color = Color(0xFFFFCC80), fontSize = 11.sp)
        }
    }
}

// ---------- app root ----------

@Composable
fun UrbanTwinApp(vm: AppVM = viewModel()) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Navy, secondary = Cyan)) {
        BackHandler(enabled = vm.stack.size > 1) { vm.back() }
        Column(
            Modifier
                .fillMaxSize()
                .background(Navy)
                .systemBarsPadding()
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.White)
            ) {
                when (vm.screen) {
                    Screen.Home -> HomeScreen(vm)
                    Screen.Map -> MapScreen(vm)
                    Screen.Twin -> TwinScreen(vm)
                    Screen.Add -> AddScreen(vm)
                    Screen.Setup -> SetupScreen(vm)
                    Screen.Results -> ResultsScreen(vm)
                    Screen.Details -> DetailsScreen(vm)
                    Screen.History -> HistoryScreen(vm)
                }
            }
        }
    }
}

// ---------- 1. Home ----------

@Composable
fun HomeCard(tint: Color, icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(92.dp)
            .background(Color.White)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(92.dp)
                .background(tint),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(44.dp)) }
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 18.dp)
        ) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Navy)
            Text(sub, fontSize = 13.sp, color = Grey)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = Navy, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(10.dp))
    }
}

@Composable
fun HomeScreen(vm: AppVM) {
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .weight(0.36f)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painterResource(R.drawable.urbantwin_logo), "UrbanTwin",
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                contentScale = ContentScale.Fit
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .weight(0.64f)
                .background(Navy)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Cyan)
            )
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
            ) {
                Text(
                    "WHAT DO YOU WANT TO DO?", color = Cyan, fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp
                )
                HomeCard(Blue, Icons.Filled.Map, "Explore City", "Open live map, traffic & district info") {
                    vm.go(Screen.Map)
                }
                HomeCard(Teal, Icons.Filled.ViewInAr, "New Simulation", "Add building and run simulation") {
                    vm.go(Screen.Twin)
                }
                HomeCard(Orange, Icons.Filled.History, "History", "View past simulations") {
                    vm.go(Screen.History)
                }
            }
            Text(
                "TEAM NEXORA  ·  BATCH 19", color = Color(0xFF7F94AD), fontSize = 11.sp,
                fontWeight = FontWeight.Medium, letterSpacing = 1.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp)
            )
        }
    }
}

// ---------- 2. City map / select area ----------

@Composable
fun MapScreen(vm: AppVM) {
    val ctx = LocalContext.current
    var tool by remember { mutableStateOf(Tool.Rect) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<BType?>(null) }
    var filterMenu by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }

    val mapZoom = remember { mutableStateOf(1.02f) }
    val mapPanX = remember { mutableStateOf(0f) }
    val mapPanY = remember { mutableStateOf(0f) }

    val areaInfo = vm.currentAreaAnalysis()
    if (showInfoSheet) {
        SurroundingInfoSheet(areaInfo, vm.proposed.size) { showInfoSheet = false }
    }

    fun search() {
        val q = query.trim().lowercase()
        val d = City.districts.firstOrNull { it.name.lowercase().contains(q) || q.contains(it.name.lowercase()) }
        if (q.isNotEmpty() && d != null) {
            vm.selection = City.districtCells(d)
        } else if (q.contains("lake")) {
            vm.selection = City.districtCells(City.districts[2])
        } else if (q.contains("eco") || q.contains("tech") || q.contains("park")) {
            vm.selection = City.districtCells(City.districts[3])
        } else if (q.contains("indus")) {
            vm.selection = City.districtCells(City.districts[4])
        } else {
            Toast.makeText(ctx, "Try: Old Town, Central, Lakeside, Eco, Industrial, Hillview", Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxSize()) {
        Header("City Map · Select Area", onBack = { vm.back() }, trailing = {
            TextButton(onClick = { showInfoSheet = true }) {
                Text("Area Info", color = Cyan, fontWeight = FontWeight.Bold)
            }
        })
        Column(
            Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier
                        .weight(1f)
                        .height(42.dp)
                        .border(2.dp, Navy)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Search, null, tint = Navy)
                    Spacer(Modifier.width(6.dp))
                    androidx.compose.foundation.text.BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = androidx.compose.ui.text.TextStyle(color = Navy, fontSize = 14.sp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { search() }),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (query.isEmpty()) Text("Search district...", color = Color(0xFF7A8794), fontSize = 14.sp)
                            inner()
                        }
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box {
                    Box(
                        Modifier
                            .size(42.dp)
                            .background(Navy)
                            .clickable { filterMenu = true },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Filled.FilterList, "Filter", tint = Color.White) }
                    DropdownMenu(expanded = filterMenu, onDismissRequest = { filterMenu = false }) {
                        DropdownMenuItem(text = { Text("All buildings") }, onClick = { filter = null; filterMenu = false })
                        for (t in BType.values()) {
                            DropdownMenuItem(text = { Text(t.label) }, onClick = { filter = t; filterMenu = false })
                        }
                    }
                }
            }
            Row(
                Modifier
                    .padding(top = 6.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (d in City.districts) {
                    val isSelectedDistrict = areaInfo.districtName == d.name && vm.selection.isNotEmpty()
                    Text(
                        d.name,
                        fontSize = 12.sp,
                        color = if (isSelectedDistrict) Color.White else Navy,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .background(if (isSelectedDistrict) Blue else Color.White)
                            .border(1.5.dp, Navy)
                            .clickable { vm.selection = City.districtCells(d) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            CityMap2D(
                Modifier.fillMaxSize(), tool, vm.selection, vm.proposed, null, SimType.Flood, filter, true,
                mapZoom = mapZoom, mapPanX = mapPanX, mapPanY = mapPanY
            ) { vm.selection = it }

            // Legend for live vehicles & signals
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .background(Color.White.copy(alpha = 0.90f))
                    .border(1.dp, Navy)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("● Car", color = Color(0xFFD32F2F), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("■ Bus", color = Color(0xFFEF6C00), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("■ Truck", color = Navy, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text("🚦 Signals", color = Green, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            // Zoom +/- controls on right side of map
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallSquareButton(Icons.Filled.Add, "Zoom in") {
                    mapZoom.value = (mapZoom.value * 1.25f).coerceAtMost(3.0f)
                }
                SmallSquareButton(Icons.Filled.Remove, "Zoom out") {
                    mapZoom.value = (mapZoom.value / 1.25f).coerceAtLeast(0.85f)
                }
                SmallSquareButton(Icons.Filled.CenterFocusStrong, "Reset map") {
                    mapZoom.value = 1.02f
                    mapPanX.value = 0f
                    mapPanY.value = 0f
                }
            }
        }
        CompactAreaBanner(
            area = areaInfo,
            proposedCount = vm.proposed.size,
            onMoreInfo = { showInfoSheet = true },
            onPrimaryAction = { vm.go(Screen.Twin) },
            primaryLabel = "Open 3D ›"
        )
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color.White)
                .border(BorderStroke(2.dp, Navy))
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for ((t, icon, name) in listOf(
                Triple(Tool.Lasso, Icons.Filled.Gesture, "Lasso"),
                Triple(Tool.Rect, Icons.Filled.CropSquare, "Rectangle"),
                Triple(Tool.Circle, Icons.Filled.RadioButtonUnchecked, "Circle"),
                Triple(Tool.PanZoom, Icons.Filled.OpenWith, "Pan/Zoom")
            )) {
                val active = tool == t
                Column(
                    Modifier
                        .weight(1f)
                        .height(68.dp)
                        .background(if (active) Blue else Color.White)
                        .border(2.dp, Navy)
                        .clickable { tool = t },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(icon, name, tint = if (active) Color.White else Navy, modifier = Modifier.size(26.dp))
                    Text(name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (active) Color.White else Navy)
                }
            }
        }
    }
}

// ---------- 3. Digital twin 3D ----------

@Composable
fun LayersDialog(vm: AppVM, onDismiss: () -> Unit) {
    val l = vm.layers
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        title = { Text("3D Twin Layers") },
        text = {
            Column {
                @Composable
                fun row(label: String, v: Boolean, set: (Boolean) -> Unit) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = v, onCheckedChange = set)
                        Text(label)
                    }
                }
                row("Buildings (Existing & Proposed)", l.buildings) { vm.layers = vm.layers.copy(buildings = it) }
                row("Roads & Lane Markings", l.roads) { vm.layers = vm.layers.copy(roads = it) }
                row("Live Traffic (Cars, Buses, Trucks, Lights)", l.traffic) { vm.layers = vm.layers.copy(traffic = it) }
                row("Flood Water & Rain", l.water) { vm.layers = vm.layers.copy(water = it) }
                row("Selected District Highlight", l.selection) { vm.layers = vm.layers.copy(selection = it) }
            }
        }
    )
}

@Composable
fun HintChip(text: String, modifier: Modifier) {
    Text(
        text, color = Navy, fontSize = 11.sp, fontWeight = FontWeight.Medium,
        modifier = modifier
            .background(Color.White.copy(alpha = 0.90f))
            .border(1.dp, Navy)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
fun TwinScreen(vm: AppVM) {
    val yaw = remember { mutableStateOf(38f) }
    val pitch = remember { mutableStateOf(42f) }
    val zoom = remember { mutableStateOf(1.15f) }
    val panX = remember { mutableStateOf(0f) }
    val panY = remember { mutableStateOf(0f) }
    var showLayers by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }

    val areaInfo = vm.currentAreaAnalysis()
    if (showLayers) LayersDialog(vm) { showLayers = false }
    if (showInfoSheet) SurroundingInfoSheet(areaInfo, vm.proposed.size) { showInfoSheet = false }

    Column(Modifier.fillMaxSize()) {
        Header("Digital Twin · 3D View", onBack = { vm.back() }, trailing = {
            IconButton(onClick = { showInfoSheet = true }) {
                Icon(Icons.Filled.Info, "Area Info", tint = Cyan)
            }
            IconButton(onClick = { showLayers = true }) {
                Icon(Icons.Filled.Layers, "Layers", tint = Color.White)
            }
        })
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            City3D(
                Modifier.fillMaxSize(), yaw, pitch, zoom, panX, panY,
                vm.selection, vm.proposed, null, vm.outcome, vm.params.type, vm.layers
            )
            HintChip(
                "Drag Left/Right: 360° Rotate · Drag Up/Down: Tilt (${pitch.value.toInt()}°) · Pinch: Zoom",
                Modifier.align(Alignment.TopStart).padding(8.dp)
            )
            // Camera angle presets + Zoom buttons on the right
            Column(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallSquareButton(Icons.Filled.Add, "Zoom in") { zoom.value = (zoom.value * 1.25f).coerceAtMost(3.4f) }
                SmallSquareButton(Icons.Filled.Remove, "Zoom out") { zoom.value = (zoom.value / 1.25f).coerceAtLeast(0.55f) }
                SmallSquareButton(Icons.Filled.Refresh, "Reset 3D") {
                    yaw.value = 38f; pitch.value = 42f; zoom.value = 1.15f; panX.value = 0f; panY.value = 0f
                }
            }
        }
        CompactAreaBanner(
            area = areaInfo,
            proposedCount = vm.proposed.size,
            onMoreInfo = { showInfoSheet = true },
            onPrimaryAction = null
        )
        Row(
            Modifier
                .fillMaxWidth()
                .border(BorderStroke(2.dp, Navy))
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ActionButton("Add Building", Icons.Filled.DomainAdd, Blue, Modifier.weight(1f)) { vm.go(Screen.Add) }
            ActionButton("Run / View Sim", Icons.Filled.PlayArrow, Green, Modifier.weight(1f)) {
                vm.go(Screen.Setup)
            }
        }
    }
}

// ---------- 4. Add building ----------

@Composable
fun AddScreen(vm: AppVM) {
    val ctx = LocalContext.current
    val yaw = remember { mutableStateOf(38f) }
    val pitch = remember { mutableStateOf(44f) }
    val zoom = remember { mutableStateOf(1.3f) }
    val panX = remember { mutableStateOf(0f) }
    val panY = remember { mutableStateOf(0f) }
    var typeMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val g = vm.ghostCell
        if (g == null || !vm.isFree(g)) vm.ghostCell = vm.findSpot()
    }

    val ghostB = vm.ghost()
    val previewList = vm.proposed + listOfNotNull(ghostB)
    val previewAnalysis = City.analyzeArea(vm.selection, previewList)

    Column(Modifier.fillMaxSize()) {
        Header("Add Proposed Building", onBack = { vm.back() })
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            City3D(
                Modifier.fillMaxSize(), yaw, pitch, zoom, panX, panY,
                vm.selection, vm.proposed, ghostB, null, SimType.Flood, vm.layers,
                onTapCell = { x, z ->
                    if (vm.isFree(idx(x, z))) {
                        vm.ghostCell = idx(x, z)
                        Toast.makeText(ctx, "Moved preview to ($x, $z)", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(ctx, "Cell ($x, $z) has a road/building/lake — tap an open ground cell", Toast.LENGTH_SHORT).show()
                    }
                }
            )
            HintChip(
                "Tap any open ground spot to position · Cyan/Gold Beacon = Your New Building",
                Modifier.align(Alignment.TopStart).padding(8.dp)
            )
            Column(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallSquareButton(Icons.Filled.Add, "Zoom in") { zoom.value = (zoom.value * 1.25f).coerceAtMost(3.4f) }
                SmallSquareButton(Icons.Filled.Remove, "Zoom out") { zoom.value = (zoom.value / 1.25f).coerceAtLeast(0.55f) }
            }
            // Live Surrounding Impact Preview Banner
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(6.dp)
                    .background(Navy.copy(alpha = 0.92f))
                    .border(1.5.dp, Gold)
                    .padding(8.dp)
            ) {
                Text(
                    "Live Surrounding Impact Preview in ${previewAnalysis.districtName}:",
                    color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
                Text(
                    "Traffic: ${previewAnalysis.baseTrafficVehHr}→${previewAnalysis.projectedTrafficVehHr} veh/h  ·  " +
                        "Temp: ${String.format("%.1f", previewAnalysis.baseTempC)}→${String.format("%.1f°C", previewAnalysis.projectedTempC)}  ·  " +
                        "Runoff: ${previewAnalysis.baseRunoffIndex}→${previewAnalysis.projectedRunoffIndex}%",
                    color = Color.White, fontSize = 11.sp
                )
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .border(BorderStroke(2.dp, Navy))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Building Type", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = Navy, fontSize = 14.sp)
                Box {
                    Row(
                        Modifier
                            .width(200.dp)
                            .height(44.dp)
                            .border(2.dp, Navy)
                            .clickable { typeMenu = true }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(vm.draftType.label, Modifier.weight(1f), color = Navy, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Icon(Icons.Filled.ArrowDropDown, null, tint = Navy)
                    }
                    DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                        for (t in BType.values()) {
                            DropdownMenuItem(text = { Text(t.label) }, onClick = { vm.draftType = t; typeMenu = false })
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Height (Floors)", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = Navy, fontSize = 14.sp)
                Row(
                    Modifier
                        .width(200.dp)
                        .height(44.dp)
                        .border(2.dp, Navy),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .width(52.dp)
                            .fillMaxHeight()
                            .clickable { if (vm.draftFloors > 1) vm.draftFloors -= 1 },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Filled.Remove, "Fewer", tint = Navy) }
                    Text(
                        "${vm.draftFloors} Floors", Modifier.weight(1f), textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold, color = Navy, fontSize = 15.sp
                    )
                    Box(
                        Modifier
                            .width(52.dp)
                            .fillMaxHeight()
                            .clickable { if (vm.draftFloors < 24) vm.draftFloors += 1 },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Filled.Add, "More", tint = Navy) }
                }
            }
            if (vm.proposed.isNotEmpty()) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Placed (${vm.proposed.size}):", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Navy)
                    for (b in vm.proposed) {
                        Row(
                            Modifier
                                .background(Cyan.copy(alpha = 0.22f))
                                .border(1.5.dp, Navy)
                                .clickable { vm.removeProposed(b.id) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${b.type.label} ${b.floors}F", fontSize = 12.sp, color = Navy, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Filled.Close, "Remove", tint = Navy, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton("Place Building", Icons.Filled.Place, Blue, Modifier.weight(1f)) {
                    if (vm.place()) {
                        Toast.makeText(ctx, "Placed! Total proposed buildings: ${vm.proposed.size}", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(ctx, "Tap an open ground spot first", Toast.LENGTH_SHORT).show()
                    }
                }
                ActionButton("Simulate ›", Icons.Filled.PlayArrow, Green, Modifier.weight(1f)) {
                    vm.ensurePlacedBeforeSimulate()
                    vm.go(Screen.Setup)
                }
            }
        }
    }
}

// ---------- 5. Simulation setup ----------

@Composable
fun SetupScreen(vm: AppVM) {
    var histMenu by remember { mutableStateOf(false) }
    val p = vm.params
    val area = vm.currentAreaAnalysis()

    Column(Modifier.fillMaxSize()) {
        Header("Simulation Setup", onBack = { vm.back() })
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Select Simulation Scenario", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Navy)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((t, icon) in listOf(
                    Pair(SimType.Flood, Icons.Filled.WaterDrop),
                    Pair(SimType.Traffic, Icons.Filled.Traffic),
                    Pair(SimType.Environment, Icons.Filled.Park)
                )) {
                    val active = p.type == t
                    Column(
                        Modifier
                            .weight(1f)
                            .height(84.dp)
                            .background(if (active) Blue else Color.White)
                            .border(2.dp, Navy)
                            .clickable { vm.params = p.copy(type = t) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(icon, t.label, tint = if (active) Color.White else Navy, modifier = Modifier.size(28.dp))
                        Text(t.label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = if (active) Color.White else Navy)
                    }
                }
            }

            // Dynamic parameters for EACH of the 3 simulation modes
            Text("Set ${p.type.label} Parameters", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Navy)
            when (p.type) {
                SimType.Flood -> {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .border(2.dp, Border)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row {
                            Text("Lake Surge / Water Level (m)", Modifier.weight(1f), color = Navy, fontWeight = FontWeight.SemiBold)
                            Text(String.format("%.1f m", p.waterLevel), color = Blue, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = p.waterLevel,
                            onValueChange = { vm.params = p.copy(waterLevel = Math.round(it * 10) / 10f) },
                            valueRange = 0.5f..6f,
                            colors = SliderDefaults.colors(thumbColor = Navy, activeTrackColor = Cyan)
                        )
                        Row {
                            Text("Rainfall Intensity (mm/hr)", Modifier.weight(1f), color = Navy, fontWeight = FontWeight.SemiBold)
                            Text("${p.rainfall} mm/hr", color = Blue, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = p.rainfall.toFloat(),
                            onValueChange = { vm.params = p.copy(rainfall = (Math.round(it / 5f) * 5)) },
                            valueRange = 10f..300f,
                            colors = SliderDefaults.colors(thumbColor = Navy, activeTrackColor = Cyan)
                        )
                        Text("Historical Return Period", color = Navy, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Box {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .border(2.dp, Navy)
                                    .clickable { histMenu = true }
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(HISTORY_OPTIONS[p.history], Modifier.weight(1f), color = Navy)
                                Icon(Icons.Filled.ArrowDropDown, null, tint = Navy)
                            }
                            DropdownMenu(expanded = histMenu, onDismissRequest = { histMenu = false }) {
                                HISTORY_OPTIONS.forEachIndexed { i, s ->
                                    DropdownMenuItem(text = { Text(s) }, onClick = { vm.params = p.copy(history = i); histMenu = false })
                                }
                            }
                        }
                    }
                }

                SimType.Traffic -> {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .border(2.dp, Border)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row {
                            Text("Peak Hour Demand Multiplier", Modifier.weight(1f), color = Navy, fontWeight = FontWeight.SemiBold)
                            Text(String.format("%.1fx", p.trafficMultiplier), color = Orange, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = p.trafficMultiplier,
                            onValueChange = { vm.params = p.copy(trafficMultiplier = Math.round(it * 10) / 10f) },
                            valueRange = 0.8f..2.5f,
                            colors = SliderDefaults.colors(thumbColor = Navy, activeTrackColor = Orange)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Adaptive AI Signal Timing", fontWeight = FontWeight.SemiBold, color = Navy, fontSize = 14.sp)
                                Text("Synchronize green waves at intersections (-18% delay)", fontSize = 12.sp, color = Grey)
                            }
                            Switch(checked = p.signalTimingOpt, onCheckedChange = { vm.params = p.copy(signalTimingOpt = it) })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Dedicated Bus & Metro Feeder", fontWeight = FontWeight.SemiBold, color = Navy, fontSize = 14.sp)
                                Text("Shifts 22% of car commuters to public transit", fontSize = 12.sp, color = Grey)
                            }
                            Switch(checked = p.transitBoost, onCheckedChange = { vm.params = p.copy(transitBoost = it) })
                        }
                    }
                }

                SimType.Environment -> {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .border(2.dp, Border)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row {
                            Text("Prevailing Wind Speed (km/h)", Modifier.weight(1f), color = Navy, fontWeight = FontWeight.SemiBold)
                            Text("${p.windSpeedKmh.toInt()} km/h", color = Green, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = p.windSpeedKmh,
                            onValueChange = { vm.params = p.copy(windSpeedKmh = Math.round(it).toFloat()) },
                            valueRange = 4f..35f,
                            colors = SliderDefaults.colors(thumbColor = Navy, activeTrackColor = Green)
                        )
                        Row {
                            Text("Green Tree Buffer & Bioswales (%)", Modifier.weight(1f), color = Navy, fontWeight = FontWeight.SemiBold)
                            Text("${p.greenBufferPct}%", color = Green, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = p.greenBufferPct.toFloat(),
                            onValueChange = { vm.params = p.copy(greenBufferPct = Math.round(it)) },
                            valueRange = 0f..50f,
                            colors = SliderDefaults.colors(thumbColor = Navy, activeTrackColor = Green)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Cool Reflective & Solar Roofs", fontWeight = FontWeight.SemiBold, color = Navy, fontSize = 14.sp)
                                Text("Cuts urban heat island effect by 18%", fontSize = 12.sp, color = Grey)
                            }
                            Switch(checked = p.solarReflectiveRoofs, onCheckedChange = { vm.params = p.copy(solarReflectiveRoofs = it) })
                        }
                    }
                }
            }

            // Pre-loaded Surrounding Area Context Card
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Light)
                    .border(2.dp, Navy)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Target Area: ${area.districtName} (${area.cellCount} cells)", fontWeight = FontWeight.Bold, color = Navy, fontSize = 14.sp)
                Text("Proposed Buildings Active: ${vm.proposed.size}  ·  Existing Buildings: ${area.existingBuildings}", color = Blue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("• Soil & Drainage: ${area.soilType} (${area.drainageMmHr} mm/hr capacity)", fontSize = 12.sp, color = Navy)
                Text("• Traffic Corridor: ${area.baseTrafficVehHr} → ${area.projectedTrafficVehHr} veh/hr (${area.baseSpeedKmh}→${area.projectedSpeedKmh} km/h)", fontSize = 12.sp, color = Navy)
                Text("• Micro-Climate: ${String.format("%.1f°C", area.baseTempC)} → ${String.format("%.1f°C", area.projectedTempC)} · AQI ${area.baseAqi}→${area.projectedAqi} · Canopy ${area.projectedCanopyPct.toInt()}%", fontSize = 12.sp, color = Navy)
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .border(BorderStroke(2.dp, Navy))
                .padding(14.dp)
        ) {
            ActionButton("Run Simulation", Icons.Filled.PlayArrow, Green, Modifier.fillMaxWidth()) { vm.runSimulation() }
        }
    }
}

// ---------- 6. Results ----------

@Composable
fun ResultsScreen(vm: AppVM) {
    val ctx = LocalContext.current
    val yaw = remember { mutableStateOf(38f) }
    val pitch = remember { mutableStateOf(42f) }
    val zoom = remember { mutableStateOf(1.18f) }
    val panX = remember { mutableStateOf(0f) }
    val panY = remember { mutableStateOf(0f) }
    var mode3d by remember { mutableStateOf(true) }
    var showInfoSheet by remember { mutableStateOf(false) }

    val o = vm.outcome
    if (o == null) {
        Column(Modifier.fillMaxSize()) {
            Header("Simulation Results", onBack = { vm.back() })
            Text("No results yet.", Modifier.padding(24.dp))
        }
        return
    }
    if (showInfoSheet) {
        SurroundingInfoSheet(o.areaAnalysis, vm.proposed.size) { showInfoSheet = false }
    }

    Column(Modifier.fillMaxSize()) {
        Header("Simulation Results", onBack = { vm.back() }, trailing = {
            TextButton(onClick = { showInfoSheet = true }) {
                Text("Area Info", color = Cyan, fontWeight = FontWeight.Bold)
            }
        })
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (mode3d) {
                City3D(
                    Modifier.fillMaxSize(), yaw, pitch, zoom, panX, panY,
                    vm.selection, vm.proposed, null, o, vm.params.type, vm.layers
                )
            } else {
                CityMap2D(
                    Modifier.fillMaxSize(), Tool.PanZoom, vm.selection, vm.proposed, o, vm.params.type, null, false
                ) {}
            }

            // Instant Scenario Switcher tabs at top-left so user can flip between Flood, Traffic, and Environment live!
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .background(Navy)
                    .border(1.5.dp, Cyan)
            ) {
                for (st in SimType.values()) {
                    val active = vm.params.type == st
                    Text(
                        st.label,
                        color = if (active) Navy else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .background(if (active) Cyan else Navy)
                            .clickable {
                                vm.params = vm.params.copy(type = st)
                                vm.runSimulation()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Risk & Proposed legend
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .background(Color.White.copy(alpha = 0.92f))
                    .border(1.5.dp, Navy)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                for ((c, n) in listOf(
                    Pair(Color(0xFF00E5FF), "Proposed (${vm.proposed.size})"),
                    Pair(Red, "High (${o.high})"),
                    Pair(Orange, "Medium (${o.medium})"),
                    Pair(Green, "Low (${o.low})")
                )) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).background(c).border(1.dp, Navy))
                        Spacer(Modifier.width(5.dp))
                        Text(n, fontSize = 11.sp, color = Navy, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Row(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
                    .border(2.dp, Navy)
            ) {
                for ((label, is3d) in listOf(Pair("Map", false), Pair("3D", true))) {
                    val active = mode3d == is3d
                    Text(
                        label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                        color = if (active) Color.White else Navy, textAlign = TextAlign.Center,
                        modifier = Modifier
                            .width(52.dp)
                            .background(if (active) Blue else Color.White)
                            .clickable { mode3d = is3d }
                            .padding(vertical = 8.dp)
                    )
                }
            }
            Column(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmallSquareButton(Icons.Filled.Add, "Zoom in") { zoom.value = (zoom.value * 1.25f).coerceAtMost(3.4f) }
                SmallSquareButton(Icons.Filled.Remove, "Zoom out") { zoom.value = (zoom.value / 1.25f).coerceAtLeast(0.55f) }
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .border(BorderStroke(2.dp, Navy))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${vm.params.type.label} Summary · ${o.areaAnalysis.districtName}",
                    fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Navy, modifier = Modifier.weight(1f)
                )
                Text("${vm.proposed.size} New Bldg", fontSize = 12.sp, color = Blue, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                o.tiles.forEachIndexed { i, t ->
                    StatTile(tileIcon(i, vm.params.type), t.label, t.value, Modifier.weight(1f))
                }
            }
            Text(
                o.areaAnalysis.summaryNote,
                fontSize = 11.sp, color = Grey, maxLines = 2
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionButton("View Details", Icons.Filled.BarChart, Blue, Modifier.weight(1f)) { vm.go(Screen.Details) }
                ActionButton(
                    if (vm.saved) "Saved" else "Save Result",
                    if (vm.saved) Icons.Filled.Check else Icons.Filled.Save,
                    Green, Modifier.weight(1f), enabled = !vm.saved
                ) {
                    vm.saveResult()
                    Toast.makeText(ctx, "Saved to History", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

// ---------- details ----------

@Composable
fun SectionCard(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .border(2.dp, Navy)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Navy)
        content()
    }
}

@Composable
fun RiskBar(label: String, count: Int, total: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(100.dp), fontSize = 13.sp, color = Navy)
        Box(
            Modifier
                .weight(1f)
                .height(16.dp)
                .background(Light)
        ) {
            val frac = if (total == 0) 0f else count.toFloat() / total
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(frac.coerceIn(0f, 1f))
                    .background(color)
            )
        }
        Text("$count", Modifier.width(40.dp), textAlign = TextAlign.End, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Navy)
    }
}

@Composable
fun DetailsScreen(vm: AppVM) {
    val ctx = LocalContext.current
    val o = vm.outcome
    val b = vm.baseline
    Column(Modifier.fillMaxSize()) {
        Header("Result Details & Surroundings", onBack = { vm.back() })
        if (o == null || b == null) {
            Text("No results yet.", Modifier.padding(24.dp))
            return
        }
        val area = o.areaAnalysis
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionCard("Scenario & District Profile") {
                Text(vm.title(), color = Navy, fontWeight = FontWeight.Bold)
                Text(area.tagline, color = Grey, fontSize = 12.sp)
                Text("Soil: ${area.soilType} · Elevation: ${String.format("%.1fm", area.avgElevationM)} · Drainage: ${area.drainageMmHr} mm/hr", color = Navy, fontSize = 13.sp)
                Text("Selected cells: ${area.cellCount} · Existing buildings: ${area.existingBuildings} · Proposed: ${vm.proposed.size}", color = Grey, fontSize = 12.sp)
            }
            SectionCard("Surrounding Environment: Before vs After") {
                Row {
                    Text("Metric", Modifier.weight(1.4f), fontSize = 12.sp, color = Grey, fontWeight = FontWeight.Bold)
                    Text("Before", Modifier.weight(1f), fontSize = 12.sp, color = Grey, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                    Text("After", Modifier.weight(1f), fontSize = 12.sp, color = Blue, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                }
                val rows = listOf(
                    Triple("Peak Traffic", "${area.baseTrafficVehHr} veh/h", "${area.projectedTrafficVehHr} veh/h"),
                    Triple("Corridor Speed", "${area.baseSpeedKmh} km/h", "${area.projectedSpeedKmh} km/h"),
                    Triple("Air Quality (AQI)", "${area.baseAqi}", "${area.projectedAqi}"),
                    Triple("Local Temp", String.format("%.1f °C", area.baseTempC), String.format("%.1f °C", area.projectedTempC)),
                    Triple("Tree Canopy", "${area.baseCanopyPct.toInt()}%", "${area.projectedCanopyPct.toInt()}%"),
                    Triple("Surface Runoff", "${area.baseRunoffIndex}%", "${area.projectedRunoffIndex}%")
                )
                for ((m, bef, aft) in rows) {
                    Row {
                        Text(m, Modifier.weight(1.4f), fontSize = 13.sp, color = Navy)
                        Text(bef, Modifier.weight(1f), fontSize = 13.sp, color = Navy, textAlign = TextAlign.End)
                        Text(aft, Modifier.weight(1f), fontSize = 13.sp, color = Blue, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                    }
                }
            }
            SectionCard("Building Risk Breakdown") {
                val total = maxOf(1, o.high + o.medium + o.low)
                RiskBar("High Risk", o.high, total, Red)
                RiskBar("Medium Risk", o.medium, total, Orange)
                RiskBar("Low Risk", o.low, total, Green)
            }
            SectionCard("Simulation KPIs: Baseline vs Proposed") {
                Row {
                    Text("", Modifier.weight(1.4f))
                    Text("Without", Modifier.weight(1f), fontSize = 12.sp, color = Grey, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                    Text("With Proposed", Modifier.weight(1f), fontSize = 12.sp, color = Grey, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                }
                o.tiles.forEachIndexed { i, t ->
                    Row {
                        Text(t.label, Modifier.weight(1.4f), fontSize = 13.sp, color = Navy)
                        Text(b.tiles[i].value, Modifier.weight(1f), fontSize = 13.sp, color = Navy, textAlign = TextAlign.End)
                        Text(t.value, Modifier.weight(1f), fontSize = 13.sp, color = Blue, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                    }
                }
            }
            SectionCard("Proposed Buildings Placed") {
                if (vm.proposed.isEmpty()) {
                    Text("None added.", color = Grey, fontSize = 13.sp)
                } else {
                    for (p in vm.proposed) {
                        Text(
                            "• ${p.type.label} (${p.floors} floors) at grid (${p.gx}, ${p.gz}) — Risk: ${(o.risks[p.id] ?: Risk.Low).name}",
                            fontSize = 13.sp, color = Navy
                        )
                    }
                }
            }
            SectionCard("Planning Recommendation") {
                Text(vm.recommendation(), fontSize = 14.sp, color = Navy)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .border(BorderStroke(2.dp, Navy))
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ActionButton("Share Report", Icons.Filled.Share, Blue, Modifier.weight(1f)) {
                val txt = buildString {
                    append("UrbanTwin Simulation Report\n").append(vm.title()).append('\n')
                    o.tiles.forEach { append(it.label).append(": ").append(it.value).append('\n') }
                    append("High/Medium/Low risk buildings: ${o.high}/${o.medium}/${o.low}\n")
                    append(vm.recommendation())
                }
                val i = Intent(Intent.ACTION_SEND)
                i.type = "text/plain"
                i.putExtra(Intent.EXTRA_TEXT, txt)
                ctx.startActivity(Intent.createChooser(i, "Share report"))
            }
            ActionButton(
                if (vm.saved) "Saved" else "Save Result",
                if (vm.saved) Icons.Filled.Check else Icons.Filled.Save,
                Green, Modifier.weight(1f), enabled = !vm.saved
            ) { vm.saveResult() }
        }
    }
}

// ---------- history ----------

@Composable
fun HistoryScreen(vm: AppVM) {
    var open by remember { mutableStateOf<HistoryItem?>(null) }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    open?.let { h ->
        AlertDialog(
            onDismissRequest = { open = null },
            confirmButton = { TextButton(onClick = { open = null }) { Text("Close") } },
            title = { Text(h.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(fmt.format(Date(h.time)), color = Grey, fontSize = 12.sp)
                    h.tiles.forEach { Text("${it.label}: ${it.value}", fontWeight = FontWeight.SemiBold) }
                    Text("Risk H/M/L: ${h.high}/${h.medium}/${h.low}")
                    Text("Proposed buildings: ${h.proposedCount}")
                    Text(h.note, fontSize = 13.sp, color = Grey)
                }
            }
        )
    }
    Column(Modifier.fillMaxSize()) {
        Header("History", onBack = { vm.back() }, trailing = {
            if (vm.history.isNotEmpty()) {
                IconButton(onClick = { vm.clearHistory() }) {
                    Icon(Icons.Filled.DeleteSweep, "Clear all", tint = Color.White)
                }
            }
        })
        if (vm.history.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No saved simulations yet.\nRun a simulation and tap Save Result.", color = Grey, textAlign = TextAlign.Center)
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                for (h in vm.history) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .border(2.dp, Navy)
                            .clickable { open = h },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(72.dp)
                                .background(
                                    when (h.type) {
                                        SimType.Flood -> Blue
                                        SimType.Traffic -> Orange
                                        SimType.Environment -> Green
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                when (h.type) {
                                    SimType.Flood -> Icons.Filled.WaterDrop
                                    SimType.Traffic -> Icons.Filled.Traffic
                                    SimType.Environment -> Icons.Filled.Park
                                }, null, tint = Color.White, modifier = Modifier.size(34.dp)
                            )
                        }
                        Column(
                            Modifier
                                .weight(1f)
                                .padding(10.dp)
                        ) {
                            Text(h.title, fontWeight = FontWeight.Bold, color = Navy, fontSize = 15.sp)
                            Text(fmt.format(Date(h.time)), color = Grey, fontSize = 12.sp)
                            Text(h.tiles.joinToString("  ·  ") { it.value }, color = Navy, fontSize = 12.sp)
                        }
                        IconButton(onClick = { vm.deleteHistory(h.id) }) {
                            Icon(Icons.Filled.Delete, "Delete", tint = Grey)
                        }
                    }
                }
            }
        }
    }
}
