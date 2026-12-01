package id.smartmarket.app

import androidx.compose.foundation.BorderStroke
import coil.compose.AsyncImage
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import id.smartmarket.app.data.DemoPaymentOutcome
import id.smartmarket.app.data.Money
import id.smartmarket.app.data.Product

@Composable
internal fun BasketPage(vm: MarketViewModel, lines: List<Pair<Product, Int>>, budget: Long) {
    val planned by vm.planned.collectAsStateWithLifecycle()
    var showCheckout by remember { mutableStateOf(false) }
    val total = vm.basketTotal()
    Column(
        Modifier.fillMaxSize().background(light).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Keranjang demo", style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold, color = ink)
        Text("Barang masuk keranjang saat Anda menambahkannya.",
            style = MaterialTheme.typography.bodyMedium, color = muted)
        if (lines.isEmpty()) {
            Surface(color = Color.White, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.ShoppingCart, contentDescription = null, tint = green,
                        modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Keranjang masih kosong", fontWeight = FontWeight.SemiBold)
                    Text("Tambah barang dari daftar belanja di bawah.", color = muted,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            lines.forEach { (product, quantity) ->
                Surface(color = Color.White, shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFFE3EAE5))) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(78.dp).background(paleGreen, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center) {
                            AsyncImage(model = productImage(product), contentDescription = null,
                                modifier = Modifier.size(65.dp), contentScale = ContentScale.Fit)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(product.name, style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(idr(product.priceIdr), color = muted, style = MaterialTheme.typography.bodySmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = paleGreen, shape = RoundedCornerShape(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { vm.changeBasket(product.id, -1) }, modifier = Modifier.size(38.dp)) {
                                            Text("−", color = darkGreen, fontWeight = FontWeight.Bold)
                                        }
                                        Text("$quantity", color = ink, style = MaterialTheme.typography.bodyMedium)
                                        IconButton(onClick = { vm.changeBasket(product.id, 1) }, modifier = Modifier.size(38.dp),
                                            enabled = quantity < product.stock) {
                                            Text("+", color = darkGreen, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            Text(idr(Money.sum(listOf(product.priceIdr to quantity))), color = darkGreen,
                                fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        Surface(color = Color.White, shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, Color(0xFFE3EAE5))) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryRow("Subtotal (${lines.sumOf { it.second }} item)", idr(total))
                SummaryRow("Diskon", idr(0))
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(idr(total), color = darkGreen, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium)
                }
                if (budget > 0) {
                    Text(if (total > budget) "Melebihi anggaran ${idr(budget)}"
                        else "Sisa anggaran ${idr(budget - total)}",
                        color = if (total > budget) MaterialTheme.colorScheme.error else darkGreen,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Surface(color = Color(0xFFFFF3DE), shape = RoundedCornerShape(12.dp)) {
            Text("TEST PAYMENT · tidak memproses pembayaran asli",
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                color = Color(0xFF8B5500), style = MaterialTheme.typography.labelMedium)
        }
        Button(onClick = { showCheckout = true }, enabled = lines.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
            Text("Checkout demo")
        }
        HorizontalDivider()
        Text("Tambah dari daftar belanja", style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold)
        if (planned.isEmpty()) Text("Daftar belanja masih kosong.", color = muted)
        planned.forEach { item ->
            vm.product(item.productId)?.let { product ->
                TextButton(onClick = { vm.changeBasket(product.id, 1) }) { Text("+ ${product.name}") }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    if (showCheckout) {
        Dialog(onDismissRequest = { showCheckout = false }) {
            Surface(color = Color.White, shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("TEST PAYMENT", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold, color = ink)
                    Text("Total ${idr(total)}. Pembayaran ini hanya simulasi.",
                        style = MaterialTheme.typography.bodyMedium, color = muted)
                    Button(onClick = { vm.payDemo(DemoPaymentOutcome.SUCCESS); showCheckout = false },
                        modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Simulasi berhasil") }
                    OutlinedButton(onClick = { vm.payDemo(DemoPaymentOutcome.FAILURE); showCheckout = false },
                        modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Simulasi gagal") }
                    TextButton(onClick = { vm.payDemo(DemoPaymentOutcome.CANCELLED); showCheckout = false },
                        modifier = Modifier.fillMaxWidth()) { Text("Batal") }
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = muted, style = MaterialTheme.typography.bodyMedium)
        Text(value, color = ink, style = MaterialTheme.typography.bodyMedium)
    }
}
