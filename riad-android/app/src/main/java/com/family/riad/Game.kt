package com.family.riad

import org.json.JSONArray
import org.json.JSONObject

class Game(val names: List<String>, val waiting: Int, first: Int) {
    private var deck = (0 until 104).shuffled().toMutableList()
    private fun take() = deck.removeAt(deck.lastIndex)
    val hands = names.indices.map { i -> if (i == waiting) mutableListOf() else MutableList(13) { take() } }
    private val out = BooleanArray(names.size)
    val flip = take()
    var pile = mutableListOf(take())
    var turn = first % names.size
    var drawn = false
    var closer = -1
    var validator = 0
    var winner = -1; private set
    var lastOut = -1; private set
    private var notice = ""
    var noticeId = 0

    init { if (turn == waiting) turn = next(turn) }

    private fun playing(i: Int) = i != waiting && !out[i]
    fun next(i: Int): Int { var j = i; do { j = (j + 1) % names.size } while (!playing(j)); return j }
    private fun announce(t: String) { notice = t; noticeId++ }
    private fun pass() { turn = next(turn); drawn = false }

    fun play(p: Int, m: JSONObject) {
        if (winner >= 0) return
        val type = m.getString("m")
        val card = m.optInt("a", -1)
        val hand = hands[p]
        if (type == "swap") {
            val i = hand.indexOf(card); val j = hand.indexOf(m.optInt("b", -1))
            if (closer < 0 && i >= 0 && j >= 0) hand[i] = hand[j].also { hand[j] = hand[i] }
        } else if (type == "verdict") {
            val c = closer
            if (c < 0 || p != validator) return
            closer = -1
            if (m.getBoolean("ok")) { winner = c; announce("Validé ✅ ${names[c]} rbe7!") }
            else {
                out[c] = true; lastOut = c
                val left = names.indices.filter { playing(it) }
                if (left.size == 1) winner = left[0] else pass()
                announce("${names[c]} ma3ndoch dakchi m9add ❌")
            }
        } else {
            if (closer >= 0 || p != turn) return
            if (type == "draw" || type == "drawPile") {
                if (drawn) return
                if (type == "draw" && deck.isEmpty()) { deck = pile.shuffled().toMutableList(); pile = mutableListOf() }
                val from = if (type == "draw") deck else pile
                if (from.isEmpty()) return
                hand.add(from.removeAt(from.lastIndex)); drawn = true
            } else {
                if (!drawn || !hand.remove(card)) return
                pile.add(card)
                if (type == "sedd") {
                    closer = p
                    validator = if (waiting >= 0) waiting else next(p)
                    announce("${names[p]} rah sedd!")
                } else pass()
            }
        }
    }

    private fun arr(l: List<Any>) = JSONArray().also { a -> l.forEach { a.put(it) } }

    fun view(p: Int): JSONObject = JSONObject()
        .put("names", arr(names)).put("counts", arr(hands.map { it.size })).put("out", arr(out.toList()))
        .put("me", p).put("turn", turn).put("drawn", drawn).put("deck", deck.size)
        .put("hand", arr(hands[p])).put("flip", flip).put("top", pile.lastOrNull() ?: -1)
        .put("closer", closer).put("validator", validator).put("waiting", waiting).put("winner", winner)
        .put("review", arr(if (p == validator && closer >= 0) hands[closer] else emptyList<Int>()))
        .put("others", arr(if (out[p]) hands.map { arr(it) } else emptyList<Int>()))
        .put("notice", if (p == closer) "" else notice).put("nid", noticeId)
}
