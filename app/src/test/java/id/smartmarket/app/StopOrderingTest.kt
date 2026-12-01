package id.smartmarket.app

import id.smartmarket.app.data.Route
import id.smartmarket.app.data.StopOrdering
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StopOrderingTest {
    @Test fun groupsSharedStopsAndUsesRouteCost() {
        val costs = mapOf((1 to 2) to 5.0, (1 to 3) to 2.0, (3 to 2) to 1.0)
        val ordered = StopOrdering.order(1, listOf(2, 3, 2)) { a, b -> costs[a to b]?.let { Route(listOf(a, b), it) } }
        assertEquals(listOf(3, 2), ordered)
    }
    @Test fun deterministicTieBreak() {
        val ordered = StopOrdering.order(1, listOf(3, 2)) { a, b -> Route(listOf(a, b), 1.0) }
        assertEquals(listOf(2, 3), ordered)
    }
    @Test fun unreachableStopIsRejected() {
        assertNull(StopOrdering.order(1, listOf(2, 9)) { a, b -> if (b == 9) null else Route(listOf(a, b), 1.0) })
    }
}
