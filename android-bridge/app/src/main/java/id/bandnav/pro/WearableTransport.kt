package id.bandnav.pro

interface WearableTransport {
    fun sendNavJson(json: String, force: Boolean = false)
    fun modeLabel(): String
}
