package com.family.riad

import android.graphics.BitmapFactory
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import org.json.JSONObject
import kotlin.math.*

/** id < 0 = face down */
@Composable
fun Face(id: Int, modifier: Modifier) {
    val shape = RoundedCornerShape(5.dp)
    val m = modifier.shadow(4.dp, shape).clip(shape)
    if (id < 0) Box(m.background(Red).border(2.dp, Gold, shape), Alignment.Center) { Text("✦", color = Gold, fontSize = 10.sp) }
    else {
        val context = LocalContext.current
        val name = listOf("ace","2","3","4","5","6","7","8","9","10","jack","queen","king")[id % 13] +
            "_of_" + listOf("spades","hearts","clubs","diamonds")[id % 52 / 13] + ".png"
        val image = remember(name) { context.assets.open(name).use { BitmapFactory.decodeStream(it) }.asImageBitmap() }
        Image(image, name, m.background(Color.White))
    }
}

private data class Spot(val x: Dp, val y: Dp)
private data class Flight(val key: Long, val from: Spot, val to: Spot, val card: Int, val toPile: Boolean)
private data class Snap(val counts: List<Int>, val deck: Int, val top: Int, val closed: Boolean)

private fun Modifier.center(s: Spot, w: Dp, h: Dp) = offset(s.x - w / 2, s.y - h / 2).size(w, h)

@Composable
private fun Flying(f: Flight) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
    val p = a.value
    val lift = sin(p * PI.toFloat())
    val at = Spot(f.from.x + (f.to.x - f.from.x) * p, f.from.y + (f.to.y - f.from.y) * p - 40.dp * lift)
    Face(f.card, Modifier.center(at, 44.dp, 66.dp).graphicsLayer {
        scaleX = 1f + 0.5f * lift; scaleY = scaleX; rotationZ = 360f * p
    })
}

@Composable
fun TableArea(net: Net, t: JSONObject, headline: String, mine: Boolean, modifier: Modifier) {
    val names = t.getJSONArray("names")
    val counts = t.getJSONArray("counts").ints()
    val me = t.getInt("me"); val top = t.getInt("top"); val flip = t.getInt("flip")
    val drawn = t.getBoolean("drawn")
    val hidden = t.getInt("closer") >= 0 || t.getInt("winner") >= 0
    val snap = Snap(counts, t.getInt("deck"), top, t.getInt("closer") >= 0)
    var last by remember { mutableStateOf(snap) }
    var flights by remember { mutableStateOf(listOf<Flight>()) }
    var serial by remember { mutableLongStateOf(0L) }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val w = maxWidth; val h = maxHeight; val y = h * 0.62f
        val deck = Spot(w / 2 - 80.dp, y); val pile = Spot(w / 2, y)
        // me at the bottom, the others from left to right around the table
        fun seat(i: Int): Spot {
            val n = names.length(); val k = (i - me + n) % n
            if (k == 0) return Spot(w / 2, h + 40.dp)
            val angle = if (n == 2) PI / 2 else PI * (1 - (k - 1.0) / (n - 2))
            return Spot(w / 2 + (w / 2 - 55.dp) * cos(angle).toFloat(), h * 0.55f - (h * 0.55f - 44.dp) * sin(angle).toFloat())
        }
        LaunchedEffect(snap) {
            val old = last; last = snap
            if (old.counts.size != counts.size) return@LaunchedEffect
            val added = counts.indices.mapNotNull { i ->
                val fromPile = snap.deck == old.deck
                when (counts[i] - old.counts[i]) {
                    1 -> Flight(++serial, if (fromPile) pile else deck, seat(i), if (fromPile) old.top else -1, false)
                    -1 -> Flight(++serial, seat(i), pile, if (snap.closed) -1 else top, true)
                    else -> null
                }
            }
            flights = flights + added
        }
        val oval = RoundedCornerShape(50)
        Box(Modifier.fillMaxSize().padding(horizontal = 40.dp, vertical = 12.dp).graphicsLayer { rotationX = 24f }
            .shadow(20.dp, oval).background(Brush.radialGradient(listOf(Color(0xFF008057), Green)), oval).border(5.dp, Gold, oval))
        for (i in 0 until names.length()) if (i != me) {
            val active = i == t.getInt("turn") && t.getInt("winner") < 0
            val out = t.getJSONArray("out").getBoolean(i)
            Column(Modifier.center(seat(i), 110.dp, 92.dp).alpha(if (out) 0.45f else 1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.scale(pulse(active)).size(42.dp).background(Red, CircleShape)
                    .border(if (active) 4.dp else 1.dp, if (active) Gold else Color.White, CircleShape), Alignment.Center) {
                    Text(listOf("🧔","👩","👴","🧕","👦","👧","🧑")[i % 7], fontSize = 24.sp)
                }
                val state = if (i == t.getInt("waiting")) " kaytsenna" else if (out) " khrej" else ""
                Text(names.getString(i) + state, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Row(horizontalArrangement = Arrangement.spacedBy((-16).dp)) {
                    repeat(counts[i]) { k -> Face(-1, Modifier.size(22.dp, 32.dp).graphicsLayer { rotationZ = (k - (counts[i] - 1) / 2f) * 3f }) }
                }
            }
        }
        Box(Modifier.center(deck, 54.dp, 80.dp)) { DeckBack(t.getInt("deck"), mine && !drawn) { net.send("draw") } }
        if (top >= 0 && flights.none { it.toPile }) Face(if (hidden) -1 else top,
            Modifier.center(pile, 46.dp, 69.dp).clickable(enabled = mine && !drawn) { net.send("drawPile") })
        Face(flip, Modifier.center(Spot(w / 2 + 80.dp, y), 36.dp, 54.dp))
        Text(headline, Modifier.align(Alignment.BottomCenter), color = Gold, fontWeight = FontWeight.Bold)
        flights.forEach { f ->
            key(f.key) {
                Flying(f)
                LaunchedEffect(Unit) { delay(650); flights = flights.filter { it.key != f.key } }
            }
        }
    }
}
