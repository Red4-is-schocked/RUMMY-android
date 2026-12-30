package com.family.riad

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import kotlinx.coroutines.delay
import androidx.compose.foundation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import org.json.JSONArray
import org.json.JSONObject

val Gold = Color(0xFFEDBA45)
val Red = Color(0xFF9E1424)
val Green = Color(0xFF00543D)

class MainActivity : ComponentActivity() {
    private val net by lazy { Net(applicationContext) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Gold, onPrimary = Color.Black)) { Screen(net) }
        }
    }
    override fun onDestroy() { net.leave(); super.onDestroy() }
}

fun JSONArray.ints() = List(length()) { getInt(it) }

@Composable
fun CardView(id: Int, flip: Int, up: Boolean = false, onClick: (() -> Unit)? = null, order: Int = 0) {
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(order * 60L); appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 300f)) }
    val context = LocalContext.current
    val rank = listOf("ace","2","3","4","5","6","7","8","9","10","jack","queen","king")[id % 13]
    val suit = id % 52 / 13
    val name = "${rank}_of_${listOf("spades","hearts","clubs","diamonds")[suit]}.png"
    val image = remember(name) { context.assets.open(name).use { BitmapFactory.decodeStream(it) }.asImageBitmap() }
    val joker = id % 13 == flip % 13 && suit % 2 != (flip % 52 / 13) % 2
    val lift by animateDpAsState(if (up) (-10).dp else 0.dp, label = "lift")
    Image(image, name, Modifier.offset(y = lift + (-120).dp * (1f - appear.value))
        .graphicsLayer { scaleX = appear.value; scaleY = appear.value; rotationZ = -25f * (1f - appear.value) }
        .shadow(if (up) 12.dp else 4.dp, RoundedCornerShape(5.dp)).size(48.dp, 72.dp)
        .clip(RoundedCornerShape(5.dp)).background(Color.White)
        .border(3.dp, if (joker) Gold else Color.Transparent, RoundedCornerShape(5.dp))
        .clickable(enabled = onClick != null) { onClick?.invoke() })
}

@Composable
fun Cards(ids: List<Int>, flip: Int, picked: Int = -1, perRow: Int = 6, onClick: ((Int) -> Unit)? = null) {
    Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ids.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                row.forEach { id -> key(id) { CardView(id, flip, id == picked, onClick?.let { f -> { f(id) } }, ids.indexOf(id)) } }
            }
        }
    }
}

@Composable
fun Screen(net: Net) {
    var picked by remember { mutableIntStateOf(-1) }
    var confirm by remember { mutableStateOf(false) }
    var seen by remember { mutableIntStateOf(0) }
    var intro by remember { mutableStateOf(true) }
    var mode by remember { mutableIntStateOf(0) }   // 0 menu, 1 solo, 2 multiplayer
    val t = net.table
    Box(Modifier.fillMaxSize()) {
        Scene3D()
        AnimatedContent(intro, transitionSpec = {
            (fadeIn(tween(800)) + scaleIn(tween(800), 0.6f)) togetherWith (fadeOut(tween(800)) + scaleOut(tween(800), 2.5f))
        }, label = "intro") { showing ->
        if (showing) Intro { intro = false } else
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("Riad Ramiy", color = Gold, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                if (net.role != "") TextButton({ net.leave(); picked = -1; confirm = false; seen = 0; mode = 0 }) { Text("Khrej") }
            }
            if (t == null) Lobby(net, mode) { mode = it } else Table(net, t, picked, { picked = it }, { confirm = true })
        }
        }
        if (t != null && t.getInt("winner") >= 0) Confetti()
    }
    if (t == null) return
    val flip = t.getInt("flip")
    val closer = t.getInt("closer")
    val notice = t.getString("notice")
    val nid = t.getInt("nid")
    val alert = nid > seen && notice != ""
    if (closer >= 0 && t.getInt("me") == t.getInt("validator") && !alert) AlertDialog(
        onDismissRequest = {},
        title = { Text("Cards dyal ${t.getJSONArray("names").getString(closer)}") },
        text = { Cards(t.getJSONArray("review").ints(), flip, perRow = 7) },
        confirmButton = { Button({ net.send("verdict", ok = true) }) { Text("Validé") } },
        dismissButton = { Button({ net.send("verdict", ok = false) }) { Text("Not validé") } })
    val judge = net.judge
    if (judge != null && !alert) AlertDialog(
        onDismissRequest = {},
        title = { Text("${judge.name} sedd! L CPU kaygol: " + if (judge.ok) "s7i7 ✅" else "machi s7i7 ❌") },
        text = { Cards(judge.cards, flip, perRow = 7) },
        confirmButton = { Button({ net.confirmJudge() }) { Text("Kemmel") } })
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Wach bseh baghi tsedd?") },
        text = { Cards(t.getJSONArray("hand").ints().filter { it != picked }, flip, perRow = 7) },
        confirmButton = { Button({ net.send("sedd", picked); picked = -1; confirm = false }) { Text("AH") } },
        dismissButton = { Button({ confirm = false }) { Text("LA") } })
    if (alert) AlertDialog(
        onDismissRequest = { seen = nid },
        title = { Text(notice) },
        confirmButton = { Button({ seen = nid }) { Text("OK") } })
}

