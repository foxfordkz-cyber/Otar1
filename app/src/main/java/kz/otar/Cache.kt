package kz.otar

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object AnimalCache {
    private const val PREFS = "otar_cache"
    private const val KEY_ANIMALS = "animals_json"

    private val json = Json { ignoreUnknownKeys = true }

    // сохранить список животных в кэш
    fun save(context: Context, animals: List<Animal>) {
        try {
            val text = json.encodeToString(animals)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_ANIMALS, text).apply()
        } catch (_: Exception) {}
    }

    // прочитать список из кэша (пустой, если ничего нет)
    fun load(context: Context): List<Animal> {
        return try {
            val text = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_ANIMALS, null) ?: return emptyList()
            json.decodeFromString(text)
        } catch (_: Exception) { emptyList() }
    }
}
object MarketCache {
    private const val PREFS = "otar_cache"
    private const val KEY_LISTINGS = "listings_json"

    private val json = Json { ignoreUnknownKeys = true }

    fun save(context: Context, listings: List<Listing>) {
        try {
            val text = json.encodeToString(listings)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_LISTINGS, text).apply()
        } catch (_: Exception) {}
    }

    fun load(context: Context): List<Listing> {
        return try {
            val text = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_LISTINGS, null) ?: return emptyList()
            json.decodeFromString(text)
        } catch (_: Exception) { emptyList() }
    }
}