package io.github.sevgjan.trace

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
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
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Twins side by side: write each one from memory, so the difference sticks. */
class LookAlikeScreen(sealed: SealedLightActivity, private val activity: SealedLightActivity, all: List<Glyph>) : SimpleLightScreen<Unit>(sealed) {
    private val groups = LookAlikes.GROUPS.map { g -> g.mapNotNull { c -> all.firstOrNull { it.char == c } } }.filter { it.size > 1 }
    private val scope = MainScope()
    private var gi by mutableIntStateOf(0)
    private var ci by mutableIntStateOf(0)
    private var done by mutableIntStateOf(0)
    private var hint by mutableStateOf<Int?>(null)
    private var misses by mutableIntStateOf(0)
    private var note by mutableStateOf<String?>(null)

    override fun onScreenDestroy() { scope.cancel() }

    private fun reset() { done = 0; hint = null; misses = 0; note = null }

    private fun onStroke(pts: List<Pt>) {
        val g = groups[gi][ci]
        if (done >= g.strokes.size) return
        if (Matcher.judge(pts, g.strokes[done], loose = true) == Matcher.Verdict.Ok) {
            done++; hint = null; activity.vibrator.click()
            if (done == g.strokes.size) {
                note = "good"
                scope.launch { delay(700); if (ci + 1 < groups[gi].size) ci++ else { ci = 0; gi = (gi + 1) % groups.size }; reset() }
            }
        } else { misses++; note = "not quite"; if (misses >= 2) hint = done }
    }

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val group = groups[gi]
        val g = group[ci]
        LightTheme(colors = themeColors) {
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                LightTopBar(leftButton = LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = { goBack(Unit) }), center = LightTopBarCenter.TwoLineDetail("Look-alikes", "${gi + 1} of ${groups.size}"))
                Row(Modifier.fillMaxWidth().padding(horizontal = 2f.gridUnitsAsDp()), horizontalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp(), Alignment.CenterHorizontally)) {
                    group.forEachIndexed { i, x ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.width(4.5f.gridUnitsAsDp())) { Pad(x, x.strokes.size, guide = false, hint = null, animate = null, onStroke = {}) }
                            LightText(text = x.reading, variant = LightTextVariant.Fine, lighten = i != ci)
                        }
                    }
                }
                LightText(text = note ?: "Write “${g.reading}”" + if (g.meaning.isNotBlank()) " (${g.meaning})" else "", variant = LightTextVariant.Copy, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 0.4f.gridUnitsAsDp()))
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 2.5f.gridUnitsAsDp(), vertical = 0.4f.gridUnitsAsDp()), contentAlignment = Alignment.Center) {
                    Pad(g, done, guide = false, hint = hint, animate = null, onStroke = ::onStroke)
                }
                LightBottomBar(listOf(
                    LightBarButton.Text(text = "HINT", onClick = { hint = done }),
                    LightBarButton.Text(text = "NEXT SET", onClick = { gi = (gi + 1) % groups.size; ci = 0; reset() }),
                ))
            }
        }
    }
}