@Composable
fun Lobby(net: Net, mode: Int, setMode: (Int) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var bots by remember { mutableIntStateOf(1) }
    if (net.role == "" && mode == 0) {
        Row(Modifier.padding(top = 30.dp), Arrangement.spacedBy(24.dp)) {
            ModeCard("🤖", "L3EB M3A L AI", "Bo7dek dded l CPU", 12f) { setMode(1) }
            ModeCard("👨‍👩‍👧‍👦", "L3EB M3A LI 7DAK", "F nefs l Wi-Fi", -12f) { setMode(2) }
        }
        return
    }
    Column(Modifier.widthIn(max = 420.dp).verticalScroll(rememberScrollState())
        .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
        .border(2.dp, Gold, RoundedCornerShape(22.dp)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (net.role == "") {
            OutlinedTextField(name, { name = it.take(12) }, label = { Text("Smitek") }, singleLine = true)
            if (mode == 1) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button({ bots-- }, enabled = bots > 1) { Text("−") }
                    Text("Ch7al mn CPU: $bots", color = Color.White)
                    Button({ bots++ }, enabled = bots < 5) { Text("+") }
                }
                Button({ net.playSolo(name, bots) }) { Text("Bda l game") }
            } else Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Button({ net.host(name) }, enabled = name.isNotBlank()) { Text("🏠 Dir game") }
                Button({ net.search(name) }, enabled = name.isNotBlank()) { Text("🔎 Dkhol l game") }
            }
            TextButton({ setMode(0) }) { Text("Rje3") }
        } else {
            Text(net.status, color = Color.White)
            net.found.forEach { g -> Button({ net.join(g) }) { Text("Dkhol 3nd ${g.serviceName}") } }
            net.players.forEach { Text("👤 $it", color = Color.White) }
            if (net.role == "host") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Wahd validateur ytsenna  ", color = Color.White)
                    Switch(net.useValidator, { net.useValidator = it }, enabled = net.players.size >= 3)
                }
                Button({ net.start() }, enabled = net.players.size >= 2) { Text("Bda l game") }
            }
        }
    }
}

@Composable
fun ColumnScope.Table(net: Net, t: JSONObject, picked: Int, pick: (Int) -> Unit, sedd: () -> Unit) {
    val names = t.getJSONArray("names")
    val me = t.getInt("me"); val turn = t.getInt("turn"); val winner = t.getInt("winner")
    val closer = t.getInt("closer"); val waiting = t.getInt("waiting"); val flip = t.getInt("flip")
    val drawn = t.getBoolean("drawn"); val top = t.getInt("top")
    val out = t.getJSONArray("out")
    val mine = turn == me && closer < 0 && winner < 0
    val headline = when {
        winner >= 0 -> "🏆 ${names.getString(winner)} rbe7!"
        closer >= 0 -> "Kantsennaw l validateur…"
        mine -> "Nobtek!"
        else -> "Nobat ${names.getString(turn)}"
    }
    TableArea(net, t, headline, mine, Modifier.weight(1f))
    if (me == waiting) Text("Tsenna nobtek. Ghadi tdkhol blast li khser.", color = Color.White)
    else if (out.getBoolean(me)) Column(Modifier.height(100.dp).verticalScroll(rememberScrollState())) {
        val others = t.getJSONArray("others")
        for (i in 0 until others.length()) if (i != me && others.getJSONArray(i).length() > 0) {
            Text(names.getString(i), color = Gold)
            Cards(others.getJSONArray(i).ints(), flip, perRow = 14)
        }
    } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
            Cards(t.getJSONArray("hand").ints(), flip, picked, perRow = 20) { id ->
                if (picked >= 0 && picked != id) { net.send("swap", picked, id); pick(-1) }
                else pick(if (picked == id) -1 else id)
            }
        }
        if (mine && drawn) Column {
            Button({ net.send("discard", picked); pick(-1) }, enabled = picked >= 0) { Text("Lou7") }
            Button(sedd, enabled = picked >= 0) { Text("سد") }
        }
    }
    if (winner >= 0 && net.role == "host") Button({ pick(-1); net.start() }) { Text("Tour jdid") }
}
