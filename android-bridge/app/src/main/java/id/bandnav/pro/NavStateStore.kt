package id.bandnav.pro

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArraySet

data class BridgeSnapshot(
    val lastJson: String,
    val lastTransportNote: String,
    val lastUpdatedAt: String,
    val source: String
)

object NavStateStore {
    private val listeners = CopyOnWriteArraySet<(BridgeSnapshot) -> Unit>()

    @Volatile
    var snapshot: BridgeSnapshot = BridgeSnapshot(
        lastJson = NavPayload.idle("Menunggu Google Maps").toJsonString(),
        lastTransportNote = "Belum ada pengiriman",
        lastUpdatedAt = "--:--:--",
        source = "IDLE"
    )
        private set

    fun update(json: String, transportNote: String, source: String) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date())
        val next = BridgeSnapshot(json, transportNote, stamp, source)
        snapshot = next
        listeners.forEach { listener -> listener(next) }
    }

    fun updateTransport(transportNote: String) {
        val cur = snapshot
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date())
        val next = cur.copy(lastTransportNote = transportNote, lastUpdatedAt = stamp)
        snapshot = next
        listeners.forEach { listener -> listener(next) }
    }

    fun addListener(listener: (BridgeSnapshot) -> Unit) {
        listeners.add(listener)
        listener(snapshot)
    }

    fun removeListener(listener: (BridgeSnapshot) -> Unit) {
        listeners.remove(listener)
    }
}
