package com.family.riad

import android.net.nsd.*
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import org.json.JSONObject
import java.net.*
import java.util.concurrent.Executors
import kotlin.concurrent.thread

const val PORT = 5050

class Judge(val name: String, val cards: List<Int>, val ok: Boolean)

class Net(context: android.content.Context) {
    var found by mutableStateOf(listOf<NsdServiceInfo>())
    private val nsd = context.getSystemService(android.content.Context.NSD_SERVICE) as NsdManager
    private var registration: NsdManager.RegistrationListener? = null
    private var discovery: NsdManager.DiscoveryListener? = null

    var table by mutableStateOf<JSONObject?>(null)
    var players by mutableStateOf(listOf<String>())
    var status by mutableStateOf("")
    var role by mutableStateOf("")
    var useValidator by mutableStateOf(false)

    private val main = Handler(Looper.getMainLooper())
    private val out = Executors.newSingleThreadExecutor()
    private var server: ServerSocket? = null
    private var link: Socket? = null
    private val guests = mutableListOf<Pair<String, Socket>>()
    private var myName = ""
    var game: Game? = null
    private var solo = false
    var judge by mutableStateOf<Judge?>(null)
    private var tick = 0
    private var round = 0
    private var session = 0

    private fun write(s: Socket, o: JSONObject) = out.execute {
        try { s.getOutputStream().apply { write((o.toString() + "\n").toByteArray()); flush() } } catch (_: Exception) {}
    }

