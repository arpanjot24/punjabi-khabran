package com.arpanjot.punjabinews;

import android.content.Context;
import android.text.Html;
import android.util.Xml;

import org.json.JSONArray;
import org.xmlpull.v1.XmlPullParser;

import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Collects Punjabi news from many papers and channels (RSS feeds and Google-News sitemaps),
 * adds a few important Punjab stories from English papers translated into Punjabi,
 * removes repeats, keeps a small offline cache and fetches the full story text.
 */
final class NewsRepository {
    static final int CAT_MAIN = 1, CAT_PUNJAB = 2, CAT_DESH = 4, CAT_DUNIYA = 8, CAT_KHED = 16;
    /** Editorials and long articles: shown only in the ਲੇਖ tab. */
    static final int CAT_LEKH = 32;
    /** Science: discoveries, AI research, space, health research, new species, environment (🔬 ਵਿਗਿਆਨ tab). */
    static final int CAT_VIGYAN = 64;
    /** Money: prices, taxes, loans, farming and mandis, markets, business (💰 ਪੈਸਾ tab). */
    static final int CAT_PAISA = 128;
    private static final String PT_MAP = "https://www.punjabitribuneonline.com/sitemap/category/";

    private static final long KEEP_MS = 2L * 86400000L; // the lists show today; older days live in the Archive
    private static final String N18 = "https://punjab.news18.com/commonfeeds/v1/pan/rss/";

    private enum Kind { RSS, SITEMAP, WPJSON }

    private static final class Source {
        final String name, url; final Kind kind; final int cat, max, mainTop; final boolean english;
        Source(String name, String url, Kind kind, int cat, int max, int mainTop, boolean english) {
            this.name = name; this.url = url; this.kind = kind; this.cat = cat; this.max = max;
            this.mainTop = mainTop; this.english = english;
        }
    }

