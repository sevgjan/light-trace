package io.github.sevgjan.trace

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.thelightphone.sdk.LightVibrationWaveform
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.vibrationAmplitudesOf
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

enum class Step(val label: String, val tell: String) {
    Watch("watch", "Watch the strokes in order"),
    Trace("trace", "Write over the grey, stroke by stroke"),
    Recall("recall", "Now from memory"),
}

private val MISS = LightVibrationWaveform(listOf(60, 70, 60).map { it.milliseconds }, vibrationAmplitudesOf(200, 0, 200))

/**
 * One sitting: new characters are watched, traced, then written from memory; characters that are
 * due come back from memory only. When the list is done, so are you, until tomorrow.
 */
class LessonScreen(
    sealed: SealedLightActivity,
    private val activity: SealedLightActivity,
    private val store: TraceStore,
    private val deck: Deck,
    private val glyphs: List<Glyph>,
) : SimpleLightScreen<Unit>(sealed) {
    private val scope = kotlinx.coroutines.MainScope()
    private var queue by mutableStateOf<List<Pair<Glyph, Boolean>>>(emptyList())
    private var loaded by mutableStateOf(false)
    private var idx by mutableIntStateOf(0)
    private var step by mutableStateOf(Step.Watch)
    private var done by mutableIntStateOf(0)
    private var misses by mutableIntStateOf(0)
    private var failed by mutableStateOf(false)
    private var hint by mutableStateOf<Int?>(null)
    private var note by mutableStateOf<String?>(null)
    private var anim by mutableFloatStateOf(0f)
    private var animRun by mutableIntStateOf(0)
    private var passedCount by mutableIntStateOf(0)

    init {
        scope.launch {
            val cards = store.cards.first()
            queue = Schedule.session(glyphs, cards, store.today(), store.newToday(deck))
            loaded = true
            startCard()
        }
    }

    override fun onScreenDestroy() { scope.cancel() }

    private val current get() = queue.getOrNull(idx)

    private fun startCard() {
        val c = current ?: return
        step = if (c.second) Step.Watch else Step.Recall
        done = 0; misses = 0; failed = false; hint = null; note = null
        // Only the first character draws itself; after that the whole character is shown, and WATCH replays it.
        if (step == Step.Watch) { if (idx == 0) animRun = kotlin.math.abs(animRun) + 1 else anim = 1f }
    }

    private fun nextStep() {
        when (step) {
            Step.Watch -> { step = Step.Trace; done = 0; misses = 0; hint = null; note = null }
            Step.Trace -> { step = Step.Recall; done = 0; misses = 0; hint = null; note = null }
            Step.Recall -> finishCard()
        }
    }

    private fun finishCard() {
        val (g, isNew) = current ?: return
        scope.launch {
            val today = store.today()
            val cards = store.cards.first()
            val card = cards[g.char] ?: Card(g.char)
            store.record(deck, if (failed) Schedule.failed(card, today) else Schedule.passed(card, today), isNew)
            if (!failed) passedCount++
            idx++
            startCard()
        }
    }

    private fun onStroke(pts: List<Pt>) {
        val g = current?.first ?: return
        if (step == Step.Watch) { nextStep(); return }
        if (done >= g.strokes.size) return
        when (Matcher.judge(pts, g.strokes[done], loose = step == Step.Recall)) {
            Matcher.Verdict.Ok -> {
                done++; misses = 0; hint = null; note = null
                activity.vibrator.click()
                if (done == g.strokes.size) {
                    note = if (step == Step.Recall) (if (failed) "there it is" else "good") else "good, now from memory"
                    scope.launch { delay(750); nextStep() }
                }
            }
            Matcher.Verdict.Backwards -> miss("the other way round")
            Matcher.Verdict.Off -> miss(null)
        }
    }

    private fun miss(text: String?) {
        misses++
        activity.vibrator.vibrate(MISS, com.thelightphone.sdk.LightVibrationUsage.Touch)
        note = text ?: if (misses >= 2) "start at the dot" else "not quite"
        if (step == Step.Trace && misses >= 2) hint = done
        if (step == Step.Recall && misses >= 3) { hint = done; failed = true }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val t = WheelKeys.turn(keyCode)
        when {
            t != 0 && step == Step.Watch -> { anim = ((anim * (current?.first?.strokes?.size ?: 1)).toInt() + t).coerceAtLeast(0).toFloat() / (current?.first?.strokes?.size ?: 1); animRun = -(kotlin.math.abs(animRun) + 1) }
            WheelKeys.isPress(keyCode) -> if (event.repeatCount == 0) nextStep()
            t != 0 -> Unit
            else -> return false
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean = WheelKeys.isWheel(keyCode)

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val run = animRun
        LaunchedEffect(run) {
            if (run <= 0 || step != Step.Watch) return@LaunchedEffect
            val g = current?.first ?: return@LaunchedEffect
            val ms = g.strokes.size * 650L
            val start = System.nanoTime()
            anim = 0f
            while (anim < 1f) withFrameNanos { anim = ((it - start) / 1e6f / ms).coerceIn(0f, 1f) }
        }
        val c = current
        LightTheme(colors = themeColors) {
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = { goBack(Unit) }),
                    center = LightTopBarCenter.TwoLineDetail(deck.label, if (c != null) "${idx + 1} of ${queue.size} · ${step.label}" else ""),
                )
                if (!loaded) return@Column
                if (c == null) {
                    Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        LightText(text = "Done for today", variant = LightTextVariant.Heading)
                        LightText(text = if (queue.isEmpty()) "nothing due; new characters come tomorrow" else "$passedCount of ${queue.size} written well", variant = LightTextVariant.Copy, lighten = true, align = TextAlign.Center)
                    }
                    LightBottomBar(listOf(LightBarButton.Text(text = "BACK", onClick = { goBack(Unit) })))
                    return@Column
                }
                val g = c.first
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    LightText(text = listOf(g.reading, g.meaning).filter { it.isNotBlank() }.joinToString(" · "), variant = LightTextVariant.Subheading)
                    LightText(text = note ?: step.tell, variant = LightTextVariant.Fine, lighten = note == null)
                }
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 2f.gridUnitsAsDp(), vertical = 0.5f.gridUnitsAsDp()), contentAlignment = Alignment.Center) {
                    Pad(g, done, guide = step == Step.Trace, hint = hint, animate = if (step == Step.Watch) anim else null, onStroke = ::onStroke)
                }
                LightBottomBar(
                    listOf(
                        LightBarButton.Text(text = "WATCH", onClick = { step = Step.Watch; animRun = kotlin.math.abs(animRun) + 1 }),
                        LightBarButton.Text(text = "HINT", onClick = { if (step != Step.Watch) { hint = done; if (step == Step.Recall) failed = true } }),
                        LightBarButton.Text(text = if (step == Step.Recall) "SKIP" else "NEXT", onClick = { if (step == Step.Recall) { failed = true; finishCard() } else nextStep() }),
                    ),
                )
            }
        }
    }
}
