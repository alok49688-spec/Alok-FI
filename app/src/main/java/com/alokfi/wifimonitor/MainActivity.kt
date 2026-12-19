package com.alokfi.wifimonitor

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val AppBg = Color(0xFF07110F)
private val Panel = Color(0xFF10211C)
private val Mint = Color(0xFF63E6BE)
private val Amber = Color(0xFFFFC857)
private val Red = Color(0xFFFF6B6B)
private val Muted = Color(0xFF91A69D)
private data class ScanPoint(val dbm: Int, val time: String, val label: String)

class MainActivity : ComponentActivity() {
    private lateinit var wifi: WifiManager
    private var callback: ((Int) -> Unit)? = null
    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) { refresh() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val filter = IntentFilter().apply {
            addAction(WifiManager.RSSI_CHANGED_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(receiver, filter)

        setContent {
            var rssi by remember { mutableIntStateOf(-100) }
            var ssid by remember { mutableStateOf("Checking Wi-Fi…") }
            var label by remember { mutableStateOf("") }
            var scans by remember { mutableStateOf(emptyList<ScanPoint>()) }
            var granted by remember { mutableStateOf(hasPermissions()) }
            callback = { value -> rssi = value; ssid = currentSsid(); granted = hasPermissions() }
            LaunchedEffect(Unit) {
                if (!hasPermissions()) askPermissions() else refresh()
                while (true) { refresh(); delay(2500) }
            }
            Dashboard(rssi, ssid, label, scans, granted, { label = it }, {
                val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                scans = (scans + ScanPoint(rssi, time, label.ifBlank { "Manual scan" })).takeLast(60)
                label = ""
            }, { scans = emptyList() }, { askPermissions() })
        }
    }

    private fun hasPermissions(): Boolean {
        val location = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val nearby = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(this, Manifest.permission.NEARBY_WIFI_DEVICES) == PackageManager.PERMISSION_GRANTED
        return location && nearby
    }
    private fun askPermissions() {
        val list = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) list.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        permissionRequest.launch(list.toTypedArray())
    }
    @Suppress("DEPRECATION")
    private fun currentSsid(): String {
        if (!hasPermissions()) return "Permission required"
        val value = wifi.connectionInfo?.ssid ?: return "Not connected"
        return value.removeSurrounding("\"").takeUnless { it.isBlank() || it == "<unknown ssid>" } ?: "Not connected"
    }
    @Suppress("DEPRECATION")
    private fun refresh() {
        if (!::wifi.isInitialized) return
        callback?.invoke((wifi.connectionInfo?.rssi ?: -100).coerceIn(-100, -20))
    }
    override fun onDestroy() { runCatching { unregisterReceiver(receiver) }; super.onDestroy() }
}

