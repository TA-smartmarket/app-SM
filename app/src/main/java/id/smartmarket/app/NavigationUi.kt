package id.smartmarket.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.smartmarket.app.data.Product

@Composable
internal fun NavigationPage(vm: MarketViewModel, trip: TripUi, planned: List<Pair<Product, Int>>) {
    val mode by vm.mode.collectAsStateWithLifecycle()
    val paired by vm.paired.collectAsStateWithLifecycle()
    val plannedTotal = remember(planned) { vm.plannedTotal() }
    val stateLabel = when (trip.state) {
        TripState.IDLE -> "Siap menyusun rute"
        TripState.PREVIEW -> "Rute siap"
        TripState.NAVIGATING -> "Menuju tujuan"
        TripState.PAUSED -> "Perjalanan dijeda"
        TripState.WAITING_FOR_USER -> "Tiba di tujuan"
        TripState.COMPLETED -> "Perjalanan selesai"
        TripState.EMERGENCY_STOP -> "Berhenti darurat"
        TripState.CONNECTION_LOST -> "Koneksi terputus"
        TripState.ERROR -> "Rute bermasalah"
    }
    Column(
        Modifier.fillMaxSize().background(light).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Navigasi dalam toko", style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold, color = ink)
        Text(if (mode == MarketMode.OFFLINE_DEMO) "OFFLINE DEMO · tidak menggerakkan troli fisik"
            else "SIMULATOR · tidak menggerakkan troli fisik", color = darkGreen,
            style = MaterialTheme.typography.labelMedium)

        Surface(color = Color.White, shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0xFFE3EAE5))) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Map, contentDescription = null, tint = darkGreen)
                    Spacer(Modifier.width(8.dp))
                    Text("Peta toko", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("9 × 6 m", style = MaterialTheme.typography.labelMedium, color = muted)
                }
                Spacer(Modifier.height(10.dp))
                MarketMap(vm.seed.nodes, vm.seed.racks, trip,
                    vm.seed.map.getDouble("origin_x_m").toFloat(), vm.seed.map.getDouble("origin_y_m").toFloat(),
                    vm.seed.map.getDouble("width_m").toFloat(), vm.seed.map.getDouble("height_m").toFloat(),
                    Modifier.fillMaxWidth().height(250.dp))
                Text("Biru: troli  ·  Oranye: tujuan dan rute  ·  Merah: kasir",
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.labelSmall, color = muted)
            }
        }

        Surface(color = if (trip.state == TripState.EMERGENCY_STOP || trip.state == TripState.ERROR)
            Color(0xFFFFECE9) else paleGreen, shape = RoundedCornerShape(16.dp)) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.Top) {
                Icon(if (trip.state == TripState.EMERGENCY_STOP || trip.state == TripState.ERROR)
                    Icons.Outlined.WarningAmber else Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = if (trip.state == TripState.EMERGENCY_STOP || trip.state == TripState.ERROR)
                        Color(0xFFB3261E) else darkGreen)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(stateLabel, fontWeight = FontWeight.Bold, color = ink)
                    Text(trip.message.ifBlank {
                        if (paired) "Pilih tujuan dari daftar belanja lalu buat rute."
                        else "Hubungkan troli demo di Beranda atau Akun."
                    }, style = MaterialTheme.typography.bodySmall, color = muted)
                    trip.route?.let { Text("Jarak rute: %.1f m".format(it.distanceM),
                        style = MaterialTheme.typography.bodySmall, color = darkGreen) }
                }
            }
        }

        if (trip.stops.isNotEmpty()) {
            Surface(color = Color.White, shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFFE3EAE5))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Daftar stop (${trip.stops.size})", style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold)
                    trip.stops.forEachIndexed { index, node ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = if (index == trip.activeIndex) green else paleGreen,
                                shape = RoundedCornerShape(50)) {
                                Text("${index + 1}", modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    color = if (index == trip.activeIndex) Color.White else darkGreen,
                                    style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(vm.seed.nodes[node]?.name ?: "Node $node", modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                            if (trip.state == TripState.PREVIEW) {
                                TextButton(onClick = { vm.reorderStop(index, -1) }, enabled = index > 0) { Text("↑") }
                                TextButton(onClick = { vm.reorderStop(index, 1) }, enabled = index < trip.stops.lastIndex) { Text("↓") }
                            }
                        }
                    }
                    LinearProgressIndicator(progress = { trip.progress }, modifier = Modifier.fillMaxWidth(),
                        color = green, trackColor = paleGreen)
                }
            }
        }

        when (trip.state) {
            TripState.PREVIEW -> PrimaryAction("Mulai perjalanan", vm::start)
            TripState.WAITING_FOR_USER -> PrimaryAction("Lanjut ke tujuan berikutnya", vm::next)
            TripState.COMPLETED -> PrimaryAction("Antar ke kasir", vm::previewCheckout)
            else -> PrimaryAction("Buat rute dari daftar", vm::previewPlanned,
                enabled = paired && trip.state != TripState.NAVIGATING && trip.state != TripState.EMERGENCY_STOP)
        }
        if (trip.state == TripState.WAITING_FOR_USER) {
            val node = trip.stops.getOrNull(trip.activeIndex)
            planned.filter { it.first.nodeId == node }.forEach { (product, quantity) ->
                Surface(color = Color.White, shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${product.name} · rencana $quantity", modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { vm.changeBasket(product.id, 1) }) { Text("+ Keranjang") }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (trip.state == TripState.NAVIGATING) {
                OutlinedButton(onClick = vm::pause, modifier = Modifier.weight(1f)) { Text("Jeda") }
            } else if (trip.state == TripState.PAUSED) {
                OutlinedButton(onClick = vm::resume, modifier = Modifier.weight(1f)) { Text("Lanjutkan") }
            } else if (trip.state == TripState.WAITING_FOR_USER && trip.activeIndex + 1 < trip.stops.size) {
                OutlinedButton(onClick = vm::skipNextStop, modifier = Modifier.weight(1f)) { Text("Lewati stop") }
            } else {
                OutlinedButton(onClick = vm::cancel, modifier = Modifier.weight(1f)) { Text("Batalkan") }
            }
            OutlinedButton(onClick = vm::estop, modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, Color(0xFFB3261E)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFB3261E))) {
                Icon(Icons.Outlined.WarningAmber, contentDescription = null, modifier = Modifier.width(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("E-stop")
            }
        }
        if (trip.state == TripState.EMERGENCY_STOP && mode == MarketMode.OFFLINE_DEMO) {
            TextButton(onClick = vm::resetDemoEstop) { Text("Reset E-stop demo") }
        }

        HorizontalDivider()
        Text("Daftar belanja · ${idr(plannedTotal)}", style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold)
        if (planned.isEmpty()) {
            Text("Tambahkan produk dari Beranda untuk menyusun rute.", color = muted,
                style = MaterialTheme.typography.bodyMedium)
        }
        planned.forEach { (product, quantity) ->
            Surface(color = Color.White, shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(product.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Rak ${product.nodeId} · $quantity × ${idr(product.priceIdr)}",
                            style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                    TextButton(onClick = { vm.changePlanned(product.id, -1) }) { Text("−") }
                    TextButton(onClick = { vm.changePlanned(product.id, 1) }) { Text("+") }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PrimaryAction(label: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp)) {
        Text(label)
    }
}
