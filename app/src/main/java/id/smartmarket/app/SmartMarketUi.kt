package id.smartmarket.app

import androidx.compose.foundation.BorderStroke
import coil.compose.AsyncImage
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.viewmodel.compose.viewModel
import id.smartmarket.app.data.Product

private val appColors = lightColorScheme(
    primary = green,
    onPrimary = Color.White,
    secondary = darkGreen,
    background = light,
    surface = Color.White,
    onSurface = ink,
    surfaceVariant = paleGreen,
    outline = Color(0xFFD8E2DB)
)

private data class AppTab(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val appTabs = listOf(
    AppTab("home", "Beranda", Icons.Outlined.Home),
    AppTab("categories", "Kategori", Icons.Outlined.Category),
    AppTab("navigation", "Navigasi", Icons.Outlined.Map),
    AppTab("basket", "Keranjang", Icons.Outlined.ShoppingCart),
    AppTab("account", "Akun", Icons.Outlined.AccountCircle)
)

@Composable
fun SmartMarketApp(vm: MarketViewModel = viewModel()) {
    val ready by vm.ready.collectAsStateWithLifecycle()
    val loadError by vm.loadError.collectAsStateWithLifecycle()
    val onboarded by vm.onboarded.collectAsStateWithLifecycle()
    MaterialTheme(colorScheme = appColors) {
        if (loadError != null) {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
                Text(loadError.orEmpty())
                Button(onClick = vm::loadCatalog) { Text("Coba lagi") }
            }
        } else when (if (ready) onboarded else null) {
            null -> Box(Modifier.fillMaxSize().background(light), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            false -> WelcomePage(vm::enterGuest)
            true -> MainShell(vm)
        }
    }
}

@Composable
private fun WelcomePage(onContinue: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(light).padding(28.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Surface(color = paleGreen, shape = RoundedCornerShape(22.dp)) {
            Icon(Icons.Outlined.ShoppingCart, null, Modifier.padding(20.dp).size(52.dp), tint = green)
        }
        Spacer(Modifier.height(28.dp))
        Text("SmartMarket", style = MaterialTheme.typography.displaySmall, color = darkGreen, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Belanja lebih mudah, jelajahi toko dengan rute yang jelas.", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(14.dp))
        Text("Mulai dengan katalog dan troli demo. Perangkat nyata serta pembayaran asli belum tersedia.", color = muted)
        Spacer(Modifier.height(32.dp))
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) {
            Text("Masuk sebagai tamu")
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun MainShell(vm: MarketViewModel) {
    val navController = rememberNavController()
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route
    val planned by vm.planned.collectAsStateWithLifecycle()
    val paired by vm.paired.collectAsStateWithLifecycle()
    val mode by vm.mode.collectAsStateWithLifecycle()
    val plannedQuantities = remember(planned) { planned.associate { it.productId to it.quantity } }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("Semua") }

    Scaffold(
        containerColor = light,
        topBar = {
            TopAppBar(
                title = { Text("SmartMarket", color = darkGreen, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis) },
                actions = {
                    if (currentRoute == "navigation") EmergencyStopAction(vm)
                    ConnectionBadge(paired, mode)
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                appTabs.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label, maxLines = 1) },
                        colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                            selectedIconColor = darkGreen,
                            selectedTextColor = darkGreen,
                            indicatorColor = paleGreen
                        )
                    )
                }
            }
        }
    ) { padding ->
        NavHost(navController, startDestination = "home", modifier = Modifier.fillMaxSize().padding(padding)) {
            composable("home") {
                CatalogPage(
                    products = vm.seed.products,
                    query = query,
                    onQueryChange = { query = it },
                    category = category,
                    onCategoryChange = { category = it },
                    planned = plannedQuantities,
                    showCategories = false,
                    paired = paired,
                    onPair = { navController.navigate("account") { launchSingleTop = true } },
                    onOpen = { navController.navigate("product/${it.id}") },
                    onAdd = { vm.changePlanned(it.id, 1) }
                )
            }
            composable("categories") {
                CatalogPage(
                    products = vm.seed.products,
                    query = query,
                    onQueryChange = { query = it },
                    category = category,
                    onCategoryChange = { category = it },
                    planned = plannedQuantities,
                    showCategories = true,
                    paired = paired,
                    onPair = { navController.navigate("account") { launchSingleTop = true } },
                    onOpen = { navController.navigate("product/${it.id}") },
                    onAdd = { vm.changePlanned(it.id, 1) }
                )
            }
            composable("navigation") {
                val trip by vm.trip.collectAsStateWithLifecycle()
                NavigationPage(vm, trip, remember(planned) { planned.mapNotNull { p -> vm.product(p.productId)?.let { it to p.quantity } } })
            }
            composable("basket") {
                val basket by vm.basket.collectAsStateWithLifecycle()
                val budget by vm.budget.collectAsStateWithLifecycle()
                BasketPage(vm, basket.mapNotNull { item -> vm.product(item.productId)?.let { it to item.quantity } }, budget)
            }
            composable("account") {
                val receipts by vm.receipts.collectAsStateWithLifecycle()
                AccountPage(vm, paired, receipts)
            }
            composable("product/{id}") { entry ->
                vm.product(entry.arguments?.getString("id").orEmpty())?.let { product ->
                    ProductDetail(product, vm, onBack = { navController.popBackStack() }, onNavigate = {
                        vm.previewSingle(product.id)
                        navController.navigate("navigation") {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                    })
                }
            }
        }
    }
}

