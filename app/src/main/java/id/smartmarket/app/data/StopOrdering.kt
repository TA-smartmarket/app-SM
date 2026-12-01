package id.smartmarket.app.data

/** Visit-order heuristic over route costs supplied by the canonical C++ core. */
object StopOrdering {
    fun order(start: Int, destinations: List<Int>, route: (Int, Int) -> Route?): List<Int>? {
        val remaining = destinations.toMutableSet()
        val ordered = mutableListOf<Int>()
        var from = start
        while (remaining.isNotEmpty()) {
            val next = remaining.mapNotNull { to -> route(from, to)?.let { to to it.distanceM } }
                .minWithOrNull(compareBy<Pair<Int, Double>> { it.second }.thenBy { it.first }) ?: return null
            ordered += next.first
            remaining.remove(next.first)
            from = next.first
        }
        return ordered
    }
}