    /** cat = fixed category for RSS feeds; sitemap stories get theirs from the link. mainTop = newest N also go to ਮੁੱਖ ਖ਼ਬਰਾਂ. */
    private static final Source[] SOURCES = {
            new Source("ਬੀਬੀਸੀ ਪੰਜਾਬੀ", "https://feeds.bbci.co.uk/punjabi/rss.xml", Kind.RSS, 0, 30, 30, false),
            new Source("ਨਿਊਜ਼18 ਪੰਜਾਬ", N18 + "latest.xml", Kind.RSS, 0, 30, 30, false),
            new Source("ਨਿਊਜ਼18 ਪੰਜਾਬ", N18 + "punjab.xml", Kind.RSS, CAT_PUNJAB, 30, 0, false),
            new Source("ਨਿਊਜ਼18 ਪੰਜਾਬ", N18 + "national.xml", Kind.RSS, CAT_DESH, 30, 0, false),
            new Source("ਨਿਊਜ਼18 ਪੰਜਾਬ", N18 + "international.xml", Kind.RSS, CAT_DUNIYA, 30, 0, false),
            new Source("ਨਿਊਜ਼18 ਪੰਜਾਬ", N18 + "sports.xml", Kind.RSS, CAT_KHED, 30, 0, false),
            new Source("ਜਗ ਬਾਣੀ", "https://jagbani.punjabkesari.in/newssitemap.xml", Kind.SITEMAP, 0, 80, 15, false),
            new Source("ਪੀਟੀਸੀ ਨਿਊਜ਼", "https://www.ptcnews.tv/news-sitemap.xml", Kind.SITEMAP, 0, 80, 15, false),
            new Source("ਟੀਵੀ9 ਪੰਜਾਬੀ", "https://tv9punjabi.com/news-sitemap.xml", Kind.SITEMAP, 0, 80, 15, false),
            // Punjabi Tribune: its sitemaps (by section) give the Punjabi headline, picture and time
            new Source("ਪੰਜਾਬੀ ਟ੍ਰਿਬਿਊਨ", PT_MAP + "7/sitemap.xml", Kind.SITEMAP, 0, 30, 10, false),
            new Source("ਪੰਜਾਬੀ ਟ੍ਰਿਬਿਊਨ", PT_MAP + "15/sitemap.xml", Kind.SITEMAP, 0, 30, 0, false),
            new Source("ਪੰਜਾਬੀ ਟ੍ਰਿਬਿਊਨ", PT_MAP + "6/sitemap.xml", Kind.SITEMAP, 0, 25, 0, false),
            // ਲੇਖ: editorials and opinion
            new Source("ਪੰਜਾਬੀ ਟ੍ਰਿਬਿਊਨ · ਸੰਪਾਦਕੀ", PT_MAP + "25/sitemap.xml", Kind.SITEMAP, CAT_LEKH, 6, 0, false),
            new Source("ਪੰਜਾਬੀ ਟ੍ਰਿਬਿਊਨ · ਵਿਚਾਰ", PT_MAP + "41414/sitemap.xml", Kind.SITEMAP, CAT_LEKH, 6, 0, false),
            new Source("ਪੰਜਾਬੀ ਟ੍ਰਿਬਿਊਨ · ਲੇਖ", PT_MAP + "6692/sitemap.xml", Kind.SITEMAP, CAT_LEKH, 5, 0, false),
            new Source("ਦ ਹਿੰਦੂ · ਸੰਪਾਦਕੀ", "https://www.thehindu.com/opinion/editorial/feeder/default.rss", Kind.RSS, CAT_LEKH, 4, 0, true),
            new Source("ਇੰਡੀਅਨ ਐਕਸਪ੍ਰੈੱਸ · ਸੰਪਾਦਕੀ", "https://indianexpress.com/section/opinion/editorials/feed/", Kind.RSS, CAT_LEKH, 4, 0, true),
            // more long reads from papers not seen as the government's own: columns and opinion pages
            new Source("ਦ ਹਿੰਦੂ · ਲੇਖ", "https://www.thehindu.com/opinion/lead/feeder/default.rss", Kind.RSS, CAT_LEKH, 4, 0, true),
            new Source("ਦ ਹਿੰਦੂ · ਵਿਚਾਰ", "https://www.thehindu.com/opinion/op-ed/feeder/default.rss", Kind.RSS, CAT_LEKH, 3, 0, true),
            new Source("ਇੰਡੀਅਨ ਐਕਸਪ੍ਰੈੱਸ · ਲੇਖ", "https://indianexpress.com/section/opinion/columns/feed/", Kind.RSS, CAT_LEKH, 5, 0, true),
            new Source("ਫ਼ਰੰਟਲਾਈਨ", "https://frontline.thehindu.com/feeder/default.rss", Kind.RSS, CAT_LEKH, 4, 0, true),
            new Source("ਡੈਕਨ ਹੈਰਲਡ · ਵਿਚਾਰ", "https://www.deccanherald.com/stories.rss?section=opinion", Kind.RSS, CAT_LEKH, 3, 0, true),
            // the long reads about money (they show in ਲੇਖ)
            new Source("ਬਿਜ਼ਨਸ ਸਟੈਂਡਰਡ · ਵਿਚਾਰ", "https://www.business-standard.com/rss/opinion-105.rss", Kind.RSS, CAT_LEKH, 4, 0, true),
            new Source("ਮਿੰਟ · ਵਿਚਾਰ", "https://www.livemint.com/rss/opinion", Kind.RSS, CAT_LEKH, 3, 0, true),
            new Source("ਬਿਜ਼ਨਸਲਾਈਨ · ਸੰਪਾਦਕੀ", "https://www.thehindubusinessline.com/opinion/editorial/feeder/default.rss", Kind.RSS, CAT_LEKH, 3, 0, true),
            // 💰 ਪੈਸਾ: money news
            new Source("ਇਕਨਾਮਿਕ ਟਾਈਮਜ਼", "https://economictimes.indiatimes.com/wealth/rssfeeds/837555174.cms", Kind.RSS, CAT_PAISA, 6, 0, true),
            new Source("ਇਕਨਾਮਿਕ ਟਾਈਮਜ਼", "https://economictimes.indiatimes.com/news/economy/rssfeeds/1373380680.cms", Kind.RSS, CAT_PAISA, 6, 0, true),
            new Source("ਇਕਨਾਮਿਕ ਟਾਈਮਜ਼", "https://economictimes.indiatimes.com/markets/rssfeeds/1977021501.cms", Kind.RSS, CAT_PAISA, 5, 0, true),
            new Source("ਦ ਹਿੰਦੂ · ਕਾਰੋਬਾਰ", "https://www.thehindu.com/business/feeder/default.rss", Kind.RSS, CAT_PAISA, 6, 0, true),
            new Source("ਬਿਜ਼ਨਸਲਾਈਨ", "https://www.thehindubusinessline.com/economy/agri-business/feeder/default.rss", Kind.RSS, CAT_PAISA, 6, 0, true),
            new Source("ਬਿਜ਼ਨਸਲਾਈਨ", "https://www.thehindubusinessline.com/markets/feeder/default.rss", Kind.RSS, CAT_PAISA, 4, 0, true),
            new Source("ਮਿੰਟ", "https://www.livemint.com/rss/money", Kind.RSS, CAT_PAISA, 5, 0, true),
            new Source("ਬਿਜ਼ਨਸ ਸਟੈਂਡਰਡ", "https://www.business-standard.com/rss/economy-102.rss", Kind.RSS, CAT_PAISA, 5, 0, true),
            // Punjab Television: its website publishes stories through the standard WordPress posts list
            new Source("ਪੰਜਾਬ ਟੈਲੀਵਿਜ਼ਨ", "https://punjabtelevision.com", Kind.WPJSON, 0, 30, 6, false),
            new Source("ਚੜ੍ਹਦੀ ਕਲਾ", "https://www.charhdikala.com/feed/", Kind.RSS, CAT_PUNJAB, 10, 4, false),
            new Source("ਪ੍ਰੋ ਪੰਜਾਬ ਟੀਵੀ", "https://propunjabtv.com/feed/", Kind.RSS, CAT_PUNJAB, 10, 4, false),
            new Source("ਗਲੋਬਲ ਪੰਜਾਬ ਟੀਵੀ", "https://www.globalpunjabtv.com/feed/", Kind.RSS, CAT_PUNJAB, 10, 4, false),
            // English papers, translated to Punjabi: national and world news from The Hindu and The Indian Express
            new Source("ਦ ਹਿੰਦੂ", "https://www.thehindu.com/news/national/feeder/default.rss", Kind.RSS, CAT_DESH, 8, 3, true),
            new Source("ਦ ਹਿੰਦੂ", "https://www.thehindu.com/news/international/feeder/default.rss", Kind.RSS, CAT_DUNIYA, 6, 2, true),
            new Source("ਇੰਡੀਅਨ ਐਕਸਪ੍ਰੈੱਸ", "https://indianexpress.com/section/india/feed/", Kind.RSS, CAT_DESH, 6, 2, true),
            new Source("ਇੰਡੀਅਨ ਐਕਸਪ੍ਰੈੱਸ", "https://indianexpress.com/section/world/feed/", Kind.RSS, CAT_DUNIYA, 4, 1, true),
            // International news channels, translated
            new Source("ਬੀਬੀਸੀ ਵਰਲਡ", "https://feeds.bbci.co.uk/news/world/rss.xml", Kind.RSS, CAT_DUNIYA, 6, 1, true),
            new Source("ਡੀਡਬਲਿਊ", "https://rss.dw.com/xml/rss-en-world", Kind.RSS, CAT_DUNIYA, 4, 0, true),
            new Source("ਅਲ ਜਜ਼ੀਰਾ", "https://www.aljazeera.com/xml/rss/all.xml", Kind.RSS, CAT_DUNIYA, 4, 0, true),
            // India's sport, translated from The Hindu
            new Source("ਦ ਹਿੰਦੂ · ਖੇਡਾਂ", "https://www.thehindu.com/sport/feeder/default.rss", Kind.RSS, CAT_KHED, 5, 0, true),
            // 🔬 Science, translated: discoveries, AI research, wildlife and new species
            new Source("ਦ ਹਿੰਦੂ · ਵਿਗਿਆਨ", "https://www.thehindu.com/sci-tech/science/feeder/default.rss", Kind.RSS, CAT_VIGYAN, 6, 0, true),
            new Source("ਇੰਡੀਅਨ ਐਕਸਪ੍ਰੈੱਸ · ਵਿਗਿਆਨ", "https://indianexpress.com/section/technology/science/feed/", Kind.RSS, CAT_VIGYAN, 5, 0, true),
            new Source("ਮੋਂਗਾਬੇ ਇੰਡੀਆ", "https://india.mongabay.com/feed/", Kind.RSS, CAT_VIGYAN, 4, 0, true),
            new Source("ਬੀਬੀਸੀ · ਵਿਗਿਆਨ", "https://feeds.bbci.co.uk/news/science_and_environment/rss.xml", Kind.RSS, CAT_VIGYAN, 4, 0, true),
            new Source("ਸਾਇੰਸ ਡੇਲੀ", "https://www.sciencedaily.com/rss/top/science.xml", Kind.RSS, CAT_VIGYAN, 5, 0, true),
            // English papers: only their Punjab stories
            new Source("ਦ ਹਿੰਦੂ", "https://www.thehindu.com/news/national/punjab/feeder/default.rss", Kind.RSS, CAT_PUNJAB, 6, 6, true),
            new Source("ਹਿੰਦੁਸਤਾਨ ਟਾਈਮਜ਼", "https://www.hindustantimes.com/feeds/rss/cities/chandigarh-news/rssfeed.xml", Kind.RSS, CAT_PUNJAB, 5, 5, true),
    };

