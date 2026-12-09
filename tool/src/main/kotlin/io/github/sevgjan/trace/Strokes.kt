package io.github.sevgjan.trace

import kotlinx.serialization.Serializable
import kotlin.math.hypot
import kotlin.math.sqrt

data class Pt(val x: Float, val y: Float)

enum class Deck(val label: String, val blurb: String) {
    Arabic("Arabic", "The 28 letters, on their own"),
    Hiragana("Hiragana", "Japanese, the first syllabary"),
    Katakana("Katakana", "Japanese, for borrowed words"),
    Hanzi("Hanzi", "About 150 basic Chinese characters"),
}

/** A character and how it's written: strokes in order, each a polyline in a 1000 x 1000 box. */
class Glyph(val char: String, val deck: Deck, val reading: String, val meaning: String, val strokes: List<List<Pt>>) {
    companion object {
        fun parse(txt: String): List<Glyph> = txt.lineSequence().filter { it.isNotBlank() && !it.startsWith("#") }.mapNotNull { line ->
            val p = line.split('|', limit = 5)
            if (p.size < 5) return@mapNotNull null
            val deck = when (p[1]) { "hiragana" -> Deck.Hiragana; "katakana" -> Deck.Katakana; "arabic" -> Deck.Arabic; else -> Deck.Hanzi }
            val strokes = p[4].split(';').map { s -> s.trim().split(' ').map { xy -> xy.split(',').let { Pt(it[0].toFloat(), it[1].toFloat()) } } }
            Glyph(p[0], deck, p[2], p[3], strokes)
        }.toList()
    }
}

/**
 * Judges one handwritten stroke against the stroke the character expects next, in the manner of
 * stroke-order quizzes: same place, same shape, same direction. Dots only need to land in place.
 */
object Matcher {
    enum class Verdict { Ok, Backwards, Off }

    fun length(s: List<Pt>): Float = s.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum()

    fun resample(s: List<Pt>, n: Int = 20): List<Pt> {
        if (s.size < 2) return List(n) { s.firstOrNull() ?: Pt(0f, 0f) }
        val total = length(s)
        if (total == 0f) return List(n) { s.first() }
        val step = total / (n - 1)
        val out = ArrayList<Pt>(n).apply { add(s.first()) }
        var acc = 0f
        var i = 1
        var prev = s.first()
        while (out.size < n && i < s.size) {
            val cur = s[i]
            val d = hypot(cur.x - prev.x, cur.y - prev.y)
            if (acc + d >= step && d > 0) {
                val t = (step - acc) / d
                val q = Pt(prev.x + t * (cur.x - prev.x), prev.y + t * (cur.y - prev.y))
                out += q; prev = q; acc = 0f
            } else { acc += d; prev = cur; i++ }
        }
        while (out.size < n) out += s.last()
        return out
    }

    private fun meanDistance(a: List<Pt>, b: List<Pt>) = a.zip(b).map { (p, q) -> hypot(p.x - q.x, p.y - q.y) }.average().toFloat()

    /** [loose] widens the tolerance, for writing from memory without the grey guide. */
    fun judge(drawn: List<Pt>, expected: List<Pt>, loose: Boolean = false): Verdict {
        val refLen = length(expected)
        val tol = if (loose) 150f else 120f
        if (refLen < 60f) {
            // A dot: anywhere near it, as a tap or a tiny stroke.
            val c = Pt(drawn.map { it.x }.average().toFloat(), drawn.map { it.y }.average().toFloat())
            return if (hypot(c.x - expected[0].x, c.y - expected[0].y) < tol * 0.9f && length(drawn) < 260f) Verdict.Ok else Verdict.Off
        }
        val len = length(drawn)
        if (len < refLen * 0.35f || len > refLen * 2.4f + 120f) return Verdict.Off
        val a = resample(drawn); val b = resample(expected)
        val forward = meanDistance(a, b)
        val backward = meanDistance(a.reversed(), b)
        return when {
            forward <= tol -> Verdict.Ok
            backward <= tol && backward < forward * 0.6f -> Verdict.Backwards
            else -> Verdict.Off
        }
    }

    /** How far, as a fraction of the box, a point is from the start of [s]. */
    fun startHint(s: List<Pt>) = s.first()

    @Suppress("unused") private fun unused() = sqrt(0f)
}

/** Leitner boxes: a card moves up a box each time it's written right and comes back after longer. */
@Serializable
data class Card(val char: String, val box: Int = 0, val due: Long = 0)

object Schedule {
    val INTERVALS = intArrayOf(0, 1, 2, 4, 8, 16, 32)
    const val NEW_PER_DAY = 5

    fun passed(c: Card, today: Long) = Card(c.char, (c.box + 1).coerceAtMost(INTERVALS.lastIndex), today + INTERVALS[(c.box + 1).coerceAtMost(INTERVALS.lastIndex)])
    fun failed(c: Card, today: Long) = Card(c.char, 1, today + 1)

    /** Today's session: what's due, then up to five characters you haven't met, in the deck's order. */
    fun session(deck: List<Glyph>, cards: Map<String, Card>, today: Long, newToday: Int): List<Pair<Glyph, Boolean>> {
        val due = deck.filter { g -> cards[g.char]?.let { it.box > 0 && it.due <= today } == true }.map { it to false }
        val fresh = deck.filter { it.char !in cards }.take((NEW_PER_DAY - newToday).coerceAtLeast(0)).map { it to true }
        return fresh + due
    }

    fun learned(deck: List<Glyph>, cards: Map<String, Card>) = deck.count { (cards[it.char]?.box ?: 0) >= 2 }
}

/** Characters that are easy to confuse, practised side by side. */
object LookAlikes {
    val GROUPS = listOf(
        listOf("シ", "ツ"), listOf("ソ", "ン"), listOf("ぬ", "め"), listOf("わ", "ね", "れ"), listOf("さ", "ち"), listOf("る", "ろ"), listOf("は", "ほ"),
        listOf("ب", "ت", "ث", "ن"), listOf("ج", "ح", "خ"), listOf("د", "ذ"), listOf("ر", "ز"), listOf("س", "ش"), listOf("ص", "ض"), listOf("ع", "غ"),
        listOf("人", "入", "八"), listOf("土", "士"), listOf("未", "末"), listOf("日", "目"), listOf("己", "已", "巳"), listOf("大", "太", "犬"), listOf("天", "夫"),
    )
}
