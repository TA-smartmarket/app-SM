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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.smartmarket.app.data.Product

@Composable
internal fun ProductDetail(product: Product, vm: MarketViewModel, onBack: () -> Unit, onNavigate: () -> Unit) {
    val planned by vm.planned.collectAsStateWithLifecycle()
    val inList = planned.firstOrNull { it.productId == product.id }?.quantity ?: 0
    Column(
        Modifier.fillMaxSize().background(light).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TextButton(onClick = onBack) {
            Icon(Icons.Outlined.ArrowBack, contentDescription = null)
            Text(" Kembali")
        }
        Surface(color = paleGreen, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().height(238.dp), contentAlignment = Alignment.Center) {
                AsyncImage(model = productImage(product), contentDescription = product.name,
                    modifier = Modifier.size(184.dp), contentScale = ContentScale.Fit)
            }
        }
        Surface(color = paleGreen, shape = RoundedCornerShape(50)) {
            Text(product.category, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium, color = darkGreen)
        }
        Text(product.name, style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold, color = ink)
        Text(idr(product.priceIdr), style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold, color = darkGreen)
        Surface(color = Color.White, shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0xFFE3EAE5))) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailLine("Lokasi", vm.seed.nodes[product.nodeId]?.name ?: "Tidak tersedia")
                DetailLine("Stok demo", "${product.stock} item")
                DetailLine("Berat", "${product.weightG} g")
                DetailLine("Dalam daftar", "$inList item")
            }
        }
        Text(product.description, style = MaterialTheme.typography.bodyMedium, color = muted)
        Button(onClick = onNavigate, enabled = vm.seed.validMapping(product),
            modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
            Text("Antar ke produk")
        }
        OutlinedButton(onClick = { vm.changePlanned(product.id, 1) },
            modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
            Text("+ Tambah ke daftar")
        }
        Text("Produk dan stok adalah data demo. Daftar belanja terpisah dari keranjang.",
            style = MaterialTheme.typography.bodySmall, color = muted)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = muted, style = MaterialTheme.typography.bodyMedium)
        Text(value, color = ink, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