    /** English mode only: India's main English papers and channels, used in their own English. */
    private static final Source[] EN_SOURCES = {
            new Source("Times of India", "https://timesofindia.indiatimes.com/rssfeedstopstories.cms", Kind.RSS, 0, 25, 8, true),
            new Source("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/-2128936835.cms", Kind.RSS, CAT_DESH, 15, 0, true),
            new Source("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/296589292.cms", Kind.RSS, CAT_DUNIYA, 10, 0, true),
            new Source("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/-2128816762.cms", Kind.RSS, CAT_PUNJAB, 15, 4, true),
            new Source("Times of India", "https://timesofindia.indiatimes.com/rssfeeds/4719148.cms", Kind.RSS, CAT_KHED, 8, 0, true),
            new Source("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/india-news/rssfeed.xml", Kind.RSS, CAT_DESH, 15, 4, true),
            new Source("Hindustan Times", "https://www.hindustantimes.com/feeds/rss/world-news/rssfeed.xml", Kind.RSS, CAT_DUNIYA, 10, 0, true),
            new Source("The Indian Express", "https://indianexpress.com/section/cities/chandigarh/feed/", Kind.RSS, CAT_PUNJAB, 15, 4, true),
            new Source("The Indian Express", "https://indianexpress.com/section/cities/ludhiana/feed/", Kind.RSS, CAT_PUNJAB, 10, 0, true),
            new Source("NDTV", "https://feeds.feedburner.com/ndtvnews-top-stories", Kind.RSS, 0, 15, 5, true),
            new Source("NDTV", "https://feeds.feedburner.com/ndtvnews-india-news", Kind.RSS, CAT_DESH, 10, 0, true),
            new Source("India Today", "https://www.indiatoday.in/rss/home", Kind.RSS, 0, 20, 5, true),
            new Source("Scroll", "https://feeds.feedburner.com/ScrollinArticles.rss", Kind.RSS, CAT_DESH, 8, 2, true),
            new Source("Mint", "https://www.livemint.com/rss/news", Kind.RSS, CAT_DESH, 8, 0, true),
    };

    private static final Pattern PUNJAB_WORDS = Pattern.compile(
            "\\b(Punjab|Amritsar|Ludhiana|Jalandhar|Patiala|Bathinda|Mohali|Sikh|SGPC|Akal Takht|Bhagwant Mann|Badal|"
                    + "Ferozepur|Firozpur|Moga|Sangrur|Hoshiarpur|Gurdaspur|Pathankot|Kapurthala|Faridkot|Muktsar|Barnala|"
                    + "Fazilka|Tarn Taran|Ropar|Rupnagar|Nawanshahr|Mansa|Fatehgarh|Golden Temple)\\b", Pattern.CASE_INSENSITIVE);

    private static NewsRepository instance;
    private final File cacheFile, bodyDir;
    private final Context ctx;
    private List<NewsItem> items;

    static synchronized NewsRepository get(Context c) {
        if (instance == null) { instance = new NewsRepository(c.getApplicationContext()); Likes.init(c); }
        return instance;
    }

    private NewsRepository(Context c) {
        ctx = c;
        cacheFile = new File(c.getFilesDir(), "news.json");
        bodyDir = new File(c.getCacheDir(), "body");
        //noinspection ResultOfMethodCallIgnored
        bodyDir.mkdirs();
    }

    private Context appCtx() { return ctx; }

    long lastFetch() { return cacheFile.exists() ? cacheFile.lastModified() : 0; }

    /** Cached news (works offline). */
    /** The stories for the app's language: in Punjabi mode, none left untranslated (English mode's English-only papers). */
    private static List<NewsItem> forLang(List<NewsItem> l) {
        if (Ui.en) return new ArrayList<>(l);
        List<NewsItem> out = new ArrayList<>();
        // Punjabi mode leaves out only the English-mode papers (their names are in English letters)
        for (NewsItem n : l) if (!n.english || hasGurmukhi(n.title) || hasGurmukhi(n.source)) out.add(n);
        return out;
    }

    synchronized List<NewsItem> cached() {
        if (items != null) return forLang(items);
        items = new ArrayList<>();
        try {
            if (cacheFile.exists()) {
                JSONArray a = new JSONArray(new String(Files.readAllBytes(cacheFile.toPath()), StandardCharsets.UTF_8));
                for (int i = 0; i < a.length(); i++) items.add(NewsItem.fromJson(a.getJSONObject(i)));
            }
        } catch (Exception ignored) { }
        // first run of the archive: keep the days already on the phone before they are pruned
        String[] archived = new File(ctx.getFilesDir(), "archive").list();
        if (archived == null || archived.length == 0) Archive.save(ctx, items);
        items = prune(items);
        return forLang(items);
    }

    /** Downloads all sources, merges with the cache and saves. Throws if nothing could be loaded. */
    List<NewsItem> refresh() throws IOException { return refresh(null); }

    /**
     * Downloads all sources. {@code early} (may be null) gets the list as soon as most sources are in, and again
     * when all are in, before the English papers' stories are translated (they show in English until then).
     */
    List<NewsItem> refresh(java.util.function.Consumer<List<NewsItem>> early) throws IOException {
        // one fetch at a time (the background job, the news screen and the TV home can ask together):
        // a second caller waits, and takes the news just fetched rather than downloading every paper again
        long asked = System.currentTimeMillis();
        synchronized (FETCH) {
            if (lastGood >= asked - 60_000L) {
                List<NewsItem> now = cached();
                if (early != null) early.accept(now);
                return now;
            }
            List<NewsItem> got = fetch(early);
            lastGood = System.currentTimeMillis();
            return got;
        }
    }

    private static final Object FETCH = new Object();
    private static volatile long lastGood; // when the last fetch that brought news ended