@Composable
private fun Dashboard(
    rssi: Int, ssid: String, label: String, scans: List<ScanPoint>, granted: Boolean,
    onLabel: (String) -> Unit, onScan: () -> Unit, onClear: () -> Unit, onGrant: () -> Unit
) {
    val connected = rssi > -100
    val quality = when {
        !connected -> "NO SIGNAL"
        rssi >= -55 -> "EXCELLENT"
        rssi >= -67 -> "GOOD"
        rssi >= -75 -> "FAIR"
        else -> "WEAK"
    }
    val accent = when (quality) { "EXCELLENT", "GOOD" -> Mint; "FAIR" -> Amber; else -> Red }
    val progress by animateFloatAsState(if (connected) ((rssi + 100f) / 80f).coerceIn(0f, 1f) else 0f, label = "signal")
    MaterialTheme(colorScheme = darkColorScheme(background = AppBg, surface = Panel, primary = Mint, onBackground = Color.White, onSurface = Color.White)) {
        Surface(Modifier.fillMaxSize(), color = AppBg) {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), contentPadding = PaddingValues(top = 25.dp, bottom = 35.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {
                    Text("ALOK-FI", color = Mint, fontSize = 12.sp, letterSpacing = 3.sp)
                    Text("Wi-Fi intelligence", color = Color.White, fontSize = 26.sp)
                    Text("Your network. Under the microscope.", color = Muted, fontSize = 12.sp)
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("LIVE SIGNAL STRENGTH", color = Muted, fontSize = 11.sp, letterSpacing = 1.5.sp)
                            Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
                                Canvas(Modifier.fillMaxSize()) {
                                    drawArc(Color(0xFF263C34), 135f, 270f, false, style = androidx.compose.ui.graphics.drawscope.Stroke(13.dp.toPx(), cap = StrokeCap.Round))
                                    drawArc(accent, 135f, 270f * progress, false, style = androidx.compose.ui.graphics.drawscope.Stroke(13.dp.toPx(), cap = StrokeCap.Round))
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(if (connected) rssi.toString() else "--", color = Color.White, fontSize = 42.sp)
                                    Text("dBm", color = Muted, fontSize = 13.sp)
                                    Text(quality, color = accent, fontSize = 12.sp)
                                }
                            }
                            Text(ssid, color = Color.White)
                            Text("Refreshes approximately every 2.5 seconds", color = Muted, fontSize = 10.sp)
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Metric("SIGNAL", if (connected) rssi.toString() + " dBm" else "—", Modifier.weight(1f))
                        Metric("QUALITY", quality, Modifier.weight(1f))
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("MANUAL LOCATION SCAN", color = Color.White)
                            OutlinedTextField(value = label, onValueChange = onLabel, modifier = Modifier.fillMaxWidth(), label = { Text("Location (e.g. Bedroom)") }, singleLine = true)
                            Button(onClick = onScan, enabled = connected, modifier = Modifier.fillMaxWidth()) { Text("＋ Record signal at this location") }
                            Text("Record a reading at each room or spot to compare coverage.", color = Muted, fontSize = 11.sp)
                        }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("SIGNAL TREND", color = Color.White)
                            Spacer(Modifier.height(12.dp))
                            Graph(scans.map { it.dbm })
                            if (scans.isEmpty()) Text("Record manual scans to start your trend graph.", color = Muted, fontSize = 11.sp)
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("SAVED SCAN POINTS", color = Color.White, modifier = Modifier.weight(1f))
                        TextButton(onClick = onClear, enabled = scans.isNotEmpty()) { Text("Clear") }
                    }
                }
                if (scans.isEmpty()) item { Text("No readings saved in this session.", color = Muted, fontSize = 12.sp) }
                items(scans.reversed()) { scan ->
                    Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        val dot = if (scan.dbm >= -67) Mint else if (scan.dbm >= -75) Amber else Red
                        Box(Modifier.size(9.dp).background(dot, CircleShape))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(scan.label, color = Color.White)
                            Text(scan.time, color = Muted, fontSize = 11.sp)
                        }
                        Text(scan.dbm.toString() + " dBm", color = Color.White)
                    }
                }
                if (!granted) item { Button(onClick = onGrant, modifier = Modifier.fillMaxWidth()) { Text("Grant Wi-Fi permissions") } }
                item { Text("MVP 0.1 • Speed test, floor-plan heatmap and persistent history are next.", color = Muted, fontSize = 10.sp) }
            }
        }
    }
}

@Composable
private fun Metric(title: String, value: String, modifier: Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(17.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
            Text(value, color = Mint, fontSize = 17.sp)
        }
    }
}

@Composable
private fun Graph(values: List<Int>) {
    Canvas(Modifier.fillMaxWidth().height(92.dp)) {
        if (values.size < 2) return@Canvas
        val points = values.mapIndexed { index, value ->
            Offset(index.toFloat() / (values.size - 1) * size.width, size.height - ((value + 100f) / 80f).coerceIn(0f, 1f) * size.height)
        }
        for (i in 0 until points.lastIndex) drawLine(Mint, points[i], points[i + 1], strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        points.forEach { drawCircle(Mint, radius = 3.dp.toPx(), center = it) }
    }
}
