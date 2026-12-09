package io.github.sevgjan.trace

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.LocalDate

class TraceStore(private val ds: DataStore<Preferences>) {
    private val ser = ListSerializer(Card.serializer())
    val cards: Flow<Map<String, Card>> = ds.data.map { p -> decode(p[CARDS]) }

    fun today(): Long = LocalDate.now().toEpochDay()

    /** New characters met today, per deck. */
    suspend fun newToday(deck: Deck): Int { val p = ds.data.first(); return if (p[dayKey(deck)] == today()) p[newKey(deck)] ?: 0 else 0 }

    suspend fun record(deck: Deck, card: Card, wasNew: Boolean) = ds.edit { p ->
        val m = decode(p[CARDS]).toMutableMap()
        m[card.char] = card
        p[CARDS] = Json.encodeToString(ser, m.values.toList())
        if (wasNew) {
            val t = today()
            val n = if (p[dayKey(deck)] == t) (p[newKey(deck)] ?: 0) else 0
            p[dayKey(deck)] = t; p[newKey(deck)] = n + 1
        }
    }

    private fun decode(raw: String?): Map<String, Card> = raw?.let { runCatching { Json.decodeFromString(ser, it) }.getOrNull() }?.associateBy { it.char } ?: emptyMap()
    private fun dayKey(d: Deck) = longPreferencesKey("day_${d.name}")
    private fun newKey(d: Deck) = intPreferencesKey("new_${d.name}")
    private companion object { val CARDS = stringPreferencesKey("cards") }
}
