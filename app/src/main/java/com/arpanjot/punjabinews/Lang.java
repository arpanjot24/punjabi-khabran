package com.arpanjot.punjabinews;

import java.util.HashMap;
import java.util.Map;

/**
 * The app's own words in English, for the English mode (⚙ → English). Keys are the Punjabi texts as they appear
 * in the code; Ui.L() looks them up. News itself is not here: it comes in English from the English papers, or is
 * translated (see Translator.toEnglish).
 */
final class Lang {
    private Lang() {}

    static final Map<String, String> EN = new HashMap<>();

    private static void p(String... kv) { for (int i = 0; i + 1 < kv.length; i += 2) EN.put(kv[i], kv[i + 1]); }

    static {
        // ---- tabs, top bar
        p("🗣 ਬਹਿਸਾਂ", "🗣 Debates", "📋 ਸੁਰਖ਼ੀਆਂ", "📋 Headlines", "⭐ ਅਹਿਮ", "⭐ Top", "ਲੇਖ", "Opinion",
          "🔬 ਵਿਗਿਆਨ", "🔬 Science", "ਮੁੱਖ ਖ਼ਬਰਾਂ", "Main news", "ਪੰਜਾਬ", "Punjab", "ਦੇਸ਼", "India", "ਦੁਨੀਆ", "World",
          "ਖੇਡਾਂ", "Sports", "📅 ਪੁਰਾਣੀਆਂ", "📅 Earlier", "📺 ਟੀਵੀ", "📺 TV", "ਅੱਖਰ", "Text", "ਰਫ਼ਤਾਰ", "Speed",
          "ਰਫ਼ਤਾਰ\n", "Speed\n", "ਸੈਟਿੰਗਾਂ", "Settings",
          "ਅੱਖਰ ਤੇ ਆਵਾਜ਼", "Text and voice", "ਐਪ ਦਾ ਨਵਾਂ ਰੂਪ", "The app's new look", "ਬੰਦ", "Off",
          "ਖ਼ਬਰਾਂ ਇਕੱਠੀਆਂ ਹੋ ਰਹੀਆਂ ਹਨ…", "Gathering the news…", "ਸਵੇਰ ਦਾ ਖ਼ਬਰਨਾਮਾ", "Morning bulletin",
          "ਅੱਜ ਦਾ ਖ਼ਬਰਨਾਮਾ ਤਿਆਰ ਹੈ", "Today's bulletin is ready", "ਸੁਣਨ ਲਈ ਇੱਥੇ ਦਬਾਓ", "Tap here to listen",
          "ਬੰਦ · ਚੁਣੋ ਕਿਸ ਵੇਲੇ ਯਾਦ ਕਰਾਈਏ", "Off · choose when to be reminded",
          "• Aa: ਅੱਖਰ ਵੱਡੇ-ਛੋਟੇ, ਪੜ੍ਹਨ ਦੀ ਰਫ਼ਤਾਰ ਤੇ ਭਾਸ਼ਾ।\n\n• ⋮: ਲਾਈਵ ਟੀਵੀ ਤੇ ਸੈਟਿੰਗਾਂ।\n\n• ਉੱਪਰ ਵੱਡਾ ਕਾਰਡ: ਅੱਜ ਦਾ ਖ਼ਬਰਨਾਮਾ ਸੁਣੋ।\n\n• 👍 👎: ਪੂਰੀ ਖ਼ਬਰ ਖੋਲ੍ਹ ਕੇ, ਸੁਣੋ ਵਾਲੇ ਬਟਨ ਦੇ ਹੇਠਾਂ।",
          "• Aa: letter size, reading speed and language.\n\n• ⋮: live TV and settings.\n\n• The big card at the top: listen to today's bulletin.\n\n• 👍 👎: open the full story; they are under the listen button.",
          "• ਖੱਬੇ ਪਾਸੇ ਦੀ ਸੂਚੀ: ਸਾਰੇ ਹਿੱਸੇ, ਅੱਖਰਾਂ ਦਾ ਆਕਾਰ (Aa) ਤੇ ਸੈਟਿੰਗਾਂ। ਰਿਮੋਟ ਦਾ ← ਬਟਨ ਉੱਥੇ ਲੈ ਜਾਂਦਾ ਹੈ।\n\n• ਰਿਮੋਟ ਦਾ ▶⏸ ਬਟਨ ਖ਼ਬਰਨਾਮਾ ਸ਼ੁਰੂ ਕਰਦਾ ਹੈ।\n\n• ਪਿੱਛੇ ਵਾਲਾ ਬਟਨ ਪਹਿਲਾਂ ਖੱਬੀ ਸੂਚੀ ਤੇ ਲੈ ਜਾਂਦਾ ਹੈ।",
          "• The list on the left: every section, letter size (Aa) and settings. The remote's ← button takes you there.\n\n• The remote's ▶⏸ button starts the bulletin.\n\n• The Back button first takes you to the list on the left.",
          "ਘਰ", "Home", "ਭਾਸ਼ਾ", "Language",
          "ਖ਼ਬਰਾਂ ਇਸ ਆਕਾਰ ਦੇ ਅੱਖਰਾਂ ਵਿੱਚ ਦਿਸਣਗੀਆਂ", "The news will look this size");
        // ---- list
        p("🎁 ਮੁਫ਼ਤ ਸਹੂਲਤਾਂ ਦੇ ਐਲਾਨ", "🎁 Freebie announcements",
          "ਸਰਕਾਰਾਂ ਅਤੇ ਪਾਰਟੀਆਂ ਦੀਆਂ ਮੁਫ਼ਤ ਚੀਜ਼ਾਂ ਦੀਆਂ ਘੋਸ਼ਣਾਵਾਂ", "Free things promised by governments and parties",
          "ਬਿਆਨ", "Statement", "ਵਿਚਾਰ", "Opinion", " · ਅਹਿਮੀਅਤ ਦੇ ਹਿਸਾਬ ਨਾਲ", " · by importance",
          "ਅੱਜ ਦੀਆਂ ", "Today's ", " ਸਭ ਤੋਂ ਅਹਿਮ ਖ਼ਬਰਾਂ", " most important stories",
          "📅  ਪੁਰਾਣੀਆਂ ਖ਼ਬਰਾਂ  ·  ਤਰੀਕ ਅਨੁਸਾਰ", "📅  Earlier news  ·  by date",
          "ਬਾਕੀ ", "", " ਬਹਿਸ", " debate", " ਬਹਿਸਾਂ", " debates", " ਖ਼ਬਰ", " story", " ਖ਼ਬਰਾਂ", " stories",
          "ਤੁਹਾਡਾ ਅੱਜ ਦਾ ਦਿਨ ਚੰਗਾ ਬੀਤੇ।", "Have a good day.", "ਅਹਿਮ ਖ਼ਬਰਾਂ", "Top news",
          "ਦਿਨ ਵਿੱਚ ਕੁਝ ਵਾਰ ਸਭ ਤੋਂ ਦਿਲਚਸਪ ਨਵੀਂ ਖ਼ਬਰ", "A few times a day, the most interesting new story",
          "ਖ਼ਬਰਾਂ ਦੀਆਂ ਸੂਚਨਾਵਾਂ", "News notifications", "ਦਿਨ ਵਿੱਚ 4 ਵਾਰ ਤੱਕ, ਰਾਤ ਨੂੰ ਨਹੀਂ", "Up to 4 a day, not at night",
          "ਸੁਤੰਤਰ ਪੱਤਰਕਾਰ", "Independent journalist", "ਸਾਰੀਆਂ", "All", "ਚੈਨਲ ਚੁਣੋ · + ਆਪਣਾ ਚੈਨਲ ਜੋੜੋ", "Choose channels · + add your own",
          " ਬੰਦ", " off", "ਬਹਿਸਾਂ ਦੇ ਚੈਨਲ", "Debate channels", "ਠੀਕ ਹੈ", "OK",
          "🦴 ਰੀੜ੍ਹ ਵਾਲੇ", "🦴 Spine", "ਵਿਕੇ ਹੋਏ ਚੈਨਲ", "Sold-out channels", "ਬਿਨਾਂ ਲੇਬਲ", "No label", " · ਸਾਰੇ ਬੰਦ / ਚਾਲੂ", " · all off / on",
          " ਵਾਰ ਵੇਖੀ", " views",
          " ਘੰਟਾ ", " hr ", " ਘੰਟੇ ", " hrs ", " ਹੋਰ ਅਖ਼ਬਾਰ", " more papers",
          "  ·  ਤੁਹਾਡੀ ਪਸੰਦ", "  ·  for you", "ਤੁਹਾਡੀ ਪਸੰਦ", "Your likes",
          "ਅਜਿਹੀਆਂ ਖ਼ਬਰਾਂ ਹੁਣ ਉੱਪਰ ਆਉਣਗੀਆਂ।", "Stories like this will now come higher.",
          "ਅਜਿਹੀਆਂ ਖ਼ਬਰਾਂ ਹੁਣ ਹੇਠਾਂ ਜਾਣਗੀਆਂ।", "Stories like this will now go lower.",
          "ਅੱਖਰ ਇਸ ਤੋਂ ਛੋਟੇ ਨਹੀਂ ਹੋ ਸਕਦੇ", "Text can't get smaller", "ਅੱਖਰ ਇਸ ਤੋਂ ਵੱਡੇ ਨਹੀਂ ਹੋ ਸਕਦੇ", "Text can't get bigger",
          "ਆਵਾਜ਼ ਇਸ ਤੋਂ ਹੌਲੀ ਨਹੀਂ ਹੋ ਸਕਦੀ", "The voice can't go slower", "ਆਵਾਜ਼ ਇਸ ਤੋਂ ਤੇਜ਼ ਨਹੀਂ ਹੋ ਸਕਦੀ", "The voice can't go faster");
        // ---- ਖ਼ਬਰਨਾਮਾ (bulletin)
        p("▶ ਖ਼ਬਰਨਾਮਾ ਸੁਣੋ", "▶ Listen to the bulletin", "  ·  ਰੁਕਿਆ ਹੋਇਆ", "  ·  paused",
          "✓  ਅੱਜ ਦੀਆਂ ਸਾਰੀਆਂ ਖ਼ਬਰਾਂ ਸੁਣ ਲਈਆਂ\nਨਵੀਆਂ ਖ਼ਬਰਾਂ ਆਉਣ ਤੇ ਖ਼ਬਰਨਾਮਾ ਫਿਰ ਬਣੇਗਾ", "✓  You've heard all of today's news\nA new bulletin comes with new stories",
          "  ·  ਖ਼ਬਰ ", "  ·  story ", "⏸  ਰੁਕਿਆ ਹੋਇਆ", "⏸  Paused", "⏹  ਖ਼ਬਰਨਾਮਾ ਬੰਦ ਕਰੋ", "⏹  Stop the bulletin",
          "ਅੱਜ ਦਾ ਖ਼ਬਰਨਾਮਾ ਸੁਣੋ", "Listen to today's bulletin", "  ·  ਲਗਭਗ ", "  ·  about ", " ਮਿੰਟ", " min",
          "ਛੋਟਾ ਖ਼ਬਰਨਾਮਾ", "Short bulletin", "ਵਿਸਥਾਰ ਵਾਲਾ", "Detailed",
          "ਵਿਸਥਾਰ ਵਾਲਾ ਖ਼ਬਰਨਾਮਾ: ਘੱਟ ਖ਼ਬਰਾਂ, ਹਰ ਖ਼ਬਰ ਦੀ ਪੂਰੀ ਤਸਵੀਰ।", "Detailed bulletin: fewer stories, the full picture of each.",
          "ਛੋਟਾ ਖ਼ਬਰਨਾਮਾ: ਹਰ ਖ਼ਬਰ ਦੀ ਸੁਰਖ਼ੀ ਤੇ ਇੱਕ-ਦੋ ਗੱਲਾਂ।", "Short bulletin: each story's headline and a point or two.",
          "ਅੱਜ ਦੀਆਂ ਸਾਰੀਆਂ ਖ਼ਬਰਾਂ ਤੁਸੀਂ ਸੁਣ ਜਾਂ ਪੜ੍ਹ ਚੁੱਕੇ ਹੋ", "You've already heard or read all of today's news",
          "🇮🇳 ਦੇਸ਼", "🇮🇳 India", "ਦੇਸ਼ ਦੀਆਂ ਅਹਿਮ ਖ਼ਬਰਾਂ", "the main news from India", "🗳 ਸਿਆਸਤ", "🗳 Politics",
          "ਸਿਆਸੀ ਹਲਚਲ", "politics", "🌍 ਦੁਨੀਆ", "🌍 World", "ਦੁਨੀਆ ਭਰ ਦੀਆਂ ਖ਼ਬਰਾਂ", "news from around the world",
          "ਵਿਗਿਆਨ ਦੀ ਦੁਨੀਆ ਤੋਂ", "from the world of science", "🏏 ਖੇਡਾਂ", "🏏 Sports", "ਖੇਡਾਂ ਦੀਆਂ ਖ਼ਬਰਾਂ", "sports",
          "🌼 ਚੰਗੀ ਖ਼ਬਰ", "🌼 Good news", "ਹੋਰ ਖ਼ਬਰਾਂ · ਖ਼ਬਰਨਾਮੇ ਵਿੱਚ ਨਹੀਂ", "More news · not in the bulletin",
          "✓ ਪਹਿਲਾਂ ਸੁਣੀਆਂ ਜਾਂ ਪੜ੍ਹੀਆਂ", "✓ Already heard or read", "ਪੰਜਾਬ ਦੀਆਂ ਖ਼ਬਰਾਂ", "the news from Punjab",
          "ਅਤੇ ਅਖ਼ੀਰ ਵਿੱਚ, ਇੱਕ ਚੰਗੀ ਖ਼ਬਰ।", "And finally, some good news.", "ਹੁਣ ", "Now, ", "ਸਭ ਤੋਂ ਪਹਿਲਾਂ ", "First, ",
          "ਹੁਣ ਤੱਕ ਦੀਆਂ ਨਵੀਆਂ ਖ਼ਬਰਾਂ ਇੰਨੀਆਂ ਹੀ ਸਨ। ਨਵੀਆਂ ਖ਼ਬਰਾਂ ਆਉਣ ਤੇ ਖ਼ਬਰਨਾਮਾ ਫਿਰ ਸੁਣੋ।", "That's all the new news for now. Listen again when new stories come in.",
          "ਇਹ ਸਨ ਅੱਜ ਦੀਆਂ ਖ਼ਬਰਾਂ। ਬਾਕੀ ਖ਼ਬਰਾਂ ਤੁਸੀਂ ਸੂਚੀ ਵਿੱਚ ਪੜ੍ਹ ਸਕਦੇ ਹੋ।", "That was today's news. You can read the rest in the list.",
          "ਖ਼ਬਰਨਾਮਾ ਸੁਣਨ ਲਈ ਧੰਨਵਾਦ। ਸਤ ਸ੍ਰੀ ਅਕਾਲ ਜੀ।", "Thank you for listening. Sat Sri Akal.",
          "ਸਤ ਸ੍ਰੀ ਅਕਾਲ ਜੀ। ਪੰਜਾਬੀ ਖ਼ਬਰਾਂ ਦੇ ਖ਼ਬਰਨਾਮੇ ਵਿੱਚ ਤੁਹਾਡਾ ਸੁਆਗਤ ਹੈ।", "Sat Sri Akal. Welcome to the Punjabi Khabran news bulletin.",
          "ਇਹ ਵਿਸਥਾਰ ਵਾਲਾ ਖ਼ਬਰਨਾਮਾ ਲਗਭਗ ", "This detailed bulletin is about ", " ਮਿੰਟ ਦਾ ਹੈ। ਹਰ ਖ਼ਬਰ ਦੀ ਪੂਰੀ ਤਸਵੀਰ।", " minutes long, with the full picture of each story.",
          "ਇਹ ਛੋਟਾ ਜਿਹਾ ਖ਼ਬਰਨਾਮਾ ਲਗਭਗ ", "This short bulletin is about ", " ਮਿੰਟ ਦਾ ਹੈ।", " minutes long.",
          "ਇਹ ਖ਼ਬਰਨਾਮਾ ਲਗਭਗ ", "This bulletin is about ",
          "ਹਰ ਨਵਾਂ ਦਿਨ ਨਵੀਂ ਉਮੀਦ ਲੈ ਕੇ ਆਉਂਦਾ ਹੈ। ਖ਼ੁਸ਼ ਰਹੋ, ਤੰਦਰੁਸਤ ਰਹੋ।", "Every new day brings new hope. Stay happy, stay healthy.",
          "ਛੋਟੀ ਜਿਹੀ ਮਦਦ ਵੀ ਕਿਸੇ ਦਾ ਦਿਨ ਬਦਲ ਸਕਦੀ ਹੈ। ਅੱਜ ਕਿਸੇ ਦੇ ਚਿਹਰੇ ਤੇ ਮੁਸਕਾਨ ਲਿਆਓ।", "Even a small kindness can change someone's day. Bring a smile to someone today.",
          "ਚੜ੍ਹਦੀ ਕਲਾ ਵਿੱਚ ਰਹੋ। ਹੌਸਲਾ ਹੀ ਸਭ ਤੋਂ ਵੱਡੀ ਤਾਕਤ ਹੈ।", "Stay in high spirits. Courage is the greatest strength.",
          "ਸਿਹਤ ਸਭ ਤੋਂ ਵੱਡਾ ਧਨ ਹੈ। ਥੋੜ੍ਹਾ ਤੁਰੋ, ਪਾਣੀ ਪੀਓ, ਅਤੇ ਆਪਣਿਆਂ ਨਾਲ ਗੱਲਾਂ ਕਰੋ।", "Health is the greatest wealth. Take a walk, drink water, and talk with your loved ones.",
          "ਮਿਹਨਤ ਦਾ ਫਲ ਹਮੇਸ਼ਾ ਮਿੱਠਾ ਹੁੰਦਾ ਹੈ। ਅੱਜ ਦਾ ਦਿਨ ਚੰਗਾ ਬੀਤੇ।", "Hard work always bears sweet fruit. Have a good day.",
          "ਮੁਸ਼ਕਲਾਂ ਆਉਂਦੀਆਂ ਹਨ ਤੇ ਲੰਘ ਜਾਂਦੀਆਂ ਹਨ। ਸਬਰ ਅਤੇ ਪਿਆਰ ਨਾਲ ਹਰ ਰਾਹ ਸੌਖਾ ਹੋ ਜਾਂਦਾ ਹੈ।", "Hard times come and go. With patience and love, every road gets easier.",
          "ਸ਼ੁਕਰਾਨਾ ਮਨ ਨੂੰ ਸ਼ਾਂਤ ਰੱਖਦਾ ਹੈ। ਜੋ ਹੈ, ਉਸ ਲਈ ਸ਼ੁਕਰਗੁਜ਼ਾਰ ਰਹੋ।", "Gratitude keeps the mind calm. Be thankful for what you have.",
          "ਇੱਕ", "one", "ਦੋ", "two", "ਤਿੰਨ", "three", "ਚਾਰ", "four", "ਪੰਜ", "five", "ਛੇ", "six", "ਸੱਤ", "seven",
          "ਅੱਠ", "eight", "ਨੌਂ", "nine", "ਦਸ", "ten", "ਗਿਆਰਾਂ", "eleven", "ਬਾਰਾਂ", "twelve");
        // ---- radio, video, TV
        p("📻 ਆਕਾਸ਼ਵਾਣੀ ਜਲੰਧਰ", "📻 Akashvani Jalandhar", "ਆਕਾਸ਼ਵਾਣੀ ਜਲੰਧਰ", "Akashvani Jalandhar",
          "⏸  ਆਕਾਸ਼ਵਾਣੀ · ਰੁਕਿਆ ਹੋਇਆ", "⏸  Akashvani · paused", "⏹  ਆਕਾਸ਼ਵਾਣੀ ਬੰਦ ਕਰੋ", "⏹  Stop Akashvani",
          "📻  ਆਕਾਸ਼ਵਾਣੀ ਜਲੰਧਰ · ਲੋਡ ਹੋ ਰਿਹਾ ਹੈ…", "📻  Akashvani Jalandhar · loading…",
          "📻  ਆਕਾਸ਼ਵਾਣੀ ਜਲੰਧਰ ਦੀਆਂ ਖ਼ਬਰਾਂ ਸੁਣੋ\n", "📻  Listen to Akashvani Jalandhar's news (Punjabi)\n",
          "  ·  ✓ ਸੁਣ ਲਈਆਂ", "  ·  ✓ heard", "  ·  ✓ ਸੁਣ ਲਈ", "  ·  ✓ heard",
          "ਆਕਾਸ਼ਵਾਣੀ ਦਾ ਖ਼ਬਰਨਾਮਾ ਨਹੀਂ ਮਿਲਿਆ। ਇੰਟਰਨੈੱਟ ਚੈੱਕ ਕਰੋ।", "Couldn't find Akashvani's bulletin. Check the internet.",
          "📺  ਪੰਜਾਬ ਟੈਲੀਵਿਜ਼ਨ · ਤਾਜ਼ਾ ਵੀਡੀਓ", "📺  Punjab Television · latest video", "📺 ਪੰਜਾਬ ਟੈਲੀਵਿਜ਼ਨ", "📺 Punjab Television",
          "ਪੰਜਾਬ ਟੈਲੀਵਿਜ਼ਨ", "Punjab Television", "ਤਾਜ਼ਾ ਵੀਡੀਓ", "Latest video", "ਵੀਡੀਓ ਲੋਡ ਹੋ ਰਹੀ ਹੈ…", "Loading the video…",
          "🌙  ਸਕਰੀਨ ਹਨੇਰੀ ਕਰੋ · ਸਿਰਫ਼ ਆਵਾਜ਼ ਸੁਣੋ", "🌙  Darken the screen · just listen", "YouTube ਵਿੱਚ ਖੋਲ੍ਹੋ", "Open in YouTube",
          "ਇਸ ਵੀਡੀਓ ਦੇ ਮੁੱਦੇ", "What this video is about",
          "ਵੀਡੀਓ ਵਿੱਚ ਕੀ ਕਿਹਾ ਗਿਆ, ਉਹ ਐਪ ਨਹੀਂ ਪੜ੍ਹ ਸਕਦੀ। ਹੇਠਾਂ ਇਨ੍ਹਾਂ ਮੁੱਦਿਆਂ ਬਾਰੇ ਅਖ਼ਬਾਰਾਂ ਦੀਆਂ ਲਿਖਤੀ ਖ਼ਬਰਾਂ ਹਨ।", "The app can't hear what is said in the video. Below are the papers' written stories on these matters.",
          "ਵੀਡੀਓ ਵਿੱਚ ਕੀ ਕਿਹਾ ਗਿਆ, ਉਹ ਐਪ ਨਹੀਂ ਪੜ੍ਹ ਸਕਦੀ। ਇਹ ਮੁੱਦੇ ਵੀਡੀਓ ਦੇ ਸਿਰਲੇਖ ਵਿੱਚੋਂ ਹਨ।", "The app can't hear what is said in the video. These matters are from its title.",
          "  ·  ਪੂਰੀ ਖ਼ਬਰ ›", "  ·  full story ›", "ਸਕਰੀਨ ਨੂੰ ਛੂਹੋ — ਰੌਸ਼ਨੀ ਵਾਪਸ ਆ ਜਾਵੇਗੀ", "Touch the screen to bring the light back",
          "ਇਹ ਵੀਡੀਓ ਐਪ ਵਿੱਚ ਨਹੀਂ ਚੱਲ ਸਕੀ। ਹੇਠਾਂ ਦਿੱਤੇ ਬਟਨ ਨਾਲ YouTube ਵਿੱਚ ਸੁਣੋ।", "This video can't play in the app. Use the button below to open it in YouTube.",
          "🔊 ਚੱਲ ਰਹੀ ਹੈ", "🔊 Playing", "⏸ ਰੁਕੀ ਹੋਈ ਹੈ", "⏸ Paused", "ਵੀਡੀਓ ਖ਼ਤਮ ਹੋਈ।", "The video has ended.",
          "ਲੋਡ ਹੋ ਰਹੀ ਹੈ…", "Loading…", "⏸  ਰੋਕੋ", "⏸  Pause", "▶  ਚਲਾਓ", "▶  Play", "‹ ਪਿੱਛੇ", "‹ Back",
          "📺 ਲਾਈਵ ਟੀਵੀ", "📺 Live TV", "ਲਾਈਵ ਟੀਵੀ", "Live TV", "ਚੈਨਲ ਚੈੱਕ ਹੋ ਰਹੇ ਹਨ…", "Checking the channels…",
          "ਚੈਨਲਾਂ ਦੀ ਸੂਚੀ ਤਾਜ਼ਾ ਹੋ ਗਈ", "Channel list updated", "ਪੰਜਾਬੀ ਖ਼ਬਰਾਂ ਦੇ ਚੈਨਲ", "Punjabi news channels",
          "ਹਿੰਦੀ ਖ਼ਬਰਾਂ ਦੇ ਚੈਨਲ", "Hindi news channels", "ਗੁਰਬਾਣੀ ਕੀਰਤਨ", "Gurbani kirtan",
          "ਟੀਵੀ ਦੀ ਆਵਾਜ਼", "TV sound", "ਆਵਾਜ਼ ਚੱਲ ਰਹੀ ਹੈ · ਤਸਵੀਰ ਲਈ ਦਬਾਓ", "Sound is playing · tap for the picture",
          "⏹ ਬੰਦ ਕਰੋ", "⏹ Stop", "🔊 ਸੁਣੋ", "🔊 Listen", "⏹ ਰੋਕੋ", "⏹ Stop", "ਇਹ ਚੈਨਲ ਹੁਣ ਨਹੀਂ ਚੱਲ ਰਿਹਾ।\nਪਿੱਛੇ ਜਾ ਕੇ ਕੋਈ ਹੋਰ ਚੈਨਲ ਚੁਣੋ।", "This channel isn't working right now.\nGo back and choose another one.",
          "ਛੋਟੀ ਖਿੜਕੀ ਬੰਦ ਹੈ", "The small window is switched off",
          "ਖ਼ਬਰਾਂ ਪੜ੍ਹਦਿਆਂ ਵੀਡੀਓ ਕੋਨੇ ਵਿੱਚ ਛੋਟੀ ਖਿੜਕੀ ਵਿੱਚ ਚੱਲਦੀ ਰਹੇ, ਇਸ ਲਈ ਫ਼ੋਨ ਦੀ ਸੈਟਿੰਗ ਵਿੱਚ ਇਹ ਚਾਲੂ ਕਰੋ:\n\n", "To keep the video playing in a small corner window while you read, switch this on in the phone's settings:\n\n",
          "ਸੈਟਿੰਗ ਖੋਲ੍ਹੋ → \"Picture-in-picture\" (ਜਾਂ \"ਹੋਰ ਇਜਾਜ਼ਤਾਂ\" ਵਿੱਚ) → ਚਾਲੂ।", "Open settings → \"Picture-in-picture\" (or under \"Other permissions\") → on.",
          "ਸੈਟਿੰਗ ਖੋਲ੍ਹੋ", "Open settings", "ਵੀਡੀਓ ਬੰਦ ਕਰੋ", "Close the video");
        // ---- debates
        p("🔴 ਹੁਣ ਟੀਵੀ ਤੇ ਲਾਈਵ", "🔴 Live on TV now", "ਬਹਿਸਾਂ ਲੱਭ ਰਹੇ ਹਾਂ…", "Finding debates…",
          "ਬਹਿਸਾਂ ਨਹੀਂ ਮਿਲੀਆਂ। ਇੰਟਰਨੈੱਟ ਚੈੱਕ ਕਰਕੇ ਖਿੱਚ ਕੇ ਤਾਜ਼ਾ ਕਰੋ।", "No debates found. Check the internet and pull down to refresh.",
          "✓ ਵੇਖ ਲਈ", "✓ Watched", "▶ ਵੇਖੋ", "▶ Watch", "+  ਆਪਣਾ ਚੈਨਲ ਜੋੜੋ", "+  Add your own channel",
          "  ·  ਤੁਹਾਡੇ ", "  ·  your ", " ਚੈਨਲ", " channels",
          "YouTube ਚੈਨਲ ਦਾ ਲਿੰਕ ਜਾਂ @ਨਾਂ ਲਿਖੋ (ਜਿਵੇਂ @PTCNews)। ਉਸ ਦੀਆਂ ਵੀਡੀਓ ਬਹਿਸਾਂ ਵਿੱਚ ਆਉਣਗੀਆਂ, ", "Type a YouTube channel's link or @name (like @PTCNews). Its videos will come into Debates, ",
          "ਅਤੇ 👍 / 👎 ਨਾਲ ਐਪ ਸਿੱਖੇਗੀ ਕਿ ਤੁਹਾਨੂੰ ਕੀ ਪਸੰਦ ਹੈ।", "and with 👍 / 👎 the app learns what you like.",
          "@ਚੈਨਲ ਜਾਂ youtube.com/…", "@channel or youtube.com/…", "  (ਹਟਾਓ)", "  (remove)", "ਆਪਣੇ ਚੈਨਲ", "Your channels",
          "ਜੋੜੋ", "Add", "ਚੈਨਲ ਲੱਭ ਰਹੇ ਹਾਂ…", "Finding the channel…", " ਜੋੜ ਦਿੱਤਾ।", " added.",
          "ਇਹ ਚੈਨਲ ਨਹੀਂ ਮਿਲਿਆ। ਲਿੰਕ ਜਾਂ @ਨਾਂ ਚੈੱਕ ਕਰੋ।", "Channel not found. Check the link or @name.", "ਬੰਦ ਕਰੋ", "Close",
          " · ਹੁਣ ਲਾਈਵ ਵੇਖੋ", " · watch live now", "ਇਸ ਚੈਨਲ ਦੀ ਲਾਈਵ ਧਾਰਾ ਹਾਲੇ ਨਹੀਂ ਮਿਲੀ। ਟੀਵੀ ਸੂਚੀ ਖੋਲ੍ਹ ਰਹੇ ਹਾਂ।", "This channel's live stream isn't available yet. Opening the TV list.",
          "ਹੁਣ ਲਾਈਵ", "Live now", "ਹਿੰਦੀ", "Hindi", "ਪੰਜਾਬੀ", "Punjabi", " ਵਜੇ", "", "ਸਵੇਰੇ", "Morning", "ਦੁਪਹਿਰ", "Afternoon",
          "ਸ਼ਾਮ", "Evening", "ਰਾਤ", "Night", "ਤੁਹਾਡਾ ਚੈਨਲ", "Your channel", "ਖ਼ਬਰਾਂ ਦਾ ਪ੍ਰਾਈਮ ਟਾਈਮ", "Khabran Da Prime Time",
          "ਵਿਚਾਰ ਤਕਰਾਰ", "Vichar Taqrar", "ਬਹਿਸ ਤੇ ਖ਼ਾਸ ਗੱਲਬਾਤ", "Debates and interviews", "ਬਹਿਸ", "Debate",
          "Halla Bol (ਹੱਲਾ ਬੋਲ)", "Halla Bol", "Khabardar (ਖ਼ਬਰਦਾਰ)", "Khabardar", "Taal Thok Ke (ਤਾਲ ਠੋਕ ਕੇ)", "Taal Thok Ke",
          "Aaj Ki Baat (ਰਜਤ ਸ਼ਰਮਾ)", "Aaj Ki Baat (Rajat Sharma)", "Aar Paar (ਆਰ ਪਾਰ)", "Aar Paar",
          "Seedha Sawal (ਸੀਧਾ ਸਵਾਲ)", "Seedha Sawal", "Rashtravad (ਰਾਸ਼ਟਰਵਾਦ)", "Rashtravad", "Brahmastra (ਬ੍ਰਹਮਾਸਤਰ)", "Brahmastra");
        // ---- story screen
        p("ਹੋਰ ਅਖ਼ਬਾਰਾਂ ਤੋਂ:", "From other papers:", "ਹੋਰ ਅਖ਼ਬਾਰਾਂ ਮੁਤਾਬਕ, ", "Other papers add: ");
        p("ਇਸ ਵੇਲੇ ਖ਼ਬਰ ਦਾ ਪਾਠ ਨਹੀਂ ਮਿਲਿਆ। ਇੰਟਰਨੈੱਟ ਚੈੱਕ ਕਰਕੇ ਖ਼ਬਰ ਮੁੜ ਖੋਲ੍ਹੋ।", "Couldn't get the story's text just now. Check the internet and open it again.");
        p("💰 ਪੈਸਾ", "💰 Money", "👛 ਤੁਹਾਡੀ ਜੇਬ · ਭਾਅ, ਟੈਕਸ, ਕਰਜ਼ੇ, ਬੱਚਤ", "👛 Your pocket · prices, tax, loans, savings",
                "🌾 ਕਿਸਾਨ ਤੇ ਮੰਡੀ", "🌾 Farmers and mandis", "📈 ਬਾਜ਼ਾਰ · ਸ਼ੇਅਰ, ਰੁਪਿਆ, ਸੋਨਾ", "📈 Markets · shares, rupee, gold",
                "🏭 ਕਾਰੋਬਾਰ ਤੇ ਅਰਥਚਾਰਾ", "🏭 Business and the economy", "ਅੱਜ ਦੇ ਭਾਅ ਆ ਰਹੇ ਹਨ…", "Today's numbers are coming…",
                "ਅੱਜ ਦੇ ਭਾਅ", "Today's numbers", "ਦ ਹਿੰਦੂ · ਲੇਖ", "The Hindu · Lead", "ਦ ਹਿੰਦੂ · ਵਿਚਾਰ", "The Hindu · Op-ed",
                "ਇੰਡੀਅਨ ਐਕਸਪ੍ਰੈੱਸ · ਲੇਖ", "The Indian Express · Columns", "ਫ਼ਰੰਟਲਾਈਨ", "Frontline", "ਡੈਕਨ ਹੈਰਲਡ · ਵਿਚਾਰ", "Deccan Herald · Opinion",
                "ਬਿਜ਼ਨਸ ਸਟੈਂਡਰਡ · ਵਿਚਾਰ", "Business Standard · Opinion", "ਮਿੰਟ · ਵਿਚਾਰ", "Mint · Opinion", "ਬਿਜ਼ਨਸਲਾਈਨ · ਸੰਪਾਦਕੀ", "BusinessLine · Editorial",
                "ਇਕਨਾਮਿਕ ਟਾਈਮਜ਼", "The Economic Times", "ਦ ਹਿੰਦੂ · ਕਾਰੋਬਾਰ", "The Hindu · Business", "ਬਿਜ਼ਨਸਲਾਈਨ", "BusinessLine",
                "ਮਿੰਟ", "Mint", "ਬਿਜ਼ਨਸ ਸਟੈਂਡਰਡ", "Business Standard");
        p("ਖ਼ਬਰਾਂ ਅਹਿਮੀਅਤ ਮੁਤਾਬਕ ਲਗਾਈਆਂ ਜਾ ਰਹੀਆਂ ਹਨ…", "Sorting the news by importance…");
        p("ਆਵਾਜ਼ ", "Voice ", " · ਬਦਲੋ", " · change", "ਪੂਰੀ ਖ਼ਬਰ ਨਹੀਂ ਮਿਲੀ। ਹੇਠਾਂ ਵਾਲਾ ਬਟਨ ਦਬਾਓ।", "Couldn't get the full story. Press the button below.",
          "ਇਹ ਖ਼ਬਰ ਦਾ ਛੋਟਾ ਰੂਪ ਹੈ। ਪੂਰੀ ਖ਼ਬਰ ਲਈ ਹੇਠਾਂ ਵਾਲਾ ਬਟਨ ਦਬਾਓ।", "This is a short version. For the full story, press the button below.",
          "ਸਾਰ", "Summary", "ਸਾਰ ਦਿਖਾਓ", "Show summary", "ਇਸ ਖ਼ਬਰ ਵਿੱਚ ਸਾਰ ਲਈ ਕਾਫ਼ੀ ਲਿਖਤ ਨਹੀਂ।", "This story is too short to summarise.",
          "👍 ਪਸੰਦ ਹੈ", "👍 Liked", "👍 ਪਸੰਦ", "👍 Like", "👎 ਨਾਪਸੰਦ ਹੈ", "👎 Disliked", "👎 ਨਾਪਸੰਦ", "👎 Dislike",
          "ਇਹ ਖ਼ਬਰ ਦਾ ਛੋਟਾ ਸਾਰ ਹੈ। ਪੂਰੀ ਖ਼ਬਰ ", "This is a short summary. Read the full story on ", " ਦੀ ਵੈੱਬਸਾਈਟ ਤੇ ਪੜ੍ਹੋ।", "'s website.",
          "\n(ਸਾਰ ਅੰਗਰੇਜ਼ੀ ਤੋਂ ਅਨੁਵਾਦ ਕੀਤਾ ਗਿਆ ਹੈ)", "", "ਪੂਰੀ ਖ਼ਬਰ ਪੜ੍ਹੋ — ", "Read the full story — ",
          "ਸਤ ਸ੍ਰੀ ਅਕਾਲ ਜੀ। ਇਹ ਆਵਾਜ਼ ", "Hello. This is voice ", " ਹੈ।", ".",
          "✓  ਨਾਲ-ਨਾਲ ਸਕ੍ਰੋਲ: ਚਾਲੂ", "✓  Read-along scrolling: on", "ਨਾਲ-ਨਾਲ ਸਕ੍ਰੋਲ: ਬੰਦ", "Read-along scrolling: off",
          "ਨਾਲ-ਨਾਲ ਸਕ੍ਰੋਲ", "Read-along scrolling");
        // ---- updates
        p("ਬਾਅਦ ਵਿੱਚ", "Later", "ਨਵਾਂ ਵਰਜ਼ਨ ਦੇਖ ਰਹੇ ਹਾਂ…", "Checking for a new version…",
          "GitHub ਨਾਲ ਜੁੜ ਨਹੀਂ ਸਕੇ। ਇੰਟਰਨੈੱਟ ਚੈੱਕ ਕਰੋ।", "Couldn't reach GitHub. Check the internet.",
          "ਤੁਹਾਡੇ ਕੋਲ ਸਭ ਤੋਂ ਨਵਾਂ ਵਰਜ਼ਨ (", "You have the newest version (", ") ਹੈ।", ").",
          "ਨਵਾਂ ਵਰਜ਼ਨ ", "New version ", " ਆਇਆ ਹੈ", " is out", "ਆਕਾਰ: ", "Size: ", " MB · ਹੁਣ: ", " MB · now: ",
          "ਹੁਣੇ ਅੱਪਡੇਟ ਕਰੋ", "Update now", "ਇਸ ਐਪ ਨੂੰ ਅੱਪਡੇਟ ਇੰਸਟਾਲ ਕਰਨ ਦੀ ਇਜਾਜ਼ਤ ਦਿਓ, ਫਿਰ ਵਾਪਸ ਆ ਕੇ ਦੁਬਾਰਾ ਦਬਾਓ।", "Allow this app to install updates, then come back and press again.",
          "ਡਾਊਨਲੋਡ ਹੋ ਰਿਹਾ ਹੈ… 0%", "Downloading… 0%", "ਅੱਪਡੇਟ", "Update", "ਡਾਊਨਲੋਡ ਹੋ ਰਿਹਾ ਹੈ… ", "Downloading… ",
          "ਇੰਸਟਾਲ ਕਰਨ ਲਈ ਤਿਆਰ…", "Ready to install…", "ਅੱਪਡੇਟ ਨਹੀਂ ਹੋ ਸਕਿਆ: ", "Couldn't update: ",
          "ਡਾਊਨਲੋਡ ਅਧੂਰਾ ਰਹਿ ਗਿਆ", "The download didn't finish", "ਅੱਪਡੇਟ ਨਹੀਂ ਹੋ ਸਕਿਆ", "Couldn't update");
        // ---- archive
        p("ਤਰੀਕ ਚੁਣੋ · ਪਿਛਲੇ ", "Choose a date · stories are kept for ", " ਦਿਨਾਂ ਤੱਕ ਦੀਆਂ ਖ਼ਬਰਾਂ ਸਾਂਭੀਆਂ ਰਹਿੰਦੀਆਂ ਹਨ", " days",
          "ਅਜੇ ਕੋਈ ਪੁਰਾਣੀ ਖ਼ਬਰ ਸਾਂਭੀ ਨਹੀਂ ਗਈ।\nਐਪ ਹਰ ਦਿਨ ਦੀਆਂ ਖ਼ਬਰਾਂ ਆਪੇ ਸਾਂਭਦੀ ਜਾਵੇਗੀ।", "No earlier news saved yet.\nThe app keeps each day's news by itself.",
          "ਅਹਿਮੀਅਤ ਦੇ ਹਿਸਾਬ ਨਾਲ", "By importance", "ਲੇਖ ਅਤੇ ਸੰਪਾਦਕੀ", "Opinion and editorials", "ਇਸ ਦਿਨ ਦੀ ਕੋਈ ਖ਼ਬਰ ਨਹੀਂ ਮਿਲੀ।", "No news found for this day.");
        // ---- settings
        p("ਪਸੰਦ / ਨਾਪਸੰਦ ਭੁਲਾਓ", "Forget likes / dislikes",
          "ਖ਼ਬਰਾਂ ਤੁਹਾਡੀ ਪਸੰਦ ਮੁਤਾਬਕ ਉੱਪਰ-ਹੇਠਾਂ ਹੋ ਰਹੀਆਂ ਹਨ। ਇਹ ਸਭ ਭੁਲਾ ਕੇ ਮੁੜ ਆਮ ਤਰਤੀਬ।", "Stories move up or down by your likes. Forget all that and go back to the usual order.",
          "ਖ਼ਬਰਾਂ ਤੇ 👍 / 👎 ਦਬਾਓ: ਅਜਿਹੀਆਂ ਖ਼ਬਰਾਂ ਉੱਪਰ / ਹੇਠਾਂ ਹੋ ਜਾਣਗੀਆਂ।", "Press 👍 / 👎 on stories: ones like them move up / down.",
          "ਪਸੰਦ ਭੁਲਾ ਦਿੱਤੀ। ਆਮ ਤਰਤੀਬ।", "Likes forgotten. Usual order.", "ਐਪ", "App", "ਐਪ ਸਾਂਝੀ ਕਰੋ", "Share the app",
          "WhatsApp ਜਾਂ ਕਿਸੇ ਹੋਰ ਤਰੀਕੇ ਨਾਲ ਦੂਜਿਆਂ ਨੂੰ ਭੇਜੋ", "Send it to others by WhatsApp or any other way",
          "ਨਵਾਂ ਵਰਜ਼ਨ ਦੇਖੋ", "Check for a new version", "ਹੁਣ: ", "Now: ", " · GitHub ਤੋਂ ਅੱਪਡੇਟ", " · updates from GitHub",
          "ਪੰਜਾਬੀ ਖ਼ਬਰਾਂ — ਅੱਜ ਦੀਆਂ ਖ਼ਬਰਾਂ ਪੰਜਾਬੀ ਵਿੱਚ, ਪੜ੍ਹੋ ਜਾਂ ਸੁਣੋ। ਖ਼ਬਰਨਾਮਾ, ਲਾਈਵ ਟੀਵੀ ਅਤੇ ਬਹਿਸਾਂ।\n\n", "Punjabi Khabran — today's news from Punjab, India and the world, in Punjabi or English. Read or listen: bulletin, live TV and debates.\n\n",
          "ਐਪ ਇੱਥੋਂ ਡਾਊਨਲੋਡ ਕਰੋ (ਪੰਨੇ ਤੇ .apk ਫ਼ਾਈਲ ਦਬਾਓ, ਫਿਰ ਇੰਸਟਾਲ ਕਰੋ):\n", "Download the app here (tap the .apk file on the page, then install):\n",
          "ਭਾਸ਼ਾ · Language", "Language · ਭਾਸ਼ਾ");
        // ---- notification, playback
        p("ਪੰਜਾਬੀ ਖ਼ਬਰਾਂ ਦਾ ਖ਼ਬਰਨਾਮਾ", "Punjabi Khabran bulletin", "ਖ਼ਬਰਨਾਮਾ", "Bulletin", "ਖ਼ਬਰਨਾਮਾ ਅਤੇ ਰੇਡੀਓ", "Bulletin and radio",
          "ਜੋ ਸੁਣ ਰਹੇ ਹੋ, ਉਸ ਦੇ ਬਟਨ", "Buttons for what you're listening to", "ਪਿੱਛੇ", "Back", "ਚਲਾਓ", "Play", "ਰੋਕੋ", "Pause", "ਅੱਗੇ", "Next",
          "ਖ਼ਬਰਨਾਮਾ · ਖ਼ਬਰ ", "Bulletin · story ", "ਖ਼ਬਰਨਾਮਾ · ਖ਼ਬਰ 5 / 28", "Bulletin · story 5 / 28");
        // ---- time and dates
        p("ਜਨਵਰੀ", "January", "ਫ਼ਰਵਰੀ", "February", "ਮਾਰਚ", "March", "ਅਪ੍ਰੈਲ", "April", "ਮਈ", "May", "ਜੂਨ", "June",
          "ਜੁਲਾਈ", "July", "ਅਗਸਤ", "August", "ਸਤੰਬਰ", "September", "ਅਕਤੂਬਰ", "October", "ਨਵੰਬਰ", "November", "ਦਸੰਬਰ", "December",
          "ਐਤਵਾਰ", "Sunday", "ਸੋਮਵਾਰ", "Monday", "ਮੰਗਲਵਾਰ", "Tuesday", "ਬੁੱਧਵਾਰ", "Wednesday", "ਵੀਰਵਾਰ", "Thursday",
          "ਸ਼ੁੱਕਰਵਾਰ", "Friday", "ਸ਼ਨਿੱਚਰਵਾਰ", "Saturday", "ਹੁਣੇ ਹੁਣੇ", "just now", " ਮਿੰਟ ਪਹਿਲਾਂ", " min ago",
          "1 ਘੰਟਾ ਪਹਿਲਾਂ", "1 hour ago", " ਘੰਟੇ ਪਹਿਲਾਂ", " hours ago", "ਅੱਜ · ", "Today · ", "ਕੱਲ੍ਹ · ", "Yesterday · ");
        // ---- papers and channels (shown names)
        p("ਬੀਬੀਸੀ ਪੰਜਾਬੀ", "BBC Punjabi", "ਜਗ ਬਾਣੀ", "Jagbani", "ਟੀਵੀ9 ਪੰਜਾਬੀ", "TV9 Punjabi", "ਪੰਜਾਬੀ ਟ੍ਰਿਬਿਊਨ", "Punjabi Tribune",
          "ਸੰਪਾਦਕੀ", "Editorial", "ਲੇਖ", "Opinion", "ਦ ਹਿੰਦੂ", "The Hindu", "ਚੜ੍ਹਦੀ ਕਲਾ", "Chardikla", "ਗਲੋਬਲ ਪੰਜਾਬ ਟੀਵੀ", "Global Punjab TV",
          "ਇੰਡੀਅਨ ਐਕਸਪ੍ਰੈੱਸ", "The Indian Express", "ਬੀਬੀਸੀ ਵਰਲਡ", "BBC World", "ਡੀਡਬਲਿਊ", "DW", "ਅਲ ਜਜ਼ੀਰਾ", "Al Jazeera",
          "ਵਿਗਿਆਨ", "Science", "ਮੋਂਗਾਬੇ ਇੰਡੀਆ", "Mongabay India", "ਬੀਬੀਸੀ", "BBC", "ਸਾਇੰਸ ਡੇਲੀ", "ScienceDaily",
          "ਹਿੰਦੁਸਤਾਨ ਟਾਈਮਜ਼", "Hindustan Times", "ਨਿਊਜ਼18 ਪੰਜਾਬ", "News18 Punjab", "ਪੀਟੀਸੀ ਨਿਊਜ਼", "PTC News", "ਏਬੀਪੀ ਸਾਂਝਾ", "ABP Sanjha",
          "ਜ਼ੀ ਪੰਜਾਬ ਹਰਿਆਣਾ ਹਿਮਾਚਲ", "Zee Punjab Haryana Himachal", "ਪ੍ਰੋ ਪੰਜਾਬ ਟੀਵੀ", "Pro Punjab TV", "ਨਿਊਜ਼18 ਪੰਜਾਬ ਤੋਂ", "News18 Punjab",
          "ਪੰਜਾਬ ਟੈਲੀਵਿਜ਼ਨ", "Punjab Television", "ਰੋਜ਼ਾਨਾ ਸਪੋਕਸਮੈਨ", "Rozana Spokesman", "ਡੇਲੀ ਪੋਸਟ ਪੰਜਾਬੀ", "Daily Post Punjabi");
        // ---- the looks (⚙ → Look)
        p("ਦਿੱਖ", "Look",
          "ਕੇਸਰੀ", "Saffron",
          "ਅਖ਼ਬਾਰ", "Newspaper",
          "ਫੁਲਕਾਰੀ", "Phulkari",
          "ਰੇਡੀਓ ਰਾਤ", "Night radio",
          "ਵੱਡਾ ਤੇ ਸਾਫ਼", "Extra large",
          "ਨਿੱਘਾ ਤੇ ਸ਼ਾਂਤ ਕੇਸਰੀ (ਹੁਣ ਵਾਲਾ)", "Warm, calm saffron (the usual look)",
          "ਛਪੇ ਅਖ਼ਬਾਰ ਵਰਗਾ: ਚਿੱਟਾ ਕਾਗ਼ਜ਼, ਕਾਲੇ ਅੱਖਰ", "Like the printed paper: white page, black letters",
          "ਪੰਜਾਬ ਦੇ ਰੰਗ: ਗੂੜ੍ਹਾ ਲਾਲ ਤੇ ਸੁਨਹਿਰੀ", "Punjab's colours: deep maroon and gold",
          "ਹਮੇਸ਼ਾ ਹਨੇਰਾ, ਸੁਣਨ ਲਈ ਬਣਿਆ", "Always dark, made for listening",
          "ਸਭ ਤੋਂ ਵੱਡੇ ਤੇ ਸਾਫ਼ ਅੱਖਰ", "The biggest, clearest letters");
        p("📋 ਅੱਜ ਦੀਆਂ ਮੁੱਖ ਖ਼ਬਰਾਂ", "📋 Today's top stories");
    }
}