    private List<NewsItem> fetch(java.util.function.Consumer<List<NewsItem>> early) throws IOException {
        Map<String, NewsItem> old = new HashMap<>();
        for (NewsItem n : cached()) old.put(n.id, n);

        ExecutorService pool = Executors.newFixedThreadPool(10);
        java.util.concurrent.ExecutorCompletionService<List<NewsItem>> done = new java.util.concurrent.ExecutorCompletionService<>(pool);
        List<Future<List<NewsItem>>> jobs = new ArrayList<>();
        List<Source> sources = new ArrayList<>(java.util.Arrays.asList(SOURCES));
        if (Ui.en) sources.addAll(java.util.Arrays.asList(EN_SOURCES)); // English mode: the main English papers too
        for (Source s : sources) jobs.add(done.submit(() -> {
            long t0 = System.currentTimeMillis();
            try {
                List<NewsItem> got = load(s, old);
                Ui.log("PNRefresh", s.name + " " + got.size() + " in " + (System.currentTimeMillis() - t0) + "ms");
                return got;
            } catch (Exception e) {
                Ui.log("PNRefresh", s.name + " FAILED in " + (System.currentTimeMillis() - t0) + "ms: " + e);
                throw e;
            }
        }));
        List<NewsItem> fresh = new ArrayList<>();
        int ok = 0, finished = 0;
        boolean shown = false;
        // never wait more than 30 s in all: a source that hangs is skipped this time and tried again next refresh
        long deadline = System.currentTimeMillis() + 30_000L;
        while (finished < jobs.size()) {
            Future<List<NewsItem>> j;
            try { j = done.poll(Math.max(1, deadline - System.currentTimeMillis()), java.util.concurrent.TimeUnit.MILLISECONDS); }
            catch (InterruptedException e) { break; }
            if (j == null) break; // out of time
            finished++;
            try { fresh.addAll(j.get()); ok++; } catch (Exception ignored) { }
            // most papers in: show them now (the slow ones join a moment later)
            if (!shown && early != null && finished >= jobs.size() * 0.6) { shown = true; early.accept(forLang(merged(old, fresh))); }
        }
        for (Future<List<NewsItem>> j : jobs) if (!j.isDone()) j.cancel(true);
        pool.shutdownNow();
        if (ok == 0) throw new IOException("no source");
        List<NewsItem> all = merged(old, fresh);
        synchronized (this) {
            items = all;
            save(all);
        }
        if (early != null) early.accept(forLang(all));
        if (!Ui.en && translateLater(all)) synchronized (this) { save(all); } // the English papers' stories in Punjabi
        try { Archive.save(ctx, all); } catch (Exception ignored) { }
        pruneBodies();
        return forLang(all);
    }

    /** The cached stories with the fresh ones added (newer copies replace older ones), pruned and de-duplicated. */
    private List<NewsItem> merged(Map<String, NewsItem> old, List<NewsItem> freshIn) {
        List<NewsItem> fresh = new ArrayList<>(freshIn);
        Map<String, NewsItem> byId = new LinkedHashMap<>(old);
        Map<String, NewsItem> seenNow = new HashMap<>();
        for (NewsItem n : fresh) {
            NewsItem had = seenNow.get(n.id);
            if (had != null) { had.cats |= n.cats; if (had.image == null) had.image = n.image; continue; }
            NewsItem o = old.get(n.id);
            if (o != null) {
                n.cats |= o.cats;
                if (n.image == null) n.image = o.image;
                if (n.summary.isEmpty()) n.summary = o.summary;
                n.detailed = o.detailed;
            }
            seenNow.put(n.id, n);
            byId.put(n.id, n);
        }
        return dedupe(prune(new ArrayList<>(byId.values())));
    }

    /**
     * Punjabi mode: the English papers' new stories, translated together in a few big requests (headline and
     * summary), after the list is already on screen. False when nothing changed (the translator's limit is used up).
     */
    private static boolean translateLater(List<NewsItem> all) {
        List<NewsItem> want = new ArrayList<>();
        for (NewsItem n : all) if (n.english && !hasGurmukhi(n.title) && hasGurmukhi(n.source)) want.add(n);
        boolean changed = false;
        int i = 0;
        while (i < want.size() && Translator.anyAvailable()) {
            List<NewsItem> batch = new ArrayList<>();
            List<String> texts = new ArrayList<>();
            int chars = 0;
            while (i < want.size() && batch.size() < 20 && chars < 3000) {
                NewsItem n = want.get(i++);
                String sum = n.summary == null ? "" : n.summary.replace('\n', ' ');
                batch.add(n);
                texts.add(n.title.replace('\n', ' '));
                texts.add(sum.isEmpty() ? "-" : sum);
                chars += n.title.length() + sum.length();
            }
            try {
                List<String> tr = Translator.toPunjabi(texts);
                if (tr.size() < texts.size()) break;
                for (int k = 0; k < batch.size(); k++) {
                    String t = tr.get(2 * k), s = tr.get(2 * k + 1);
                    if (!hasGurmukhi(t)) continue;
                    NewsItem n = batch.get(k);
                    if (n.enTitle == null) n.enTitle = n.title;
                    if (n.enSummary == null) n.enSummary = n.summary;
                    n.title = t;
                    n.summary = s.equals("-") ? "" : s;
                    changed = true;
                }
            } catch (Exception e) { break; } // the limit is used up: in English for now, tried again next time
        }
        return changed;
    }

    synchronized void save() { if (items != null) save(items); }

    private void save(List<NewsItem> list) {
        try {
            JSONArray a = new JSONArray();
            for (NewsItem n : list) a.put(n.toJson());
            File tmp = new File(cacheFile.getPath() + ".tmp");
            Files.write(tmp.toPath(), a.toString().getBytes(StandardCharsets.UTF_8));
            //noinspection ResultOfMethodCallIgnored
            tmp.renameTo(cacheFile);
        } catch (Exception ignored) { }
    }

    /** Drops stories older than a few days and sorts newest first. */
    private static List<NewsItem> prune(List<NewsItem> list) {
        long cutoff = System.currentTimeMillis() - KEEP_MS;
        long lekhCutoff = System.currentTimeMillis() - 7L * 86400000L; // editorials stay worth reading for a week
        List<NewsItem> out = new ArrayList<>();
        for (NewsItem n : list) if (n.time >= ((n.cats & CAT_LEKH) != 0 ? lekhCutoff : cutoff)) out.add(n);
        Collections.sort(out, (a, b) -> Long.compare(b.time, a.time));
        return out;
    }

    // ---------------------------------------------------------------- loading

    private List<NewsItem> load(Source s, Map<String, NewsItem> old) throws Exception {
        List<NewsItem> list = s.kind == Kind.RSS ? parseRss(s) : s.kind == Kind.WPJSON ? parseWpJson(s) : parseSitemap(s);
        Collections.sort(list, (a, b) -> Long.compare(b.time, a.time));
        for (int i = 0; i < list.size() && i < s.mainTop; i++) list.get(i).cats |= CAT_MAIN;
        if (s.english) {
            List<NewsItem> done = new ArrayList<>();
            for (NewsItem n : list) {
                NewsItem o = old.get(n.id);
                if (o != null && o.english && hasGurmukhi(o.title)) { // translated before
                    n.enTitle = o.enTitle != null ? o.enTitle : n.title;
                    n.enSummary = o.enSummary != null ? o.enSummary : n.summary;
                    n.title = o.title; n.summary = o.summary;
                } else {
                    n.enTitle = n.title; n.enSummary = n.summary; // the paper's own English (English mode)
                    if (Ui.en) { done.add(n); continue; } // English mode: no Punjabi needed
                    // English mode shows the paper's own English: the story stays even when the Punjabi can't be made
                    // Punjabi mode: translated together after the list is on screen (translateLater)
                }
                done.add(n);
            }
            list = done;
        }
        return list;
    }

    private NewsItem newItem(Source s) {
        NewsItem n = new NewsItem();
        n.source = s.name;
        n.cats = s.cat;
        n.english = s.english;
        n.summary = "";
        return n;
    }

