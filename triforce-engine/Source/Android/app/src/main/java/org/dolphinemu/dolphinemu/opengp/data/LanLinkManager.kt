package org.dolphinemu.dolphinemu.opengp.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.dolphinemu.dolphinemu.opengp.model.LinkPeer
import org.dolphinemu.dolphinemu.opengp.model.LinkStatus
import org.dolphinemu.dolphinemu.opengp.model.OPENGP_VERSION
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

class LanLinkManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _status = MutableStateFlow(LinkStatus())
    val status: StateFlow<LinkStatus> = _status.asStateFlow()

    private var beaconJob: Job? = null
    private var listenJob: Job? = null
    private var socket: DatagramSocket? = null
    private val peers = mutableMapOf<String, LinkPeer>()

    fun start(cabinetNumber: Int, lanEnabled: Boolean, basePort: Int, gameId: String) {
        stop()
        if (cabinetNumber !in 1..4) {
            _status.value = LinkStatus(on = false, cabinet = 0)
            return
        }
        val listenPort = basePort + 10 * (cabinetNumber - 1) + 9
        _status.value = LinkStatus(on = true, cabinet = cabinetNumber)

        listenJob = scope.launch {
            try {
                val sock = DatagramSocket(listenPort).apply {
                    broadcast = true
                    soTimeout = 600
                }
                socket = sock
                val buf = ByteArray(512)
                while (isActive) {
                    val packet = DatagramPacket(buf, buf.size)
                    try {
                        sock.receive(packet)
                        val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        val json = JSONObject(text)
                        val peerCab = json.optInt("cabinet", 0)
                        val peerGame = json.optString("game")
                        val peerVer = json.optString("version")
                        val addr = packet.address.hostAddress ?: "local"
                        if (peerCab in 1..4 && peerGame == gameId) {
                            val key = "$addr:$peerCab"
                            peers[key] = LinkPeer(
                                cabinetNumber = peerCab,
                                gameId = peerGame,
                                address = addr,
                                version = peerVer,
                                compatible = peerVer == OPENGP_VERSION,
                                lastSeenEpochMs = System.currentTimeMillis()
                            )
                        }
                    } catch (_: SocketTimeoutException) {
                        // Refresh expired peers
                    }
                    pruneAndPublish(cabinetNumber)
                }
            } catch (e: Exception) {
                _status.value = LinkStatus(
                    on = true,
                    cabinet = cabinetNumber,
                    error = "Link socket unavailable on port $listenPort (${e.message ?: "error"})"
                )
            }
        }

        beaconJob = scope.launch {
            while (isActive) {
                val sock = socket
                if (sock != null && !sock.isClosed) {
                    val payload = JSONObject().apply {
                        put("opengp_beacon", 1)
                        put("cabinet", cabinetNumber)
                        put("game", gameId)
                        put("version", OPENGP_VERSION)
                    }.toString().toByteArray(Charsets.UTF_8)

                    val targetHost = if (lanEnabled) {
                        InetAddress.getByName("255.255.255.255")
                    } else {
                        InetAddress.getLoopbackAddress()
                    }
                    for (otherCab in 1..4) {
                        if (otherCab == cabinetNumber) continue
                        val targetPort = basePort + 10 * (otherCab - 1) + 9
                        runCatching {
                            sock.send(DatagramPacket(payload, payload.size, targetHost, targetPort))
                        }
                    }
                }
                delay(500L)
            }
        }
    }

    private fun pruneAndPublish(selfCabinet: Int) {
        val now = System.currentTimeMillis()
        peers.entries.removeIf { now - it.value.lastSeenEpochMs > 3_500L }
        val active = peers.values.toList()
        val clash = active.any { it.cabinetNumber == selfCabinet }
        val found = active.filter { it.compatible && it.cabinetNumber != selfCabinet }
            .map { it.cabinetNumber }
            .distinct()
            .sorted()
        val incompatible = active.filter { !it.compatible }
            .map { "${it.address} (v${it.version})" }
            .distinct()
        _status.value = LinkStatus(
            on = true,
            cabinet = selfCabinet,
            clash = clash,
            connected = emptyList(),
            found = found,
            incompatible = incompatible
        )
    }

    fun stop() {
        beaconJob?.cancel()
        listenJob?.cancel()
        beaconJob = null
        listenJob = null
        runCatching { socket?.close() }
        socket = null
        peers.clear()
        _status.value = LinkStatus()
    }
}
