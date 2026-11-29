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
- 30-day archive by date. Works offline with what was last downloaded.
- Read-aloud voice: Google's Punjabi voice, or the app's own voice that runs on the phone without internet.

## The app's own voice

The offline voice is Meta's [MMS-TTS Punjabi](https://huggingface.co/facebook/mms-tts-pan) model, converted to ONNX and published in the `voice-v1` release. It is licensed **CC BY-NC 4.0** (non-commercial use only). It runs with [ONNX Runtime](https://onnxruntime.ai/) (MIT).

## Recommendations

👍 / 👎 on cards, headlines and stories move similar news up or down (shared words with liked/disliked stories, plus paper, section and headline words; newer votes count more). Plain word matching, offline.

## Building

Plain Android SDK (no AndroidX), Java 17, Android Gradle Plugin 8.5, Gradle 8.7.

```
gradle assembleFamilyDebug
```

Flavors: `family` (full reader) and `share` (summaries only; full stories open on each paper's website).

Typeface: [Mukta Mahee](https://fonts.google.com/specimen/Mukta+Mahee) (SIL Open Font License). Icons follow Material Design icons (Apache 2.0).

Developed by Arpanjot.
