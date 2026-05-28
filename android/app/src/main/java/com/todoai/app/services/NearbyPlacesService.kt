package com.todoai.app.services

import com.todoai.app.model.GeoPoint
import com.todoai.app.model.NearbyPlace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class NearbyPlacesService(private val openAiApiKey: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val jsonMedia = "application/json".toMediaType()
    private val formMedia = "application/x-www-form-urlencoded".toMediaType()

    suspend fun searchNearby(taskTitle: String, location: GeoPoint): Pair<String, List<NearbyPlace>> =
        withContext(Dispatchers.IO) {
            val plan = resolveSearchPlan(taskTitle)
            plan.label to queryOverpass(plan, location)
        }

    private fun resolveSearchPlan(taskTitle: String): SearchPlan {
        deterministicPlan(taskTitle)?.let { return it }
        if (openAiApiKey.isBlank()) return SearchPlan("nearby places", emptyList())

        val prompt = """Map this task to one OpenStreetMap filter: "$taskTitle".
Reply with ONLY key=value. Allowed keys: amenity, shop, leisure, tourism, office, healthcare.
Examples: amenity=pharmacy, shop=supermarket, leisure=fitness_centre, amenity=bank.
No explanation."""

        val body = JSONObject().apply {
            put("model", "gpt-4o-mini")
            put("messages", JSONArray().put(
                JSONObject().put("role", "user").put("content", prompt)
            ))
            put("temperature", 0.0)
            put("max_tokens", 10)
        }.toString().toRequestBody(jsonMedia)

        val request = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .header("Authorization", "Bearer $openAiApiKey")
            .post(body)
            .build()

        val aiFilter = runCatching {
            val response = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: return@runCatching null
            if (!response.isSuccessful) return@runCatching null
            JSONObject(responseBody)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()
                .let(::parseAiFilter)
        }.getOrNull()

        return aiFilter?.let { SearchPlan("${it.key}=${it.value}", listOf(it)) }
            ?: SearchPlan("nearby places", emptyList())
    }

    private fun queryOverpass(plan: SearchPlan, location: GeoPoint): List<NearbyPlace> {
        if (plan.filters.isEmpty()) return emptyList()

        val lat = location.latitude
        val lon = location.longitude
        val clauses = plan.filters
            .distinct()
            .joinToString("\n") { filter ->
                """
                  node["${filter.key}"="${filter.value}"](around:5000,$lat,$lon);
                  way["${filter.key}"="${filter.value}"](around:5000,$lat,$lon);
                  relation["${filter.key}"="${filter.value}"](around:5000,$lat,$lon);
                """.trimIndent()
            }
        val query = """
            [out:json][timeout:15];
            (
            $clauses
            );
            out center;
        """.trimIndent()
        val formBody = "data=${URLEncoder.encode(query, StandardCharsets.UTF_8.name())}"

        val request = Request.Builder()
            .url("https://overpass-api.de/api/interpreter")
            .header("Accept", "application/json")
            .header("User-Agent", "TodoAI Android")
            .post(formBody.toRequestBody(formMedia))
            .build()

        val response = client.newCall(request).execute()
        val body = response.body?.string() ?: throw Exception("Empty response from Overpass API")
        if (!response.isSuccessful) {
            throw Exception("Overpass API error ${response.code}: ${body.take(180)}")
        }

        val elements = JSONObject(body).optJSONArray("elements") ?: JSONArray()
        val results = mutableListOf<NearbyPlace>()

        for (i in 0 until elements.length()) {
            val el = elements.getJSONObject(i)
            val tags = el.optJSONObject("tags") ?: continue
            val name = tags.optString("name").ifBlank { null } ?: continue

            // nodes have lat/lon directly; ways have a center object
            val (placeLat, placeLon) = when (el.optString("type")) {
                "way" -> {
                    val center = el.optJSONObject("center") ?: continue
                    center.getDouble("lat") to center.getDouble("lon")
                }
                else -> {
                    if (!el.has("lat")) continue
                    el.getDouble("lat") to el.getDouble("lon")
                }
            }

            val street = tags.optString("addr:street")
            val housenumber = tags.optString("addr:housenumber")
            val address = listOf(housenumber, street)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .ifBlank { "Address unavailable" }

            results.add(NearbyPlace(
                name = name,
                address = address,
                distanceMeters = haversineMeters(lat, lon, placeLat, placeLon),
                latitude = placeLat,
                longitude = placeLon
            ))
        }

        return results.sortedBy { it.distanceMeters }.take(10)
    }

    private fun deterministicPlan(taskTitle: String): SearchPlan? {
        val lower = taskTitle.lowercase(Locale.US)

        fun hasAny(vararg terms: String) = terms.any { lower.contains(it) }

        return when {
            hasAny("grocery", "groceries", "milk", "supermarket", "market") ->
                SearchPlan("supermarket", listOf(OsmFilter("shop", "supermarket")))
            hasAny("pharmacy", "medicine", "prescription", "drugstore") ->
                SearchPlan("pharmacy", listOf(OsmFilter("amenity", "pharmacy")))
            hasAny("coffee", "cafe") ->
                SearchPlan("cafe", listOf(OsmFilter("amenity", "cafe")))
            hasAny("restaurant", "dinner", "lunch", "food") ->
                SearchPlan("restaurant", listOf(OsmFilter("amenity", "restaurant")))
            hasAny("gas", "fuel", "petrol") ->
                SearchPlan("fuel", listOf(OsmFilter("amenity", "fuel")))
            hasAny("atm") ->
                SearchPlan("atm", listOf(OsmFilter("amenity", "atm")))
            hasAny("bank") ->
                SearchPlan("bank", listOf(OsmFilter("amenity", "bank")))
            hasAny("library") ->
                SearchPlan("library", listOf(OsmFilter("amenity", "library")))
            hasAny("gym", "workout", "fitness") ->
                SearchPlan("fitness centre", listOf(OsmFilter("leisure", "fitness_centre")))
            hasAny("car wash", "carwash") ->
                SearchPlan("car wash", listOf(OsmFilter("amenity", "car_wash")))
            hasAny("laundry", "dry clean") ->
                SearchPlan("laundry", listOf(OsmFilter("shop", "laundry")))
            hasAny("post office", "mail", "package") ->
                SearchPlan("post office", listOf(OsmFilter("amenity", "post_office")))
            hasAny("hardware") ->
                SearchPlan("hardware", listOf(OsmFilter("shop", "hardware")))
            hasAny("haircut", "salon", "barber") ->
                SearchPlan("hairdresser", listOf(OsmFilter("shop", "hairdresser")))
            hasAny("doctor", "clinic") ->
                SearchPlan("doctor", listOf(OsmFilter("amenity", "doctors")))
            hasAny("dentist") ->
                SearchPlan("dentist", listOf(OsmFilter("amenity", "dentist")))
            hasAny("clothes", "clothing") ->
                SearchPlan("clothes", listOf(OsmFilter("shop", "clothes")))
            hasAny("shoe", "shoes") ->
                SearchPlan("shoes", listOf(OsmFilter("shop", "shoes")))
            hasAny("book", "books") ->
                SearchPlan("books", listOf(OsmFilter("shop", "books")))
            else -> null
        }
    }

    private fun parseAiFilter(raw: String): OsmFilter? {
        val cleaned = raw
            .lowercase(Locale.US)
            .substringBefore('\n')
            .trim()
            .removePrefix("`")
            .removeSuffix("`")
            .trim()

        val parts = cleaned.split("=", limit = 2)
        if (parts.size == 2) {
            val key = sanitizeKey(parts[0])
            val value = sanitizeValue(parts[1])
            if (key != null && value != null) return OsmFilter(key, value)
        }

        val value = sanitizeValue(cleaned.replace(" ", "_")) ?: return null
        return OsmFilter("shop", value)
    }

    private fun sanitizeKey(value: String): String? {
        val key = value.trim()
        return key.takeIf { it in allowedKeys }
    }

    private fun sanitizeValue(value: String): String? {
        val sanitized = value
            .trim()
            .replace(Regex("[^a-z0-9_:-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
        return sanitized.takeIf { it.isNotBlank() }
    }

    private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        return r * 2 * asin(sqrt(a))
    }

    private data class SearchPlan(
        val label: String,
        val filters: List<OsmFilter>
    )

    private data class OsmFilter(
        val key: String,
        val value: String
    )

    private companion object {
        val allowedKeys = setOf("amenity", "shop", "leisure", "tourism", "office", "healthcare")
    }
}
