# Trace

Learn to write Arabic letters, Japanese kana and basic Chinese characters by hand on the Light Phone III. Watch the strokes, trace over the grey, then write from memory. Five new characters a day, plus the ones due for review, and then you're done.

<p align="center">
  <img src="screenshots/trace.png" width="240" alt="Tracing あ: the first stroke in white, the rest in grey">
  <img src="screenshots/arabic.png" width="240" alt="Tracing bāʼ, with its dot still to write">
  <img src="screenshots/lookalikes.png" width="240" alt="Look-alikes: シ and ツ side by side">
</p>

- **Four decks:** the 28 Arabic letters in their isolated form, Hiragana (71), Katakana (71), and about 150 basic Chinese characters with pinyin and meaning.
- **Watch, Trace, Recall:** the first character of a sitting is drawn for you in stroke order (**WATCH** replays any of them), then you write over its grey shape, then on an empty square. Each stroke is checked for place, shape and direction; a stroke drawn backwards is caught. Miss twice and the start of the next stroke is shown.
- **Daily, not endless:** five new characters per deck a day. Characters you write well come back after 1, 2, 4, 8, 16 and 32 days; ones you miss come back tomorrow.
- **Look-alikes:** pairs that are easy to confuse, written one after the other: シ and ツ, ソ and ン, ب ت ث ن, ج ح خ, 土 and 士, 未 and 末, and more.
- The scroll wheel steps through the strokes while watching, and pressing it moves on.

## Privacy

No account, no tracking, no analytics, no ads and no network access. Your progress stays on the phone. Permissions: vibration, for a tick on each stroke.

## Credits and licences

- Kana stroke data from [KanjiVG](https://kanjivg.tagaini.net) by Ulrich Apel, CC BY-SA 3.0. The derived data in `tool/src/main/assets/strokes.txt` is shared under the same licence.
- Chinese stroke data and readings from [Make Me a Hanzi](https://github.com/skishore/makemeahanzi), Arphic Public License (graphics) and LGPL (dictionary).
- Arabic stroke paths drawn for this tool.

Full licence texts are in `tool/src/main/assets/`. The code is MIT, see `LICENSE`.

## Build

This repo holds only the `tool/` module. Copy it into a checkout of [light-sdk](https://github.com/lightphone/light-sdk), replacing its `tool/`, then:

```sh
./gradlew :tool:testDebugUnitTest :tool:assembleRelease
```
