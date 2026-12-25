package id.bandnav.pro

import android.content.Context
import android.util.Log
import com.xiaomi.xms.wearable.Wearable
import com.xiaomi.xms.wearable.auth.Permission
import java.nio.charset.StandardCharsets

// Signature connectedNodes / sendMessage dapat sedikit berbeda antar revisi xms-wearable-sdk.
class WearableBridge(private val context: Context) : WearableTransport {

    @Volatile
    private var cachedNodeId: String? = null
    private var lastSentAt = 0L
    private var lastPayload = ""

    override fun modeLabel(): String = "XMS"

    private fun ensureNode(onReady: (String) -> Unit) {
        val existing = cachedNodeId
        if (existing != null) {
            onReady(existing)
            return
        }

        Wearable.getNodeApi(context).connectedNodes
            .addOnSuccessListener { nodes ->
                val target = nodes.firstOrNull()?.id
                if (target == null) {
                    NavStateStore.updateTransport("XMS: Smart Band 9 Pro belum terdeteksi di Mi Fitness")
                    return@addOnSuccessListener
                }
                requestAuthAndCache(target, onReady)
            }
            .addOnFailureListener { err ->
                Log.w(TAG, "Gagal membaca node Xiaomi: ${err.message}")
                NavStateStore.updateTransport("XMS error node: ${err.message}")
            }
    }

    private fun requestAuthAndCache(nodeId: String, onReady: (String) -> Unit) {
        Wearable.getAuthApi(context)
            .requestPermission(nodeId, Permission.DEVICE_MANAGER, Permission.NOTIFY)
            .addOnSuccessListener {
                cachedNodeId = nodeId
                onReady(nodeId)
            }
            .addOnFailureListener { err ->
                Log.w(TAG, "Izin wearable ditolak: ${err.message}")
                NavStateStore.updateTransport("XMS izin ditolak: ${err.message}")
            }
    }

    override fun sendNavJson(json: String, force: Boolean) {
        val now = System.currentTimeMillis()
        // Hindari membanjiri antrean Bluetooth bila Google Maps mengirim update berulang per detik.
        if (!force && json == lastPayload && now - lastSentAt < 4000L) return
        if (!force && now - lastSentAt < 900L) return

        ensureNode { nodeId ->
            val bytes = json.toByteArray(StandardCharsets.UTF_8)
            Wearable.getMessageApi(context)
                .sendMessage(nodeId, bytes)
                .addOnSuccessListener {
                    lastPayload = json
                    lastSentAt = now
                    NavStateStore.updateTransport("XMS terkirim (${bytes.size} byte) ke $nodeId")
                }
                .addOnFailureListener { err ->
                    cachedNodeId = null
                    Log.w(TAG, "sendMessage gagal: ${err.message}")
                    NavStateStore.updateTransport("XMS gagal kirim: ${err.message}")
                }
        }
    }

    companion object {
        private const val TAG = "WearableBridge"
    }
}
