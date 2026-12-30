package com.family.riad

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import org.json.JSONObject

@Composable
fun pulse(on: Boolean): Float {
    val s by rememberInfiniteTransition(label = "p").animateFloat(1f, 1.08f,
        infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "s")
    return if (on) s else 1f
}

@Composable
fun DeckBack(count: Int, enabled: Boolean, onClick: () -> Unit) {
    val s = pulse(enabled)
    Box(Modifier.scale(s).size(54.dp, 80.dp).shadow(8.dp, RoundedCornerShape(7.dp))
        .background(Red, RoundedCornerShape(7.dp)).border(2.dp, Gold, RoundedCornerShape(7.dp))
        .clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Text("✦\n$count", color = Gold, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun PlayerChips(t: JSONObject) {
    val names = t.getJSONArray("names")
    (0 until names.length()).chunked(7).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { i ->
                val active = i == t.getInt("turn") && t.getInt("winner") < 0
                val out = t.getJSONArray("out").getBoolean(i)
                val scale by animateFloatAsState(if (active) 1.08f else 1f, spring(dampingRatio = 0.5f), label = "c")
                val state = if (i == t.getInt("waiting")) "kaytsenna" else if (out) "khrej" else "${t.getJSONArray("counts").getInt(i)} karta"
                Column(Modifier.scale(scale).alpha(if (out) 0.45f else 1f).width(92.dp)
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .border(3.dp, if (active) Gold else Color.Transparent, RoundedCornerShape(14.dp)).padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(names.getString(i), color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(state, color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun Confetti() {
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(1f, tween(3500, easing = LinearEasing)) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        repeat(40) { i ->
            val y = time.value * (1.4f + (i % 5) * 0.15f) - (i % 10) * 0.05f
            Text(listOf("♠","♥","♦","♣","✦")[i % 5], color = if (i % 2 == 0) Gold else Color.White, fontSize = 26.sp,
                modifier = Modifier.offset(maxWidth * ((i * 37) % 100 / 100f), maxHeight * y - 40.dp)
                    .rotate(time.value * (i % 7 - 3) * 90))
        }
    }
}