    private static XmlPullParser parser(String xml) throws Exception {
        XmlPullParser p = Xml.newPullParser();
        // keep prefixes in tag names ("media:content") so picture tags are recognised
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
        // Jagbani's sitemap starts with a byte-order mark, which the parser rejects
        int start = 0;
        while (start < xml.length() && (xml.charAt(start) == '﻿' || Character.isWhitespace(xml.charAt(start)))) start++;
        p.setInput(new StringReader(xml.substring(start)));
        return p;
    }

    private List<NewsItem> parseRss(Source s) throws Exception {
        String xml = Http.text(s.url, 2_000_000);
        List<NewsItem> out = new ArrayList<>();
        XmlPullParser p = parser(xml);
        NewsItem cur = null;
        String fullText = null;
        StringBuilder text = new StringBuilder();
        try {
            for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
                if (ev == XmlPullParser.START_TAG) {
                    String name = p.getName();
                    if ("item".equals(name)) { cur = newItem(s); fullText = null; }
                    else if (cur != null && cur.image == null
                            && ("media:content".equals(name) || "media:thumbnail".equals(name) || "enclosure".equals(name))) {
                        String u = p.getAttributeValue(null, "url");
                        String type = p.getAttributeValue(null, "type");
                        if (u != null && (type == null || type.startsWith("image"))) cur.image = bigImage(u);
                    }
                    text.setLength(0);
                } else if (ev == XmlPullParser.TEXT || ev == XmlPullParser.CDSECT) {
                    text.append(p.getText());
                } else if (ev == XmlPullParser.END_TAG) {
                    String name = p.getName();
                    if (cur != null) {
                        String v = text.toString().trim();
                        switch (name) {
                            case "title": cur.title = s.english ? plain(v) : cleanTitle(plain(v)); break;
                            case "link": cur.link = v; break;
                            case "description": cur.summary = shortSummary(plain(v)); break;
                            case "content:encoded": fullText = v; break;
                            case "pubDate": cur.time = parseDate(v); break;
                            case "item":
                                if (accept(s, cur)) {
                                    if (cur.image == null && fullText != null) cur.image = firstImage(fullText);
                                    if (fullText != null && !s.english) {
                                        List<String> paras = htmlParagraphs(fullText, false);
                                        if (!paras.isEmpty()) {
                                            writeBody(cur.id, paras);
                                            if (cur.summary.isEmpty() || cur.summary.contains("appeared first on"))
                                                cur.summary = shortSummary(paras.get(0));
                                        }
                                    }
                                    out.add(cur);
                                }
                                cur = null;
                                if (out.size() >= s.max) return out;
                                break;
                            default: break;
                        }
                    }
                    text.setLength(0);
                }
            }
        } catch (Exception e) {
            if (out.isEmpty()) throw e; // keep what parsed fine before a broken item
        }
        return out;
    }

    private boolean accept(Source s, NewsItem n) {
        if (n.link == null || n.title == null || n.title.isEmpty()) return false;
        n.id = n.link.replaceAll("[?#].*$", "");
        if (n.time == 0) n.time = System.currentTimeMillis();
        if (n.summary == null) n.summary = "";
        n.summary = n.summary.replaceAll("The post .* appeared first on .*$", "").trim();
        // Punjab feeds of English papers also carry other states' city news: keep only Punjab stories there
        if (s.english) return s.cat != CAT_PUNJAB || PUNJAB_WORDS.matcher(n.title + " " + n.summary).find();
        return hasGurmukhi(n.title);
    }

    /**
     * A WordPress site's standard posts list (/wp-json/wp/v2/posts): headline, summary, full text, section and
     * picture of the newest stories. Sections are matched by name (punjab, national, international, sports…).
     */
    private List<NewsItem> parseWpJson(Source s) throws Exception {
        // section id → our category
        Map<Integer, Integer> catOf = new HashMap<>();
        JSONArray cats = new JSONArray(Http.text(s.url + "/wp-json/wp/v2/categories?per_page=100&_fields=id,slug", 300_000));
        for (int i = 0; i < cats.length(); i++) {
            org.json.JSONObject c = cats.getJSONObject(i);
            String slug = java.net.URLDecoder.decode(c.optString("slug"), "UTF-8").toLowerCase(Locale.ROOT);
            int cat = slug.matches("punjab|chandigarh|ਪੰਜਾਬ|ਪੁਲਿਸ") ? CAT_PUNJAB
                    : slug.matches("national|delhi.*|haryana|himachal|ਜੰਮੂ.*") ? CAT_DESH
                    : slug.matches("international") ? CAT_DUNIYA
                    : slug.matches("ਖੇਡ|ਕ੍ਰਿਕਟ|sports?") ? CAT_KHED
                    : slug.matches("politics|business|ਬ੍ਰੇਕਿੰਗ.*") ? 0
                    : -1; // viral, social media, lifestyle, tech, blog, religion, health tips: left out
            catOf.put(c.optInt("id"), cat);
        }
        String url = s.url + "/wp-json/wp/v2/posts?per_page=" + s.max
                + "&_fields=date_gmt,link,title,excerpt,content,categories,_links,_embedded&_embed=wp:featuredmedia";
        JSONArray posts = new JSONArray(Http.text(url, 3_000_000));
        SimpleDateFormat gmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ENGLISH);
        gmt.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        List<NewsItem> out = new ArrayList<>();
        for (int i = 0; i < posts.length(); i++) {
            org.json.JSONObject p = posts.getJSONObject(i);
            int cat = -1;
            JSONArray pc = p.optJSONArray("categories");
            // a story can sit in several sections: Punjab first, then sports, world, national, then general
            int[] order = {CAT_PUNJAB, CAT_KHED, CAT_DUNIYA, CAT_DESH, 0};
            int best = order.length;
            for (int k = 0; pc != null && k < pc.length(); k++) {
                Integer c = catOf.get(pc.optInt(k));
                if (c == null || c < 0) continue;
                for (int o = 0; o < order.length; o++) if (order[o] == c && o < best) best = o;
            }
            if (best < order.length) cat = order[best];
            if (cat < 0) continue;
            NewsItem n = newItem(s);
            n.cats = cat;
            n.link = p.optString("link");
            n.title = cleanTitle(plain(p.optJSONObject("title") == null ? "" : p.getJSONObject("title").optString("rendered")));
            n.summary = shortSummary(plain(p.optJSONObject("excerpt") == null ? "" : p.getJSONObject("excerpt").optString("rendered")));
            try { n.time = Math.min(gmt.parse(p.optString("date_gmt")).getTime(), System.currentTimeMillis()); } catch (Exception ignored) { }
            try {
                org.json.JSONObject media = p.getJSONObject("_embedded").getJSONArray("wp:featuredmedia").getJSONObject(0);
                String img = media.optString("source_url");
                org.json.JSONObject sizes = media.optJSONObject("media_details") == null ? null
                        : media.getJSONObject("media_details").optJSONObject("sizes");
                if (sizes != null && sizes.optJSONObject("medium_large") != null)
                    img = sizes.getJSONObject("medium_large").optString("source_url", img);
                if (img.startsWith("http")) n.image = img;
            } catch (Exception ignored) { } // no picture
            if (!accept(s, n)) continue;
            String html = p.optJSONObject("content") == null ? "" : p.getJSONObject("content").optString("rendered");
            List<String> paras = htmlParagraphs(html, false);
            if (!paras.isEmpty()) writeBody(n.id, paras); // full text comes with the list: readable offline at once
            out.add(n);
        }
        return out;
    }

    /** Google-News sitemaps: newest stories of a paper with headline, time and (often) a picture. */
    private List<NewsItem> parseSitemap(Source s) throws Exception {
        String xml = Http.text(s.url, 700_000);
        List<NewsItem> out = new ArrayList<>();
        XmlPullParser p = parser(xml);
        NewsItem cur = null;
        StringBuilder text = new StringBuilder();
        try {
            for (int ev = p.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = p.next()) {
                if (ev == XmlPullParser.START_TAG) {
                    if ("url".equals(p.getName())) cur = newItem(s);
                    text.setLength(0);
                } else if (ev == XmlPullParser.TEXT || ev == XmlPullParser.CDSECT) {
                    text.append(p.getText());
                } else if (ev == XmlPullParser.END_TAG && cur != null) {
                    String v = text.toString().trim();
                    switch (p.getName()) {
                        case "loc": if (cur.link == null) cur.link = v; break;
                        case "news:title": cur.title = cleanTitle(plain(v)); break;
                        // Punjabi Tribune has no news:title; its picture caption is the headline
                        case "image:title": if (cur.title == null) cur.title = cleanTitle(plain(v)); break;
                        case "news:publication_date": cur.time = parseDate(v); break;
                        case "lastmod": if (cur.time == 0) cur.time = parseDate(v); break;
                        case "image:loc": if (cur.image == null && v.startsWith("http")) cur.image = v; break;
                        case "url":
                            cur.cats = s.cat != 0 ? s.cat : catFromLink(cur.link);
                            if (cur.cats >= 0 && accept(s, cur)) out.add(cur);
                            cur = null;
                            if (out.size() >= s.max) return out;
                            break;
                        default: break;
                    }
                    text.setLength(0);
                }
            }
        } catch (Exception e) {
            if (out.isEmpty()) throw e; // a cut-off sitemap still gives us its first stories
        }
        return out;
    }

    /** Category from the section in a link; -1 = skip (videos, photos, horoscopes …). */
    private static int catFromLink(String link) {
        if (link == null) return -1;
        String path = link.replaceFirst("^https?://[^/]+", "").toLowerCase(Locale.ROOT);
        String[] segs = path.length() > 1 ? path.substring(1).split("/") : new String[]{""};
        String sec = segs[0];
        if ((sec.equals("news") || sec.equals("story")) && segs.length > 2) sec = segs[1]; // ".../news/punjab/<story>"
        if (sec.matches(".*(video|photo|gallery|web-stor|visual|short|astro|rashi|horoscope|lifestyle|life-style|entertainment|"
                + "technology|gadget|automobile|knowledge|trending|viral|career|job|blog|health|recipe|letters|musings|satrang|"
                + "literature|virasat|book-review|parwaz|soch-sangat|features|editorial|opinion|comment).*")) return -1;
        if (sec.contains("sport") || sec.contains("cricket")) return CAT_KHED;
        if (sec.contains("world") || sec.contains("international") || sec.contains("videsh") || sec.equals("diaspora")) return CAT_DUNIYA;
        if (sec.equals("india") || sec.contains("national") || sec.equals("nation") || sec.contains("delhi") || sec.equals("haryana")) return CAT_DESH;
        if (sec.contains("punjab") || sec.matches("malwa|majha|doaba|chandigarh|agriculture|kisanandolan|.*-muktsar|.*sangrur.*|.*ludhiana.*|.*jalandhar.*|.*amritsar.*|.*patiala.*")) {
            return sec.equals("news-in-punjabi") ? 0 : CAT_PUNJAB; // PTC's general section
        }
        return 0; // other news: shows under ਮੁੱਖ ਖ਼ਬਰਾਂ only if among the newest
    }

    private static String bigImage(String u) {
        // BBC feed gives 240px thumbnails; the same picture exists at 800px
        return u.replace("/ace/ws/240/", "/ace/ws/800/");
    }

    private static long parseDate(String s) {
        s = s.trim();
        String[] patterns = {"EEE, d MMM yyyy HH:mm:ss Z", "EEE, d MMM yyyy HH:mm:ss zzz", "yyyy-MM-dd'T'HH:mm:ssXXX",
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX", "yyyy-MM-dd'T'HH:mmXXX", "d MMM yyyy HH:mm:ss Z"};
        for (String pat : patterns) {
            try {
                SimpleDateFormat f = new SimpleDateFormat(pat, Locale.ENGLISH);
                java.util.Date d = f.parse(s);
                if (d != null) return Math.min(d.getTime(), System.currentTimeMillis());
            } catch (Exception ignored) { }
        }
        return 0;
    }

    static String plain(String html) {
        if (html == null) return "";
        String t = Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString();
        return t.replace(' ', ' ').replace("￼", "").replaceAll("\\s+", " ").trim();
    }

    static boolean hasGurmukhi(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '਀' && c <= '੿') return true;
        }
        return false;
    }

    /** Drops English keyword tails ("... | Bibi Jagir Kaur |") and prefixes ("Parminder Dhindsa : ..."). */
    static String cleanTitle(String t) {
        t = t.replaceAll("'{2,}", "'"); // Jagbani: "''''48 ਘੰਟਿਆਂ…" / "ਜਲੰਧਰ ''ਚ"
        String[] parts = t.split("\\s*\\|\\s*");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty() || !hasGurmukhi(part)) continue;
            if (sb.length() > 0) sb.append(" | ");
            sb.append(part);
        }
        String r = sb.length() > 0 ? sb.toString() : t;
        int colon = r.indexOf(':');
        if (colon > 0 && colon < 45) {
            String head = r.substring(0, colon), tail = r.substring(colon + 1).trim();
            if (!hasGurmukhi(head) && hasGurmukhi(tail) && tail.length() > 15) r = tail;
        }
        return r.trim();
    }

    private static String shortSummary(String s) {
        if (s == null) return "";
        if (s.length() <= 300) return s;
        int cut = s.lastIndexOf(' ', 290);
        return s.substring(0, cut > 150 ? cut : 290) + "…";
    }

    // ---------------------------------------------------------------- repeats

    private static final Pattern SPLIT = Pattern.compile("[\\s\\p{Punct}'’‘“”।…]+");

    private static Set<String> words(String title) {
        Set<String> w = new HashSet<>();
        for (String s : SPLIT.split(title.toLowerCase(Locale.ROOT))) if (s.length() >= 2) w.add(s);
        return w;
    }

    /** "ਪੰਜਾਬੀ ਟ੍ਰਿਬਿਊਨ · ਸੰਪਾਦਕੀ" → "ਪੰਜਾਬੀ ਟ੍ਰਿਬਿਊਨ" */
    private static String paper(String source) {
        int dot = source.indexOf(" · ");
        return dot > 0 ? source.substring(0, dot) : source;
    }

    /** Removes the same story told twice (by two papers, or repeated under a new link). */
    private static List<NewsItem> dedupe(List<NewsItem> list) {
        List<NewsItem> out = new ArrayList<>();
        List<Set<String>> keys = new ArrayList<>();
        List<Set<String>> papers = new ArrayList<>(); // which papers carried each kept story
        for (NewsItem n : list) {
            Set<String> w = words(n.title);
            int dup = -1;
            for (int i = 0; i < out.size() && dup < 0; i++) {
                if (((out.get(i).cats ^ n.cats) & CAT_LEKH) != 0) continue; // never merge an editorial with news
                Set<String> o = keys.get(i);
                if (w.size() < 4 || o.size() < 4) { if (out.get(i).title.equals(n.title)) dup = i; continue; }
                int common = 0;
                for (String s : w) if (o.contains(s)) common++;
                double sim = (double) common / (w.size() + o.size() - common);
                if (sim >= 0.45) dup = i;
            }
            if (dup >= 0) {
                NewsItem keep = out.get(dup);
                keep.cats |= n.cats;
                if (keep.image == null) keep.image = n.image;
                if (keep.summary.isEmpty()) keep.summary = n.summary;
                papers.get(dup).add(paper(n.source));
            } else {
                out.add(n);
                keys.add(w);
                Set<String> p = new HashSet<>();
                p.add(paper(n.source));
                papers.add(p);
            }
        }
        for (int i = 0; i < out.size(); i++) out.get(i).cov = papers.get(i).size();
        return out;
    }

    // ---------------------------------------------------------------- full story

    /** The AI summaries were tried and taken out (too slow): frees their space, above all the 4.5 GB model. */
    static void removeOldAi(Context c) {
        new Thread(() -> {
            File models = new File(c.getFilesDir(), "models");
            File[] fs = models.listFiles();
            // the AI model, and the app's own voice (taken out too: Google's voice reads)
            if (fs != null) for (File f : fs) if (f.getName().startsWith("gemma") || f.getName().startsWith("mms_pan")) //noinspection ResultOfMethodCallIgnored
                f.delete();
            Ui.prefs(c).edit().remove("engine").apply();
            File ai = new File(c.getCacheDir(), "aisum");
            File[] as = ai.listFiles();
            if (as != null) for (File f : as) //noinspection ResultOfMethodCallIgnored
                f.delete();
            //noinspection ResultOfMethodCallIgnored
            ai.delete();
            Ui.prefs(c).edit().remove("gemma").apply();
        }, "cleanup").start();
    }

    private File bodyFile(String id) {
        return new File(bodyDir, Integer.toHexString(id.hashCode()) + "_" + id.length() + ".txt");
    }

    private void writeBody(String id, List<String> paras) {
        try { Files.write(bodyFile(id).toPath(), String.join("\n", paras).getBytes(StandardCharsets.UTF_8)); } catch (Exception ignored) { }
    }

    private final android.util.LruCache<String, List<String>> points = new android.util.LruCache<>(80);

    /**
     * Key points for the front of a card (list items, or the 3 most important sentences),
     * from the saved full text. Null when the text isn't downloaded yet.
     */
    List<String> keyPoints(NewsItem n) {
        List<String> hit = points.get(n.id);
        if (hit != null) return hit;
        List<String> paras = readBody(n.id);
        if (paras == null || paras.isEmpty()) return null;
        List<String> r = Summarizer.keyPoints(n.title, paras);
        if (r.isEmpty()) return null;
        points.put(n.id, r);
        return r;
    }

    /** Up to {@code max} key sentences of a story (for the detailed ਖ਼ਬਰਨਾਮਾ), or null when its text is not saved. */
    List<String> detailPoints(NewsItem n, int max) {
        List<String> paras = readBody(n.id);
        if (paras == null || paras.isEmpty()) return null;
        List<String> r = Summarizer.keyPoints(n.title, paras, max);
        return r.isEmpty() ? null : r;
    }

    private List<String> readBody(String id) {
        File f = bodyFile(id);
        try {
            if (f.exists()) return Summarizer.withoutFiller(split(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)));
        } catch (Exception ignored) { }
        return null;
    }

    /**
     * Full story paragraphs (cached for offline reading). Also fills in a missing picture and summary,
     * which sitemap stories don't have until their page is read. Returns an empty list if not found.
     */
    List<String> body(NewsItem n) {
        if (Ui.en && n.english) return EnglishNews.body(appCtx(), n); // English mode: the paper's own English text
        List<String> cached = readBody(n.id);
        if (cached != null && (n.detailed || !cached.isEmpty())) return cached;
        List<String> paras = new ArrayList<>();
        String ogImage = null, ogDesc = null;
        boolean untranslated = false; // an English paper's text the translator could not do (its limit): shown in English
        try {
            String html = Http.text(n.link, 1_500_000);
            ogImage = meta(html, "og:image");
            ogDesc = meta(html, "og:description");
            paras = Summarizer.withoutFiller(extract(html, n.link, n.english));
            if (n.english && !paras.isEmpty()) {
                List<String> en = paras;
                paras = translate(en, (n.cats & CAT_LEKH) != 0 ? 14000 : 6000);
                if (paras.isEmpty()) { paras = en; untranslated = true; } // never "open the website" for want of translation
            }
        } catch (Exception ignored) { }
        boolean changed = false;
        if (n.image == null && ogImage != null && ogImage.startsWith("http")) { n.image = ogImage; changed = true; }
        if ((n.summary == null || n.summary.isEmpty())) {
            String d = ogDesc != null && hasGurmukhi(ogDesc) ? cleanTitle(ogDesc) : (paras.isEmpty() ? null : paras.get(0));
            if (d != null) { n.summary = shortSummary(d); changed = true; }
        }
        if (!paras.isEmpty() && !untranslated) writeBody(n.id, paras); // (English text: translated on a later opening)
        n.detailed = !untranslated;
        if (changed) save();
        return paras;
    }

    /** An English paper's own text, untranslated (English mode). */
    /** Testing: how much of a story's text the app gets from its page (characters), and how. */
    String audit(NewsItem n) {
        try {
            String html = Http.text(n.link, 1_500_000);
            List<String> p = Summarizer.withoutFiller(extract(html, n.link, n.english));
            int c = 0;
            for (String x : p) c += x.length();
            return c + " chars in " + p.size() + " paras (page " + html.length() / 1000 + " kB)";
        } catch (Exception e) { return "FAILED " + e; }
    }

    List<String> originalBody(NewsItem n) {
        try {
            String html = Http.text(n.link, 1_500_000);
            return Summarizer.withoutFiller(extract(html, n.link, true));
        } catch (Exception e) { return null; }
    }

    /** Translates paragraphs in a few big requests (about 3,500 characters each) rather than one per paragraph. */
    private static List<String> translate(List<String> paras, int maxChars) {
        List<String> out = new ArrayList<>();
        List<String> batch = new ArrayList<>();
        int total = 0, size = 0;
        for (String p : paras) {
            if (total > maxChars) break; // keep translation quick (editorials get a full translation)
            if (size + p.length() > 3500 && !batch.isEmpty()) {
                if (!addTranslated(batch, out)) return out;
                batch.clear();
                size = 0;
            }
            batch.add(p);
            size += p.length() + 1;
            total += p.length();
        }
        if (!batch.isEmpty()) addTranslated(batch, out);
        return out;
    }

    private static boolean addTranslated(List<String> batch, List<String> out) {
        try {
            out.addAll(Translator.toPunjabi(batch));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static List<String> split(String s) {
        List<String> out = new ArrayList<>();
        for (String p : s.split("\n")) if (!p.trim().isEmpty()) out.add(p.trim());
        return out;
    }

    private static String meta(String html, String prop) {
        Matcher m = Pattern.compile("<meta[^>]+(?:property|name)=\"" + Pattern.quote(prop) + "\"[^>]*content=\"([^\"]*)\"").matcher(html);
        if (m.find()) return plain(m.group(1));
        m = Pattern.compile("<meta[^>]+content=\"([^\"]*)\"[^>]*(?:property|name)=\"" + Pattern.quote(prop) + "\"").matcher(html);
        return m.find() ? plain(m.group(1)) : null;
    }

    private static final Pattern MAIN = Pattern.compile("<main[\\s>].*?</main>", Pattern.DOTALL);
    private static final Pattern PARA = Pattern.compile("<p(?:\\s[^>]*)?>(.*?)</p>", Pattern.DOTALL);
    private static final Pattern IMG = Pattern.compile("<img[^>]+src=\"(https?://[^\"]+)\"");
    /** Where the story text starts on the sites we read (Jagbani, TV9, WordPress sites). */
    private static final String[] START = {"dv_main_news_detail", "ArticleBodyCont", "entry-content", "td-post-content",
            "story-content", "article-content", "itemprop=\"articleBody\"", "id=\"text\"", "id=\"story_text\"", "rich-text"};
    private static final String[] END = {"nextstorybtn", "related-news", "relatedNews", "jeg_share_bottom", "sharedaddy",
            "tags-links", "post-tags", "<footer"};

    private static List<String> extract(String html, String link, boolean english) {
        if (link.contains("bbc.")) {
            Matcher m = MAIN.matcher(html);
            return htmlParagraphs(m.find() ? m.group() : html, english); // (BBC World and Science are in English)
        }
        List<String> json = jsonLdParagraphs(html, english);
        int len = 0;
        for (String p : json) len += p.length();
        if (len > 250) return json;
        for (String start : START) {
            int i = html.indexOf(start);
            if (i < 0) continue;
            int end = Math.min(html.length(), i + 150_000);
            for (String e : END) {
                int j = html.indexOf(e, i + 200);
                if (j > 0 && j < end) end = j;
            }
            List<String> p = htmlParagraphs(html.substring(i, end), english);
            if (!p.isEmpty()) return p;
        }
        if (json.isEmpty()) { // e.g. Mongabay: the story is the paragraphs inside <main>
            Matcher m = MAIN.matcher(html);
            if (m.find()) {
                List<String> p = htmlParagraphs(m.group(), english);
                if (!p.isEmpty()) return p;
            }
        }
        if (len < 250) { // last resort: the page's long paragraphs (never "open the website" when the text is there)
            List<String> p = htmlParagraphs(html, english);
            int plen = 0;
            for (String x : p) plen += x.length();
            if (plen > len) return p;
        }
        return json;
    }

    static List<String> htmlParagraphs(String html, boolean english) {
        List<String> out = new ArrayList<>();
        Matcher p = PARA.matcher(html);
        while (p.find()) {
            String t = plain(p.group(1));
            if (t.length() < 2 || out.contains(t)) continue;
            if (english ? t.length() < 40 : !hasGurmukhi(t)) continue;
            if (t.contains("appeared first on")) continue;
            out.add(t);
        }
        return out;
    }

    private static String firstImage(String html) {
        Matcher m = IMG.matcher(html);
        return m.find() ? m.group(1) : null;
    }

    /** Most sites put the story text in the JSON-LD "articleBody" field. */
    private static List<String> jsonLdParagraphs(String html, boolean english) {
        int at = 0;
        String best = "";
        while ((at = html.indexOf("\"articleBody\"", at)) >= 0) {
            at += 13;
            int colon = html.indexOf(':', at);
            if (colon < 0) break;
            int q = colon + 1;
            while (q < html.length() && Character.isWhitespace(html.charAt(q))) q++;
            if (q >= html.length() || html.charAt(q) != '"') continue;
            String s = readJsonString(html, q + 1);
            if (s.length() > best.length()) best = s;
        }
        List<String> out = new ArrayList<>();
        String sentenceEnd = english ? "(?<=[.?!])\\s+" : "(?<=[।?!])\\s+";
        for (String raw : best.split("\n|<br\\s*/?>|</p>")) {
            String t = plain(raw);
            if (t.isEmpty()) continue;
            if (t.length() <= 600) { out.add(t); continue; }
            // break very long blocks into readable paragraphs at sentence ends
            StringBuilder cur = new StringBuilder();
            for (String sentence : t.split(sentenceEnd)) {
                cur.append(cur.length() > 0 ? " " : "").append(sentence);
                if (cur.length() > 320) { out.add(cur.toString()); cur.setLength(0); }
            }
            if (cur.length() > 0) out.add(cur.toString());
        }
        return out;
    }

    private static String readJsonString(String s, int i) {
        StringBuilder sb = new StringBuilder();
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == '"') break;
            if (c != '\\' || i >= s.length()) { sb.append(c); continue; }
            char e = s.charAt(i++);
            switch (e) {
                case 'n': sb.append('\n'); break;
                case 'r': break;
                case 't': sb.append(' '); break;
                case 'u':
                    if (i + 4 <= s.length()) {
                        try { sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); } catch (Exception ignored) { }
                        i += 4;
                    }
                    break;
                default: sb.append(e); break;
            }
        }
        return sb.toString();
    }

    private void pruneBodies() {
        File[] files = bodyDir.listFiles();
        if (files == null) return;
        long cutoff = System.currentTimeMillis() - 7L * 86400000L; // longest any story is kept
        for (File f : files) if (f.lastModified() < cutoff) //noinspection ResultOfMethodCallIgnored
            f.delete();
    }
}
