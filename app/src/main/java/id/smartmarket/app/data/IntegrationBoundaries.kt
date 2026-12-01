package id.smartmarket.app.data

import kotlinx.coroutines.flow.Flow

/** Mirrors the current RFID serial placeholder envelope; it never grants billing authority. */
data class BasketEvent(
    val deviceId: String, val sequence: Long, val uptimeMs: Long, val event: String,
    val uid: String?, val weightG: Double?, val deltaG: Double?,
    val stable: Boolean, val calibrated: Boolean, val tared: Boolean,
    val hx711Online: Boolean, val simulated: Boolean, val delivered: Boolean,
    val transport: String, val bootId: String? = null, val sessionId: String? = null
)

interface BasketEventSource { val events: Flow<BasketEvent> }

enum class DemoPaymentOutcome { SUCCESS, FAILURE, CANCELLED }
data class DemoPayment(val requestId: String, val amountIdr: Long, val outcome: DemoPaymentOutcome)

interface PaymentRepository {
    suspend fun resolve(requestId: String, amountIdr: Long, outcome: DemoPaymentOutcome): DemoPayment
}

/** In-memory demo idempotency. A real provider must be reconciled by the backend. */
class DemoPaymentRepository : PaymentRepository {
    private val resolved = mutableMapOf<String, DemoPayment>()
    override suspend fun resolve(requestId: String, amountIdr: Long, outcome: DemoPaymentOutcome): DemoPayment {
        require(requestId.isNotBlank() && amountIdr > 0)
        return synchronized(resolved) { resolved.getOrPut(requestId) { DemoPayment(requestId, amountIdr, outcome) } }
    }
}
