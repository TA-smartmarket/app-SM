package id.smartmarket.app

import id.smartmarket.app.data.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MoneyTest {
    @Test fun exactRupiahTotal() = assertEquals(31_000L, Money.sum(listOf(12_000L to 2, 7_000L to 1)))
    @Test fun overflowRejected() { assertThrows(ArithmeticException::class.java) { Money.sum(listOf(Long.MAX_VALUE to 2)) } }
    @Test fun negativePriceRejected() { assertThrows(IllegalArgumentException::class.java) { Money.sum(listOf(-1L to 1)) } }
    @Test fun zeroQuantityRejected() { assertThrows(IllegalArgumentException::class.java) { Money.sum(listOf(100L to 0)) } }
}
