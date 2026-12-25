package id.bandnav.pro

import android.content.Context
import android.util.Log

class WearableBridge(@Suppress("UNUSED_PARAMETER") context: Context) : WearableTransport {

    override fun sendNavJson(json: String, force: Boolean) {
        Log.i(TAG, "Stub payload ($force): $json")
        NavStateStore.updateTransport("Mode stub aktif: letakkan xms-wearable-sdk di app/libs/ untuk kirim ke band")
    }

    override fun modeLabel(): String = "STUB"

    companion object {
        private const val TAG = "Band9ProNavStub"
    }
}
