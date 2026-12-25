package com.nemospiritgeek.band9pronav.data

import com.nemospiritgeek.band9pronav.model.SearchPlace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.IOException
import java.util.concurrent.TimeUnit

class NominatimClient(private val userAgent: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun search(query: String, limit: Int = 6): List<SearchPlace> = withContext(Dispatchers.IO) {
        val url = "https://nominatim.openstreetmap.org/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", query.trim())
            .addQueryParameter("format", "jsonv2")
            .addQueryParameter("limit", limit.toString())
            .addQueryParameter("accept-language", "id,en")
            .build()

        // Nominatim rejects requests with default OkHttp User-Agent headers.
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Pencarian gagal (HTTP ${response.code})")
            }
            val body = response.body?.string().orEmpty()
            val arr = JSONArray(body)
            val results = ArrayList<SearchPlace>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                val lat = item.optString("lat").toDoubleOrNull() ?: continue
                val lon = item.optString("lon").toDoubleOrNull() ?: continue
                val display = item.optString("display_name")
                val name = item.optString("name").ifBlank { display.substringBefore(",").trim() }
                val subtitle = display.removePrefix(name).trimStart(',', ' ').ifBlank { display }
                results.add(
                    SearchPlace(
                        title = name,
                        subtitle = subtitle,
                        lat = lat,
                        lon = lon,
                        category = item.optString("type")
                    )
                )
            }
            results
        }
    }
}
