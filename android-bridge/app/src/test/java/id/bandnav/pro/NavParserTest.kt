package id.bandnav.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavParserTest {

    @Test
    fun parsesIndonesianTurnAndDotEta() {
        val payload = NavParser.parseGoogleMaps(
            title = "150 m - Jl. Raya Praya",
            text = "Belok kiri menuju Jl. Gajah Mada",
            subText = "12 mnt · 4,3 km · 14.35"
        )
        assertEquals("navigating", payload.status)
        assertEquals("LEFT", payload.turn)
        assertEquals("150 m", payload.distText)
        assertEquals(150, payload.distM)
        assertEquals("14:35", payload.eta)
        assertEquals("12 mnt", payload.remain)
        assertTrue(payload.toJsonString().contains("\"turn\":\"LEFT\""))
    }

    @Test
    fun parsesEnglishKilometerDistanceAndUturn() {
        val payload = NavParser.parseGoogleMaps(
            title = "1.2 km",
            text = "Make a U-turn at Jl. Sudirman",
            subText = "5 min | 2.1 km | 09:20"
        )
        assertEquals("UTURN", payload.turn)
        assertEquals(1200, payload.distM)
        assertEquals("09:20", payload.eta)
    }

    @Test
    fun detectsArrival() {
        val payload = NavParser.parseGoogleMaps(
            title = "Anda telah tiba di tujuan",
            text = "0 m",
            subText = ""
        )
        assertEquals("ARRIVE", payload.turn)
        assertEquals(0, payload.distM)
    }
}
