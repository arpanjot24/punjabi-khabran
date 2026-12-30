# ਪੰਜਾਬੀ ਖ਼ਬਰਾਂ (Punjabi Khabran)

A simple Android news app in Punjabi (Gurmukhi), made for older readers: big text, today's news ranked by importance, and a radio-style spoken bulletin (ਖ਼ਬਰਨਾਮਾ).

## Download

Get the latest APK from [Releases](https://github.com/arpanjot24/punjabi-khabran/releases/latest). The app checks this page once a day and offers updates itself (⚙ → ਨਵਾਂ ਵਰਜ਼ਨ ਦੇਖੋ).

## What it does

- Punjabi news from established papers and broadcasters; important English news translated into Punjabi.
- ਸੁਰਖ਼ੀਆਂ: today's headlines grouped country → Punjab → politics → world → science → sports.
- ਖ਼ਬਰਨਾਮਾ: a spoken bulletin of today's new stories, never repeating what was already heard or read, with pause/back/skip and background playback.
- Statements and opinion are labelled (ਬਿਆਨ, ਵਿਚਾਰ) rather than shown as fact.
- Akashvani Jalandhar's Punjabi bulletin and Punjab Television's latest video.
- 📺 ਟੀਵੀ (family version only): live Punjabi news channels (and Gurbani kirtan channels) as big buttons, played full screen. The list is found and tested again every 15 minutes from the public [iptv-org](https://github.com/iptv-org/iptv) playlists, so channels that stop disappear and new ones appear on their own; a built-in list works offline-first. These links are community-collected (some are channels' own servers, some third-party restreams), so the public `share` version does not include TV.
- ਨਾਲ-ਨਾਲ ਸਕ੍ਰੋਲ: while the voice reads a story, the sentence being read is marked yellow and the screen follows it (the list follows the ਖ਼ਬਰਨਾਮਾ story by story). A touch hands scrolling to the reader; it resumes 7 seconds after the finger is lifted. Switch it on/off with the button on a story or in ⚙.
- 30-day archive by date. Works offline with what was last downloaded.
- Read-aloud voice: Google's Punjabi voice, or the app's own voice that runs on the phone without internet.

## The app's own voice

The offline voice is Meta's [MMS-TTS Punjabi](https://huggingface.co/facebook/mms-tts-pan) model, converted to ONNX and published in the `voice-v1` release. It is licensed **CC BY-NC 4.0** (non-commercial use only). It runs with [ONNX Runtime](https://onnxruntime.ai/) (MIT).

## Recommendations

👍 / 👎 on cards, headlines and stories move similar news up or down (shared words with liked/disliked stories, plus paper, section and headline words; newer votes count more). Plain word matching, offline.

## Building

Plain Android SDK, Java 17, Android Gradle Plugin 8.5, Gradle 8.7. The only AndroidX code is Google's Media3 player, used by the live-TV screen.

```
gradle assembleFamilyDebug
```

Flavors: `family` (full reader) and `share` (summaries only; full stories open on each paper's website).

Typefaces: [Mukta Mahee](https://fonts.google.com/specimen/Mukta+Mahee), and for the other looks (⚙ → Look) [Noto Serif Gurmukhi](https://fonts.google.com/noto/specimen/Noto+Serif+Gurmukhi), [Baloo Paaji 2](https://fonts.google.com/specimen/Baloo+Paaji+2) and [Anek Gurmukhi](https://fonts.google.com/specimen/Anek+Gurmukhi), all under the SIL Open Font License. Icons follow Material Design icons (Apache 2.0).

Developed by Arpanjot.
