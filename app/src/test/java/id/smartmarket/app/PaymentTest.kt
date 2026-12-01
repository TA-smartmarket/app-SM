package id.smartmarket.app

import id.smartmarket.app.data.DemoPaymentOutcome
import id.smartmarket.app.data.DemoPaymentRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PaymentTest {
    @Test fun duplicateRequestHasOneOutcome() = runBlocking {
        val repo = DemoPaymentRepository()
        val first = repo.resolve("request-1", 12000L, DemoPaymentOutcome.SUCCESS)
        val second = repo.resolve("request-1", 12000L, DemoPaymentOutcome.FAILURE)
        assertEquals(first, second)
    }
    @Test fun zeroAmountRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { DemoPaymentRepository().resolve("request-1", 0L, DemoPaymentOutcome.SUCCESS) }
        }
    }
}
