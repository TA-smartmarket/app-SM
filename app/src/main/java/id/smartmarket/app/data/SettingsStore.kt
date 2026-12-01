package id.smartmarket.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import id.smartmarket.app.MarketMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.marketSettings by preferencesDataStore(name = "smartmarket_settings")

data class Settings(
    val onboarded: Boolean = false,
    val mode: MarketMode = MarketMode.OFFLINE_DEMO,
    val gatewayUrl: String = "http://10.0.2.2:8765",
    val budgetIdr: Long = 0
)

class SettingsStore(context: Context) {
    private val store = context.applicationContext.marketSettings
    private val onboardedKey = booleanPreferencesKey("onboarded")
    private val modeKey = stringPreferencesKey("mode")
    private val gatewayKey = stringPreferencesKey("gateway_url")
    private val budgetKey = longPreferencesKey("budget_idr")

    val settings: Flow<Settings> = store.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }.map { p ->
        Settings(
            onboarded = p[onboardedKey] ?: false,
            mode = runCatching { MarketMode.valueOf(p[modeKey] ?: "OFFLINE_DEMO") }.getOrDefault(MarketMode.OFFLINE_DEMO)
                .takeUnless { it == MarketMode.REAL_HARDWARE } ?: MarketMode.OFFLINE_DEMO,
            gatewayUrl = p[gatewayKey] ?: "http://10.0.2.2:8765",
            budgetIdr = (p[budgetKey] ?: 0L).coerceAtLeast(0L)
        )
    }
    suspend fun setOnboarded() { store.edit { it[onboardedKey] = true } }
    suspend fun setMode(mode: MarketMode) { require(mode != MarketMode.REAL_HARDWARE); store.edit { it[modeKey] = mode.name } }
    suspend fun setGatewayUrl(url: String) { store.edit { it[gatewayKey] = url } }
    suspend fun setBudget(value: Long) { require(value >= 0); store.edit { it[budgetKey] = value } }
}
