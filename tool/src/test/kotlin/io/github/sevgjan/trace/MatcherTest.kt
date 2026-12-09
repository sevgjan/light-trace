package io.github.sevgjan.trace

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MatcherTest {
    private val glyphs = Glyph.parse(File("src/main/assets/strokes.txt").readText())

    @Test
    fun everyDeckIsThereWithStrokes() {
        val byDeck = glyphs.groupBy { it.deck }
        assertEquals(28, byDeck[Deck.Arabic]?.size)
        assertTrue((byDeck[Deck.Hiragana]?.size ?: 0) >= 46)
        assertTrue((byDeck[Deck.Hanzi]?.size ?: 0) >= 140)
        assertTrue(glyphs.all { g -> g.strokes.isNotEmpty() && g.strokes.all { it.isNotEmpty() } })
        val shi = glyphs.first { it.char == "シ" }
        assertEquals(3, shi.strokes.size)
        assertEquals("shi", shi.reading)
    }

    @Test
    fun theReferenceStrokeMatchesItself() {
        for (g in glyphs) for (s in g.strokes) assertEquals(Matcher.Verdict.Ok, Matcher.judge(s, s), g.char)
    }

    @Test
    fun aWobblyCopyStillMatchesButAReversedOneIsCaught() {
        val stroke = glyphs.first { it.char == "人" }.strokes[0]
        val wobbly = stroke.mapIndexed { i, p -> Pt(p.x + if (i % 2 == 0) 25f else -25f, p.y + 18f) }
        assertEquals(Matcher.Verdict.Ok, Matcher.judge(wobbly, stroke))
        assertEquals(Matcher.Verdict.Backwards, Matcher.judge(stroke.reversed(), stroke))
        val elsewhere = stroke.map { Pt(1000 - it.x, it.y) }
        assertEquals(Matcher.Verdict.Off, Matcher.judge(elsewhere, stroke))
    }

    @Test
    fun dotsOnlyNeedToLandInPlace() {
        val ba = glyphs.first { it.char == "ب" }
        assertEquals(Matcher.Verdict.Ok, Matcher.judge(listOf(Pt(520f, 790f)), ba.strokes[1]))
        assertEquals(Matcher.Verdict.Off, Matcher.judge(listOf(Pt(500f, 300f)), ba.strokes[1]))
    }

    @Test
    fun scheduleIntroducesFiveAndBringsCardsBack() {
        val deck = glyphs.filter { it.deck == Deck.Hiragana }
        val s = Schedule.session(deck, emptyMap(), today = 100, newToday = 0)
        assertEquals(5, s.size)
        assertTrue(s.all { it.second })
        val passed = Schedule.passed(Card("あ"), 100)
        assertEquals(1, passed.box); assertEquals(101, passed.due)
        val again = Schedule.session(deck, mapOf("あ" to passed), today = 101, newToday = 5)
        assertEquals(listOf("あ"), again.map { it.first.char })
        assertTrue(LookAlikes.GROUPS.flatten().all { c -> glyphs.any { it.char == c } }, "look-alike characters missing from data")
    }
}
