package com.family.riad

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlin.math.*

/** Night riad: perspective zellige floor and card suits floating in depth */
@Composable
fun Scene3D() {
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { time = (it - start) / 1000f }
    }
    val paint = remember { android.graphics.Paint().apply { textAlign = android.graphics.Paint.Align.CENTER; isAntiAlias = true } }
    Canvas(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF080829), Color(0xFF5C1238), Color(0xFF03241F))))) {
        val w = size.width; val h = size.height; val horizon = h * 0.42f
        fun point(x: Float, z: Float) = Offset(w / 2 + x / z * w * 0.5f, horizon + (h - horizon) / z)
        val move = (time * 0.25f) % 1f
        for (row in 0 until 12) for (col in -16 until 16) {
            val z = 1f + row - move; val x = col * 0.6f
            val path = Path().apply {
                point(x + 0.3f, z).let { moveTo(it.x, it.y) }
                for (p in listOf(point(x + 0.6f, z + 0.5f), point(x + 0.3f, z + 1f), point(x, z + 0.5f))) lineTo(p.x, p.y)
                close()
            }
            val base = if ((row + col) % 2 == 0) Gold else Color(0xFF1AB399)
            drawPath(path, base.copy(alpha = max(0f, 0.5f - z * 0.04f)))
        }
        for (i in 0 until 22) {
            val depth = 1f - (i / 22f + time * 0.03f) % 1f
            val scale = 1f / (0.25f + depth)
            val x = w / 2 + ((i * 61) % 100 / 100f - 0.5f) * w * 0.45f * scale
            val y = horizon + ((i * 37) % 100 / 100f - 0.6f) * h * 0.35f * scale
            paint.textSize = 14.dp.toPx() * scale
            paint.color = (if (i % 2 == 0) Gold else Color.White).copy(alpha = min(0.8f, (1f - depth) * depth * 4f)).toArgb()
            withTransform({
                translate(x, y)
                rotate(sin(time * 0.6f + i) * 57f, Offset.Zero)
                scale(cos(time * 0.9f + i), 1f, Offset.Zero)
            }) { drawIntoCanvas { it.nativeCanvas.drawText(listOf("♠", "♥", "♣", "♦")[i % 4], 0f, 0f, paint) } }
        }
    }
}

@Composable
fun Intro(done: () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, spring(0.7f, 60f)); delay(1400); done() }
    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.icon), "Riad Ramiy", Modifier.graphicsLayer {
            rotationY = -180f * (1f - a.value); scaleX = a.value; scaleY = a.value
        }.size(150.dp).shadow(24.dp, RoundedCornerShape(34.dp), spotColor = Gold).clip(RoundedCornerShape(34.dp)))
        Text("Riad Ramiy", color = Gold, fontSize = 40.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif)
    }
}

/** A menu card that tilts like a playing card on the table */
@Composable
fun ModeCard(symbol: String, title: String, subtitle: String, tilt: Float, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(Modifier.graphicsLayer { rotationY = tilt }.size(230.dp, 190.dp).shadow(16.dp, shape).clip(shape)
        .background(Color(0xCC241B3A)).border(2.dp, Gold, shape).clickable(onClick = onClick).padding(12.dp),
        Arrangement.Center, Alignment.CenterHorizontally) {
        Text(symbol, fontSize = 50.sp)
        Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, textAlign = TextAlign.Center)
        Text(subtitle, color = Color.White, fontSize = 12.sp)
    }
}