    fun host(name: String) {
        myName = name; role = "host"; players = listOf(name)
        val id = session
        try {
            val s = ServerSocket(PORT); server = s
            status = "Kantsennaw les joueurs…"
            registration = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(i: NsdServiceInfo) {}
                override fun onRegistrationFailed(i: NsdServiceInfo, e: Int) { main.post { status = "Khrej w 3awed." } }
                override fun onServiceUnregistered(i: NsdServiceInfo) {}
                override fun onUnregistrationFailed(i: NsdServiceInfo, e: Int) {}
            }.also {
                val info = NsdServiceInfo().apply { serviceName = name; serviceType = "_rummy-game._tcp"; port = PORT }
                nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, it)
            }
            thread {
                try { while (true) { val c = s.accept(); thread { serve(c, id) } } } catch (_: Exception) {}
            }
        } catch (_: Exception) { status = "Ma qderch yftah l game. Khrej w 3awed." }
    }

    private fun serve(c: Socket, id: Int) {
        try {
            val input = c.getInputStream().bufferedReader()
            val name = JSONObject(input.readLine()).getString("name").take(12)
            main.post {
                if (id == session && game == null && guests.size < 6) {
                    guests.add(name to c); players = players + name
                } else c.close()
            }
            while (true) {
                val m = JSONObject(input.readLine() ?: break)
                main.post {
                    val seat = guests.indexOfFirst { it.second == c } + 1
                    if (id == session && seat > 0) { game?.play(seat, m); share() }
                }
            }
        } catch (_: Exception) {}
        main.post {
            val i = guests.indexOfFirst { it.second == c }
            if (id == session && i >= 0) {
                val name = guests.removeAt(i).first
                players = listOf(myName) + guests.map { it.first }
                if (game != null) {
                    game = null; table = null
                    status = "$name t9te3. Khrjo kamlin w 3awdo dkhlo."
                }
            }
        }
    }

    fun search(name: String) {
        myName = name; role = "guest"; status = "Kanqellbo 3la l games…"
        val id = session
        discovery = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(i: NsdServiceInfo) {
                main.post { if (id == session) found = found.filter { it.serviceName != i.serviceName } + i }
            }
            override fun onServiceLost(i: NsdServiceInfo) { main.post { found = found.filter { it.serviceName != i.serviceName } } }
            override fun onDiscoveryStarted(t: String) {}
            override fun onDiscoveryStopped(t: String) {}
            override fun onStartDiscoveryFailed(t: String, e: Int) { main.post { status = "Khrej w 3awed." } }
            override fun onStopDiscoveryFailed(t: String, e: Int) {}
        }.also { nsd.discoverServices("_rummy-game._tcp", NsdManager.PROTOCOL_DNS_SD, it) }
    }

    private fun stopSearch() {
        discovery?.let { try { nsd.stopServiceDiscovery(it) } catch (_: Exception) {} }
        discovery = null; found = listOf()
    }

    @Suppress("DEPRECATION")
    fun join(service: NsdServiceInfo) {
        val id = session
        status = "Kandkhlo…"
        nsd.resolveService(service, object : NsdManager.ResolveListener {
            override fun onResolveFailed(i: NsdServiceInfo, e: Int) { main.post { status = "3awed werrek 3la l game." } }
            override fun onServiceResolved(i: NsdServiceInfo) {
                main.post { if (id == session && link == null) { stopSearch(); connect(i.host, i.port) } }
            }
        })
    }

    private fun connect(address: InetAddress, port: Int) {
        val name = myName
        val id = session
        thread {
            try {
                val s = Socket()
                s.connect(InetSocketAddress(address, port), 8000)
                main.post {
                    if (id != session) s.close()
                    else { link = s; write(s, JSONObject().put("name", name)); status = "Dkhelti. Tsenna l host ybda." }
                }
                val input = s.getInputStream().bufferedReader()
                while (true) {
                    val v = JSONObject(input.readLine() ?: break)
                    main.post { if (id == session) table = v }
                }
            } catch (_: Exception) {}
            main.post { if (id == session) { table = null; status = "Ma kaynch connexion. Verifi l Wi-Fi." } }
        }
    }

    fun start() {
        if (players.size < 2) return
        val old = game
        var waiting = -1
        if (old != null && old.waiting >= 0) {
            waiting = if (old.lastOut >= 0) old.lastOut else old.next(old.winner)
        } else if (useValidator && players.size >= 3 || players.size > 6) waiting = players.size - 1
        game = Game(players, waiting, round++).also { it.noticeId = old?.noticeId ?: 0 }
        share()
    }

    fun playSolo(name: String, bots: Int) {
        leave()
        solo = true; role = "host"; useValidator = false
        players = listOf(name.ifBlank { "Nta" }) + (1..bots).map { "CPU $it" }
        start()
    }

    /** The person has seen the hand, so the CPU's verdict now counts */
    fun confirmJudge() {
        val j = judge ?: return
        val g = game ?: return
        judge = null
        g.play(g.validator, JSONObject().put("m", "verdict").put("ok", j.ok))
        share()
    }

    /** Lets one CPU make one move after a short pause */
    private fun runBots() {
        val now = ++tick
        main.postDelayed({
            val g = game
            if (solo && now == tick && g != null && g.winner < 0) {
                val seat = if (g.closer >= 0) g.validator else g.turn
                val closer = g.closer
                val move = if (seat > 0) Bot.move(g, seat) else null
                if (move != null && closer >= 0) {
                    judge = Judge(g.names[closer], g.hands[closer].sortedBy { it % 52 }, move.getBoolean("ok"))
                    return@postDelayed
                }
                if (move != null) { g.play(seat, move); share() }
            }
        }, 900)
    }

    fun send(type: String, a: Int = -1, b: Int = -1, ok: Boolean = false) {
        val m = JSONObject().put("m", type).put("a", a).put("b", b).put("ok", ok)
        if (role == "host") { game?.play(0, m); share() } else link?.let { write(it, m) }
    }

    private fun share() {
        val g = game ?: return
        table = g.view(0)
        guests.forEachIndexed { i, p -> write(p.second, g.view(i + 1)) }
        if (solo) runBots()
    }

    fun leave() {
        session++
        solo = false; judge = null; tick++
        stopSearch()
        registration?.let { try { nsd.unregisterService(it) } catch (_: Exception) {} }
        registration = null
        try { server?.close(); link?.close(); guests.forEach { it.second.close() } } catch (_: Exception) {}
        guests.clear(); server = null; link = null; game = null
        table = null; role = ""; status = ""; players = listOf()
    }
}
