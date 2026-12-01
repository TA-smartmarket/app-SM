package id.smartmarket.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

data class Product(
    val id: String, val sku: String, val barcode: String, val name: String,
    val category: String, val description: String, val priceIdr: Long,
    val weightG: Int, val stock: Int, val nodeId: Int,
    val mapId: String = "SMART_MARKET_MAIN", val mapVersion: Int = 1
)

data class Node(val id: Int, val x: Float, val y: Float, val name: String)
data class Rack(val x: Float, val y: Float, val width: Float, val depth: Float, val rotation: Float)
data class Route(val nodes: List<Int>, val distanceM: Double)

class SeedData(context: Context) {
    private val assets = context.assets
    private fun asset(name: String) = assets.open(name).bufferedReader().use { it.readText() }
    val products: List<Product> = JSONArray(asset("products.json")).let { a ->
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Product(o.getString("id"), o.getString("sku"), o.getString("barcode"), o.getString("name"),
                o.getString("category"), o.getString("description"), o.getLong("price_idr"),
                o.getInt("weight_g"), o.getInt("stock"), o.getInt("node_id"))
        }
    }
    val productsById = products.associateBy { it.id }
    private val graph = JSONObject(asset("graph.json"))
    val nodes: Map<Int, Node> = graph.getJSONArray("nodes").let { a ->
        (0 until a.length()).associate { i ->
            val o = a.getJSONObject(i); val id = o.getInt("id")
            id to Node(id, o.getDouble("x_m").toFloat(), o.getDouble("y_m").toFloat(), o.optString("name"))
        }
    }
    val map = JSONObject(asset("map.json"))
    val racks: List<Rack> = JSONObject(asset("scene.json")).getJSONObject("scene").getJSONArray("obstacles").let { a ->
        (0 until a.length()).map { i -> val o = a.getJSONObject(i)
            Rack(o.getDouble("x").toFloat(), o.getDouble("y").toFloat(),
                o.getDouble("sx").toFloat(), o.getDouble("sy").toFloat(), o.getDouble("rot").toFloat())
        }
    }
    private val routes: Map<String, Route> = JSONObject(asset("routes.json")).let { all ->
        all.keys().asSequence().associateWith { key ->
            val route = all.getJSONObject(key)
            val nodes = route.getJSONArray("nodes")
            Route((0 until nodes.length()).map(nodes::getInt), route.getDouble("distance_m"))
        }
    }
    fun route(from: Int, to: Int): Route? = routes["$from:$to"]
    fun validMapping(product: Product) = product.mapId == map.getString("map_id") &&
        product.mapVersion == map.getInt("map_version") && nodes.containsKey(product.nodeId)
}

@Entity(tableName = "planned")
data class PlannedItem(@PrimaryKey val productId: String, val quantity: Int)

@Entity(tableName = "basket")
data class BasketItem(@PrimaryKey val productId: String, val quantity: Int, val unitPriceIdr: Long)

@Entity(tableName = "receipts")
data class Receipt(@PrimaryKey val id: String, val amountIdr: Long, val status: String, val createdAtMs: Long)

@Dao interface StoreDao {
    @Query("SELECT * FROM planned") fun planned(): Flow<List<PlannedItem>>
    @Query("SELECT * FROM basket") fun basket(): Flow<List<BasketItem>>
    @Query("SELECT * FROM receipts ORDER BY createdAtMs DESC") fun receipts(): Flow<List<Receipt>>
    @Query("SELECT quantity FROM planned WHERE productId=:id") suspend fun plannedQuantity(id: String): Int?
    @Query("SELECT quantity FROM basket WHERE productId=:id") suspend fun basketQuantity(id: String): Int?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putPlanned(item: PlannedItem)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putBasket(item: BasketItem)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putReceipt(item: Receipt)
    @Query("DELETE FROM planned WHERE productId=:id") suspend fun removePlanned(id: String)
    @Query("DELETE FROM basket WHERE productId=:id") suspend fun removeBasket(id: String)
    @Query("DELETE FROM basket") suspend fun clearBasket()
}

@Database(entities = [PlannedItem::class, BasketItem::class, Receipt::class], version = 1, exportSchema = false)
abstract class StoreDatabase : RoomDatabase() {
    abstract fun dao(): StoreDao
    companion object {
        fun open(context: Context): StoreDatabase = Room.databaseBuilder(context.applicationContext,
            StoreDatabase::class.java, "smartmarket_demo.db").build()
    }
}

object Money {
    fun sum(lines: Iterable<Pair<Long, Int>>): Long = lines.fold(0L) { total, (price, quantity) ->
        require(price >= 0 && quantity > 0)
        Math.addExact(total, Math.multiplyExact(price, quantity.toLong()))
    }
}
