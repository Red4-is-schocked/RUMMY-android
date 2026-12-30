package com.family.riad

import org.json.JSONObject
import kotlin.math.abs

object Bot {
    private fun suit(c: Int) = c % 52 / 13

    /** How many other cards this one could work with */
    private fun links(c: Int, hand: List<Int>) = hand.count { o ->
        o != c && ((suit(o) == suit(c) && o % 13 != c % 13 && abs(o % 13 - c % 13) <= 2) || (o % 13 == c % 13 && suit(o) != suit(c)))
    }

    private fun msg(type: String, card: Int = -1, ok: Boolean = false) = JSONObject().put("m", type).put("a", card).put("ok", ok)

    fun move(g: Game, seat: Int): JSONObject? {
        val joker = { c: Int -> c % 13 == g.flip % 13 && suit(c) % 2 != suit(g.flip) % 2 }
        if (g.closer >= 0) return if (seat == g.validator) msg("verdict", ok = validHand(g.hands[g.closer], joker)) else null
        if (g.turn != seat) return null
        val hand: List<Int> = g.hands[seat]
        if (!g.drawn) {
            val top = g.pile.lastOrNull()
            return msg(if (top != null && (joker(top) || links(top, hand) >= 2)) "drawPile" else "draw")
        }
        hand.firstOrNull { validHand(hand - it, joker) }?.let { return msg("sedd", it) }
        return msg("discard", hand.filterNot(joker).minByOrNull { links(it, hand) } ?: hand.first())
    }
}
