package com.example.device

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val TAG = "LiveInternetEngine"

/**
 * Real-time Internet Intelligence & Web Data Fetcher for Online Tasks:
 *  - Live Weather (Open-Meteo Geocoding + Forecast)
 *  - Live News Headlines (Google News RSS)
 *  - Live Knowledge / Fact Lookup (Wikipedia REST + DuckDuckGo Instant Answer)
 *  - Live Currency & Crypto Rates (Frankfurter + CoinGecko)
 * Results are injected straight into Gemini or spoken directly so Jarvis answers
 * live internet queries accurately in real time without needing manual browser clicking.
 */
object LiveInternetTaskEngine {

    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .callTimeout(11, TimeUnit.SECONDS)
        .build()

    suspend fun gatherLiveWebContext(query: String): String = withContext(Dispatchers.IO) {
        val lower = query.lowercase()
        val sections = mutableListOf<String>()

        try {
            when {
                lower.anyContains("weather", "temperature", "rain", "forecast", "varsham", "climate", "hot", "cold") -> {
                    val city = extractWeatherCity(query)
                    fetchLiveWeather(city)?.let { sections.add("[LIVE_WEATHER]\n$it") }
                }

                lower.anyContains("news", "headlines", "breaking", "latest update", "samacharam", "vartalu") -> {
                    val topic = extractNewsTopic(query)
                    fetchLiveNewsHeadlines(topic)?.let { sections.add("[LIVE_NEWS]\n$it") }
                }

                lower.anyContains("bitcoin", "btc", "ethereum", "eth", "crypto", "dollar", "usd", "inr", "rupee", "euro", "currency rate", "exchange rate") -> {
                    fetchLiveMarketRates(lower)?.let { sections.add("[LIVE_RATES]\n$it") }
                }

                lower.anyContains("who is", "what is", "where is", "when was", "tell me about", "explain", "capital of", "president", "prime minister", "ceo of", "evaru", "enti") -> {
                    val topic = extractKnowledgeTopic(query)
                    if (topic.isNotBlank()) {
                        fetchWikipediaSummary(topic)?.let { sections.add("[WIKIPEDIA]\n$it") }
                            ?: fetchDuckDuckGoSummary(topic)?.let { sections.add("[WEB_ANSWER]\n$it") }
                    }
                }
            }

            // General instant web fallback when explicit search/internet lookup is requested
            if (sections.isEmpty() && lower.anyContains("search", "google", "internet", "online", "find", "price", "score", "match", "ipl", "live")) {
                val cleaned = query.replace(Regex("(?i)\\b(search|google|on|in|for|find|online|internet|live|latest|please|jarvis|friday)\\b"), " ")
                    .replace(Regex("\\s+"), " ").trim()
                if (cleaned.length >= 2) {
                    fetchDuckDuckGoSummary(cleaned)?.let { sections.add("[WEB_ANSWER]\n$it") }
                    if (sections.isEmpty()) {
                        fetchLiveNewsHeadlines(cleaned)?.let { sections.add("[LIVE_WEB_RESULTS]\n$it") }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Live web fetch partial failure", e)
        }

        sections.joinToString("\n\n")
    }

    private fun extractWeatherCity(query: String): String {
        val m = Regex("(?:in|at|for|lo)\\s+([a-zA-Z ]{2,28})$", RegexOption.IGNORE_CASE).find(query.trim())
        val raw = m?.groupValues?.getOrNull(1)?.trim().orEmpty()
        return raw.ifBlank { "Hyderabad" }
    }

    private fun extractNewsTopic(query: String): String {
        val cleaned = query.replace(
            Regex("(?i)\\b(latest|today|breaking|news|headlines|samacharam|vartalu|about|in|on|tell me|give me|read|show|please|jarvis|friday)\\b"),
            " ",
        ).replace(Regex("\\s+"), " ").trim()
        return cleaned
    }

    private fun extractKnowledgeTopic(query: String): String {
        return query.replace(
            Regex("(?i)^(who is|what is|where is|when was|tell me about|explain|gurinchi cheppu|evaru|enti)\\s+"),
            "",
        ).replace("?", "").trim()
    }

    private fun fetchLiveWeather(city: String): String? {
        val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=${encode(city)}&count=1&language=en&format=json"
        val geoBody = httpGet(geoUrl) ?: return null
        val results = JSONObject(geoBody).optJSONArray("results") ?: return null
        if (results.length() == 0) return null
        val place = results.getJSONObject(0)
        val lat = place.getDouble("latitude")
        val lon = place.getDouble("longitude")
        val name = place.optString("name", city)
        val country = place.optString("country", "")

        val weatherUrl =
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,apparent_temperature,wind_speed_10m,weather_code&timezone=auto"
        val wBody = httpGet(weatherUrl) ?: return null
        val current = JSONObject(wBody).optJSONObject("current") ?: return null
        val temp = current.optDouble("temperature_2m")
        val feels = current.optDouble("apparent_temperature")
        val humidity = current.optInt("relative_humidity_2m")
        val wind = current.optDouble("wind_speed_10m")
        val code = current.optInt("weather_code")
        val desc = wmoCodeToDescription(code)
        return "Location: $name, $country | Condition: $desc | Temp: ${temp}°C (Feels ${feels}°C) | Humidity: $humidity% | Wind: $wind km/h"
    }

    private fun fetchLiveNewsHeadlines(topic: String): String? {
        val url = if (topic.isBlank()) {
            "https://news.google.com/rss?hl=en-IN&gl=IN&ceid=IN:en"
        } else {
            "https://news.google.com/rss/search?q=${encode(topic)}&hl=en-IN&gl=IN&ceid=IN:en"
        }
        val xml = httpGet(url) ?: return null
        val headlines = mutableListOf<String>()
        val factory = XmlPullParserFactory.newInstance()
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))
        var insideItem = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && headlines.size < 5) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "item") insideItem = true
                    else if (insideItem && parser.name == "title") {
                        val title = parser.nextText()?.trim().orEmpty()
                        if (title.isNotBlank()) headlines.add("- $title")
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "item") insideItem = false
                }
            }
            event = parser.next()
        }
        return if (headlines.isNotEmpty()) headlines.joinToString("\n") else null
    }

    private fun fetchLiveMarketRates(lowerQuery: String): String? {
        val lines = mutableListOf<String>()
        if (lowerQuery.contains("bitcoin") || lowerQuery.contains("btc") || lowerQuery.contains("ethereum") || lowerQuery.contains("eth") || lowerQuery.contains("crypto")) {
            httpGet("https://api.coingecko.com/api/v3/simple/price?ids=bitcoin,ethereum&vs_currencies=usd,inr")?.let { body ->
                val json = JSONObject(body)
                json.optJSONObject("bitcoin")?.let { btc ->
                    lines.add("Bitcoin: $${btc.optDouble("usd")} / ₹${btc.optDouble("inr")}")
                }
                json.optJSONObject("ethereum")?.let { eth ->
                    lines.add("Ethereum: $${eth.optDouble("usd")} / ₹${eth.optDouble("inr")}")
                }
            }
        }
        if (lowerQuery.contains("dollar") || lowerQuery.contains("usd") || lowerQuery.contains("inr") || lowerQuery.contains("rupee") || lowerQuery.contains("euro") || lowerQuery.contains("currency")) {
            httpGet("https://api.frankfurter.app/latest?from=USD&to=INR,EUR,GBP")?.let { body ->
                val rates = JSONObject(body).optJSONObject("rates")
                if (rates != null) {
                    lines.add("1 USD = ₹${rates.optDouble("INR")} INR | €${rates.optDouble("EUR")} EUR | £${rates.optDouble("GBP")} GBP")
                }
            }
        }
        return if (lines.isNotEmpty()) lines.joinToString("\n") else null
    }

    private fun fetchWikipediaSummary(topic: String): String? {
        val slug = encode(topic.replace(" ", "_"))
        val body = httpGet("https://en.wikipedia.org/api/rest_v1/page/summary/$slug") ?: return null
        val json = JSONObject(body)
        val extract = json.optString("extract").trim()
        return extract.takeIf { it.isNotBlank() && !extract.contains("may refer to:", ignoreCase = true) }?.take(600)
    }

    private fun fetchDuckDuckGoSummary(query: String): String? {
        val body = httpGet("https://api.duckduckgo.com/?q=${encode(query)}&format=json&no_html=1&skip_disambig=1") ?: return null
        val json = JSONObject(body)
        val abstractText = json.optString("AbstractText").trim()
        if (abstractText.isNotBlank()) return abstractText.take(600)
        val answer = json.optString("Answer").trim()
        if (answer.isNotBlank()) return answer.take(400)
        val related = json.optJSONArray("RelatedTopics") ?: return null
        for (i in 0 until related.length().coerceAtMost(3)) {
            val item = related.optJSONObject(i) ?: continue
            val text = item.optString("Text").trim()
            if (text.isNotBlank()) return text.take(400)
        }
        return null
    }

    private fun httpGet(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "JarvisAndroidOS/2.0")
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }

    private fun encode(raw: String): String = URLEncoder.encode(raw.trim(), "UTF-8")

    private fun wmoCodeToDescription(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Rain Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Variable"
    }

    private fun String.anyContains(vararg keys: String): Boolean =
        keys.any { this.contains(it, ignoreCase = true) }
}
