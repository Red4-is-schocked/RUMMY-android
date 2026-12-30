package com.family.riad

/** ASSUMED rule (same as iPhone): all cards form sets (3-4, same rank, different suits)
 *  or runs (3+, same suit, ace low or high). Jokers replace any card. */
fun validHand(hand: List<Int>, isJoker: (Int) -> Boolean): Boolean {
    val failed = HashSet<List<Int>>()
    fun solve(cards: List<Int>, jokers: Int): Boolean {
        val first = cards.firstOrNull() ?: return true
        val key = cards + (-jokers - 1)
        if (key in failed) return false
        val rest = cards.drop(1); val suit = first / 13; val rank = first % 13
        // sets
        val others = (0..3).filter { it != suit && it * 13 + rank in rest }
        for (mask in 0 until (1 shl others.size)) {
            var left = rest; var size = 1
            others.forEachIndexed { i, s -> if (mask and (1 shl i) != 0) { left = left - (s * 13 + rank); size++ } }
            for (total in 3..4) if (total >= size && total - size <= jokers && solve(left, jokers - (total - size))) return true
        }
        // runs
        fun fill(k: Int, end: Int, own: Int, left: List<Int>, j: Int): Boolean {
            if (k == end) return solve(left, j)
            if (k == own) return fill(k + 1, end, own, left, j)
            val card = suit * 13 + k % 13
            if (card in left && fill(k + 1, end, own, left - card, j)) return true
            return j > 0 && fill(k + 1, end, own, left, j - 1)
        }
        for (own in if (rank == 0) listOf(0, 13) else listOf(rank))
            for (length in 3..5)
                for (start in maxOf(0, own - length + 1)..minOf(own, 14 - length))
                    if (fill(start, start + length, own, rest, jokers)) return true
        failed.add(key)
        return false
    }
    val normal = hand.filterNot(isJoker)
    return solve(normal.map { it % 52 }.sorted(), hand.size - normal.size)
}
