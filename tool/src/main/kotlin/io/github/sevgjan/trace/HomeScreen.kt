package io.github.sevgjan.trace

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable

@InitialScreen
class HomeScreen(private val sealed: SealedLightActivity) : SimpleLightScreen<Unit>(sealed) {
    private val store by lazy { TraceStore(lightContext.dataStore) }
    private val glyphs by lazy { Glyph.parse(String(lightContext.readAsset("strokes.txt"))) }

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val cards by store.cards.collectAsState(initial = emptyMap())
        val today = remember { store.today() }
        LightTheme(colors = themeColors) {
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                LightTopBar(center = LightTopBarCenter.Text("Trace"))
                Column(Modifier.weight(1f).padding(horizontal = 1f.gridUnitsAsDp())) {
                    Deck.entries.forEach { d ->
                        val deck = glyphs.filter { it.deck == d }
                        val due = deck.count { g -> cards[g.char]?.let { it.box > 0 && it.due <= today } == true }
                        val learned = Schedule.learned(deck, cards)
                        Row(Modifier.fillMaxWidth().lightClickable { navigateTo(screenFactory = { LessonScreen(it, sealed, store, d, deck) }) }.padding(vertical = 0.8f.gridUnitsAsDp())) {
                            Column(Modifier.weight(1f)) {
                                LightText(text = d.label, variant = LightTextVariant.Subheading)
                                LightText(text = d.blurb, variant = LightTextVariant.Fine, lighten = true)
                            }
                            Column {
                                LightText(text = "$learned of ${deck.size}", variant = LightTextVariant.Copy)
                                if (due > 0) LightText(text = "$due due", variant = LightTextVariant.Fine)
                            }
                        }
                    }
                }
                LightBottomBar(listOf(LightBarButton.Text(text = "LOOK-ALIKES", onClick = { navigateTo(screenFactory = { LookAlikeScreen(it, sealed, glyphs) }) })))
            }
        }
    }
}