@Composable
private fun EmergencyStopAction(vm: MarketViewModel) {
    val trip = vm.trip.collectAsStateWithLifecycle()
    val showStop by remember(trip) {
        derivedStateOf {
            when (trip.value.state) {
                TripState.PREVIEW, TripState.NAVIGATING, TripState.PAUSED, TripState.WAITING_FOR_USER -> true
                else -> false
            }
        }
    }
    if (showStop) {
        IconButton(onClick = vm::estop) {
            Icon(Icons.Outlined.WarningAmber, contentDescription = "E-stop",
                tint = Color(0xFFB3261E))
        }
    }
}

@Composable
private fun ConnectionBadge(paired: Boolean, mode: MarketMode) {
    val connected = paired
    Surface(
        modifier = Modifier.padding(end = 16.dp),
        color = if (connected) paleGreen else Color(0xFFF2F4F3),
        shape = RoundedCornerShape(50),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).background(if (connected) green else muted, RoundedCornerShape(50)))
            Spacer(Modifier.width(6.dp))
            Text(if (connected) if (mode == MarketMode.OFFLINE_DEMO) "Demo" else "Simulator" else "Belum terhubung",
                style = MaterialTheme.typography.labelMedium,
                color = if (connected) darkGreen else muted,
                maxLines = 1)
        }
    }
}

@Composable
private fun CatalogPage(
    products: List<Product>, query: String, onQueryChange: (String) -> Unit,
    category: String, onCategoryChange: (String) -> Unit,
    planned: Map<String, Int>, showCategories: Boolean, paired: Boolean, onPair: () -> Unit,
    onOpen: (Product) -> Unit, onAdd: (Product) -> Unit
) {
    val categories = remember(products) { listOf("Semua") + products.map { it.category }.distinct() }
    val filtered = remember(products, query, category, showCategories) {
        products.filter {
            (it.name.contains(query, ignoreCase = true) || it.category.contains(query, ignoreCase = true)) &&
                (!showCategories || category == "Semua" || it.category == category)
        }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = onQueryChange,
                    placeholder = { Text("Cari produk") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    shape = RoundedCornerShape(16.dp)
                )
                Spacer(Modifier.height(22.dp))
                Text(if (showCategories) "Jelajahi kategori" else "Belanja mudah, jelajahi toko",
                    style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = ink)
                Text("${products.size} produk demo · harga contoh", style = MaterialTheme.typography.bodyMedium,
                    color = muted, modifier = Modifier.padding(top = 4.dp))
                if (!paired) {
                    Surface(color = paleGreen, shape = RoundedCornerShape(14.dp), modifier = Modifier.padding(top = 16.dp)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Siap menjelajah toko?", modifier = Modifier.weight(1f), color = darkGreen,
                                style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Button(onClick = onPair, contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.height(38.dp)) { Text("Hubungkan troli") }
                        }
                    }
                }
                if (showCategories) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        categories.forEach { c -> FilterChip(selected = c == category, onClick = { onCategoryChange(c) },
                            label = { Text(c) }) }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        if (filtered.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text("Produk tidak ditemukan. Coba kata kunci lain.", modifier = Modifier.padding(vertical = 24.dp), color = muted)
            }
        } else {
            items(filtered, key = { it.id }) { product ->
                ProductCard(product, planned[product.id] ?: 0, onOpen = { onOpen(product) }, onAdd = { onAdd(product) })
            }
        }
    }
}

@Composable
private fun ProductCard(product: Product, plannedQuantity: Int, onOpen: () -> Unit, onAdd: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE3EAE5)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(10.dp)) {
            Box(Modifier.fillMaxWidth().height(112.dp).background(paleGreen, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center) {
                AsyncImage(model = productImage(product), contentDescription = null,
                    modifier = Modifier.size(94.dp), contentScale = ContentScale.Fit)
            }
            Spacer(Modifier.height(10.dp))
            Text(product.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                color = ink, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
            Text(idr(product.priceIdr), style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, color = darkGreen, modifier = Modifier.padding(top = 2.dp))
            Text("Rak ${product.nodeId} · stok ${product.stock}", style = MaterialTheme.typography.labelSmall,
                color = muted, maxLines = 1)
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onAdd, modifier = Modifier.fillMaxWidth().height(40.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = paleGreen, contentColor = darkGreen)
            ) {
                Text(if (plannedQuantity > 0) "+ Daftar ($plannedQuantity)" else "+ Daftar",
                    maxLines = 1, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
