package com.arpanjot.punjabinews;

import org.json.JSONException;
import org.json.JSONObject;

/** One news story. */
final class NewsItem {
    String id;       // article link without query string
    String link;
    String title;
    String summary;
    String image;
    String source;
    long time;
    int cats;        // bit mask of NewsRepository.CAT_*
    boolean english; // came from an English paper and was translated
    String enTitle, enSummary; // an English paper's own headline and summary (for the English mode)
    boolean detailed; // full page already fetched (picture, summary, text)
    int cov = 1;      // how many papers carried this story

    JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("link", link);
        o.put("t", title);
        o.put("s", summary);
        if (image != null) o.put("img", image);
        o.put("src", source);
        o.put("time", time);
        o.put("cats", cats);
        if (english) o.put("en", true);
        if (enTitle != null) { o.put("et", enTitle); o.put("es", enSummary == null ? "" : enSummary); }
        if (detailed) o.put("det", true);
        if (cov > 1) o.put("cov", cov);
        return o;
    }

    static NewsItem fromJson(JSONObject o) {
        NewsItem n = new NewsItem();
        n.id = o.optString("id");
        n.link = o.optString("link", n.id);
        n.title = o.optString("t");
        n.summary = o.optString("s");
        n.image = o.has("img") ? o.optString("img") : null;
        n.source = o.optString("src");
        n.time = o.optLong("time");
        n.cats = o.optInt("cats");
        n.english = o.optBoolean("en");
        n.enTitle = o.has("et") ? o.optString("et") : null;
        n.enSummary = o.has("es") ? o.optString("es") : null;
        n.detailed = o.optBoolean("det");
        n.cov = o.optInt("cov", 1);
        return n;
    }
}
