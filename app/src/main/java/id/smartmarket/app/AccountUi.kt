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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.smartmarket.app.data.GatewayClient
import id.smartmarket.app.data.Receipt

@Composable
internal fun AccountPage(vm: MarketViewModel, paired: Boolean, receipts: List<Receipt>) {
    val connecting by vm.connecting.collectAsStateWithLifecycle()
    val mode by vm.mode.collectAsStateWithLifecycle()
    val gatewayUrl by vm.gatewayUrl.collectAsStateWithLifecycle()
    val connectionMessage by vm.connectionMessage.collectAsStateWithLifecycle()
    val budget by vm.budget.collectAsStateWithLifecycle()
    var urlText by remember(gatewayUrl) { mutableStateOf(gatewayUrl) }
    val validUrl = remember(urlText) { GatewayClient.validUrl(urlText) }
    var budgetText by remember(budget) { mutableStateOf(budget.takeIf { it > 0 }?.toString() ?: "") }

    LazyColumn(
        Modifier.fillMaxSize().background(light).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "settings") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Akun tamu", style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, color = ink)
                Text("Atur demo belanja dan koneksi simulator.", color = muted,
                    style = MaterialTheme.typography.bodyMedium)
                Surface(color = Color.White, shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0xFFE3EAE5))) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Troli demo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(if (paired) "Terhubung · ${if (mode == MarketMode.OFFLINE_DEMO) "Offline" else "Simulator"}"
                            else "Belum terhubung", color = if (paired) darkGreen else muted)
                        Text(if (mode == MarketMode.OFFLINE_DEMO) "TROLLEY_DEMO_01" else "TROLLEY_SIM_01",
                            style = MaterialTheme.typography.bodySmall, color = muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = mode == MarketMode.OFFLINE_DEMO,
                                onClick = { vm.setMode(MarketMode.OFFLINE_DEMO) }, label = { Text("Offline") })
                            FilterChip(selected = mode == MarketMode.INTEGRATED_SIMULATION,
                                onClick = { vm.setMode(MarketMode.INTEGRATED_SIMULATION) }, label = { Text("Simulator") })
                        }
                        if (mode == MarketMode.INTEGRATED_SIMULATION) {
                            OutlinedTextField(value = urlText, onValueChange = { urlText = it },
                                enabled = !paired && !connecting, isError = !validUrl,
                                label = { Text("URL gateway") }, modifier = Modifier.fillMaxWidth(),
                                singleLine = true, shape = RoundedCornerShape(12.dp))
                            TextButton(onClick = { vm.setGatewayUrl(urlText) }) { Text("Simpan URL") }
                            Text("Emulator: http://10.0.2.2:8765. Ponsel: alamat HTTPS gateway.",
                                style = MaterialTheme.typography.bodySmall, color = muted)
                        }
                        Button(onClick = {
                            if (paired) vm.unpair() else {
                                if (mode == MarketMode.INTEGRATED_SIMULATION) vm.setGatewayUrl(urlText)
                                vm.pair()
                            }
                        },
                            enabled = !connecting && (paired || mode == MarketMode.OFFLINE_DEMO || validUrl),
                            modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp)) {
                            Text(if (connecting) "Menghubungkan..." else if (paired) "Putuskan troli" else "Hubungkan troli")
                        }
                        if (connectionMessage.isNotBlank()) Text(connectionMessage,
                            style = MaterialTheme.typography.bodySmall, color = darkGreen)
                    }
                }
                Surface(color = Color.White, shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0xFFE3EAE5))) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Anggaran belanja", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(value = budgetText,
                            onValueChange = { budgetText = it.filter(Char::isDigit) },
                            label = { Text("Anggaran (Rp)") }, modifier = Modifier.fillMaxWidth(),
                            singleLine = true, shape = RoundedCornerShape(12.dp))
                        TextButton(onClick = { budgetText.toLongOrNull()?.let(vm::setBudget) }) {
                            Text("Simpan anggaran")
                        }
                    }
                }
            }
        }
        item(key = "history-title") {
            Text("Riwayat TEST PAYMENT", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
        }
        if (receipts.isEmpty()) item(key = "empty-history") { Text("Belum ada transaksi demo.", color = muted) }
        items(receipts, key = { "receipt-${it.id}" }) { receipt ->
            Text("${receipt.status} | ${idr(receipt.amountIdr)} | ${receipt.id.take(8)}",
                style = MaterialTheme.typography.bodySmall)
        }
        item(key = "notice") {
            Text("Perangkat nyata dan pembayaran asli belum diaktifkan.",
            style = MaterialTheme.typography.bodySmall, color = muted)
            Spacer(Modifier.height(8.dp))
        }
    }
}
