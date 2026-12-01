package id.smartmarket.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import dagger.hilt.android.AndroidEntryPoint
import id.smartmarket.app.data.Node
import id.smartmarket.app.data.Product
import id.smartmarket.app.data.Rack
import java.text.NumberFormat
import java.util.Locale
import androidx.core.view.WindowCompat

internal val green = Color(0xFF008C45)
internal val darkGreen = Color(0xFF006B35)
internal val light = Color(0xFFF7F9F8)
internal val ink = Color(0xFF15251D)
internal val muted = Color(0xFF627067)
internal val paleGreen = Color(0xFFE8F5EE)
internal fun idr(value: Long) = "Rp " + NumberFormat.getIntegerInstance(Locale("id", "ID")).format(value)
internal fun illustration(category: String) = when (category) {
    "Snack" -> R.drawable.product_snack
    "Biskuit" -> R.drawable.category_biscuit
    "Makanan Instan" -> R.drawable.category_instant
    "Susu" -> R.drawable.category_milk
    "Roti" -> R.drawable.category_bread
    "Minuman" -> R.drawable.category_drink
    else -> R.drawable.category_breakfast
}
internal fun productImage(product: Product) = when (product.id) {
    "P001" -> R.drawable.product_p001
    "P002" -> R.drawable.product_p002
    "P003" -> R.drawable.product_p003
    "P004" -> R.drawable.product_p004
    "P005" -> R.drawable.product_p005
    "P006" -> R.drawable.product_p006
    else -> illustration(product.category)
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = true
        setContent { SmartMarketApp() }
    }
}

@Composable internal fun MarketMap(nodes: Map<Int, Node>, racks: List<Rack>, trip: TripUi,
    originX: Float, originY: Float, widthM: Float, heightM: Float, modifier: Modifier = Modifier) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val labelPaint = remember { android.graphics.Paint().apply { color = android.graphics.Color.BLACK; isAntiAlias = true } }
    val rackCorners = remember(racks) {
        racks.map { rack ->
            val c = kotlin.math.cos(rack.rotation); val s = kotlin.math.sin(rack.rotation)
            listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f).map { (dx, dy) ->
                val rx = dx * rack.width / 2f; val ry = dy * rack.depth / 2f
                Offset(rack.x + rx*c - ry*s, rack.y + rx*s + ry*c)
            }
        }
    }
    val route = remember(trip.route, nodes) { trip.route?.nodes?.mapNotNull(nodes::get).orEmpty() }
    val nodeLabels = remember(nodes) { nodes.mapValues { it.key.toString() } }
    val shape = remember { Path() }
    val routePath = remember { Path() }
    Box(modifier.background(Color(0xFFF5F8F6), RoundedCornerShape(12.dp)).semantics { contentDescription = "Peta toko. Status ${trip.state}. Posisi troli ${if (trip.poseValid) "valid" else "tidak valid"}. ${trip.stops.size} tujuan." }
        .onSizeChanged { canvasSize = it }.pointerInput(Unit) { detectTransformGestures { _, drag, scale, _ -> zoom = (zoom * scale).coerceIn(1f, 4f); pan += drag } }) {
        Canvas(Modifier.fillMaxSize()) {
            val unit = minOf(size.width / widthM, size.height / heightM) * zoom
            val ox = (size.width - widthM * unit) / 2f + pan.x
            val oy = (size.height - heightM * unit) / 2f + pan.y
            fun p(x: Float, y: Float) = Offset(ox + (x-originX) * unit, oy + (heightM-(y-originY)) * unit)
            drawRect(darkGreen, topLeft = p(originX, originY+heightM), size = androidx.compose.ui.geometry.Size(widthM*unit, heightM*unit), style = Stroke(2.dp.toPx()))
            rackCorners.forEach { corners ->
                shape.reset()
                corners.forEachIndexed { index, corner ->
                    val point = p(corner.x, corner.y)
                    if (index == 0) shape.moveTo(point.x, point.y) else shape.lineTo(point.x, point.y)
                }
                shape.close()
                drawPath(shape, Color(0xFFB0BEC5))
                drawPath(shape, Color(0xFF607D8B), style = Stroke(1.dp.toPx()))
            }
            if (route.size > 1) {
                routePath.reset()
                route.forEachIndexed { index, node ->
                    val point = p(node.x, node.y)
                    if (index == 0) routePath.moveTo(point.x, point.y) else routePath.lineTo(point.x, point.y)
                }
                drawPath(routePath, Color(0xFFF18A25), style = Stroke(4.dp.toPx()))
            }
            labelPaint.textSize = 11.dp.toPx()
            nodes.values.forEach { n ->
                val center = p(n.x, n.y)
                val color = when { n.id == 4 -> Color(0xFFE91E63); n.id == 12 -> Color(0xFF795548); n.id in trip.stops -> Color(0xFFFF9800); else -> darkGreen }
                drawCircle(color, radius = 5.dp.toPx(), center = center)
                if (n.id == trip.activeWaypointNode) drawCircle(Color(0xFF1565C0), radius = 10.dp.toPx(), center = center, style = Stroke(2.dp.toPx()))
                drawContext.canvas.nativeCanvas.drawText(nodeLabels.getValue(n.id), center.x + 5.dp.toPx(), center.y - 5.dp.toPx(), labelPaint)
            }
            val pose = p(trip.poseX, trip.poseY)
            drawCircle(if (trip.poseValid) Color(0xFF1565C0) else Color.Gray, radius = 9.dp.toPx(), center = pose)
            if (trip.poseValid) drawLine(Color.White, pose, Offset(pose.x + kotlin.math.cos(trip.headingRad)*15.dp.toPx(), pose.y - kotlin.math.sin(trip.headingRad)*15.dp.toPx()), 3.dp.toPx())
        }
        Row(modifier = Modifier.align(Alignment.TopEnd)) {
            TextButton(onClick = {
                if (canvasSize.width > 0 && canvasSize.height > 0) {
                    val unit = minOf(canvasSize.width / widthM, canvasSize.height / heightM) * zoom
                    pan = Offset((widthM/2f - (trip.poseX-originX))*unit, ((trip.poseY-originY)-heightM/2f)*unit)
                }
            }) { Text("Pusat") }
            TextButton(onClick = { zoom = 1f; pan = Offset.Zero }) { Text("Reset") }
        }
    }
}
