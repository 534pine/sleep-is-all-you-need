package com.pine.sleepfirst;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fetches the OpenRouter public catalogue (plus a few official RSS feeds),
 * diffs it against what we have already seen, and decides — sleep-first —
 * whether to notify now, queue for the morning digest, or ring the alarm.
 */
public final class ModelChecker {
    private static final String CATALOGUE = "https://openrouter.ai/api/v1/models?output_modalities=all&limit=1000";
    private static final long MAX_AGE_MS = 21L * 24 * 60 * 60 * 1000;

    // Official announcement feeds, as a supplement. Any failure here is ignored.
    private static final String[][] RSS_FEEDS = new String[][]{
            {"openai", "https://openai.com/news/rss.xml"},
            {"anthropic", "https://www.anthropic.com/news/rss.xml"},
            {"google", "https://deepmind.google/blog/rss.xml"},
            {"google", "https://blog.google/technology/ai/rss/"},
            {"meta", "https://ai.meta.com/blog/rss/"},
    };
    private static final Pattern RSS_ITEM = Pattern.compile("(?s)<item>(.*?)</item>");
    private static final Pattern RSS_TITLE = Pattern.compile("(?s)<title>(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?</title>");
    private static final Pattern RSS_LINK = Pattern.compile("(?s)<link>(.*?)</link>");

    private ModelChecker() {}

    /** Runs a full check. Call from a background thread. Returns a human-readable result. */
    public static String check(Context ctx) {
        Store store = new Store(ctx);
        Set<String> selected = store.selectedVendors();
        boolean baseline = !store.baselineDone();
        Set<String> seen = store.seenIds();
        JSONArray fresh = new JSONArray();
        int catalogueSize = 0;

        try {
            String json = httpGet(CATALOGUE);
            JSONArray data = new JSONObject(json).optJSONArray("data");
            if (data == null) throw new JSONException("no data");
            catalogueSize = data.length();
            long now = System.currentTimeMillis();
            for (int i = 0; i < data.length(); i++) {
                JSONObject m = data.getJSONObject(i);
                String id = m.optString("id");
                if (id.isEmpty() || Logic.isVariantId(id)) continue;
                boolean isNew = !seen.contains(id);
                seen.add(id); // remember everything, so selecting a vendor later can't flood
                if (baseline || !isNew) continue;
                String vendorKey = Vendors.keyForModelId(id);
                if (vendorKey == null || !selected.contains(vendorKey)) continue;
                long created = m.optLong("created", 0) * 1000L;
                if (created > 0 && now - created > MAX_AGE_MS) continue; // re-listed old model
                String name = m.optString("name", id);
                fresh.put(Store.item(vendorKey, name, id, Logic.isFlagship(id, name)));
            }
            store.saveSeenIds(seen, true);
        } catch (Exception e) {
            JSONArray seg = new JSONArray().put(
                    Store.segment("failed", e.getClass().getSimpleName()));
            String msg = ResultText.render(ctx, seg);
            store.saveLastCheck(msg, seg);
            return msg;
        }

        // RSS supplement (best effort).
        try {
            JSONArray rssFresh = checkRss(store, selected, baseline);
            for (int i = 0; i < rssFresh.length(); i++) fresh.put(rssFresh.getJSONObject(i));
        } catch (Exception ignored) { }

        if (baseline) {
            JSONArray seg = new JSONArray().put(Store.segment("baseline", catalogueSize));
            String msg = ResultText.render(ctx, seg);
            store.saveLastCheck(msg, seg);
            return msg;
        }
        if (fresh.length() == 0) {
            flushPendingIfAwake(ctx, store);
            JSONArray seg = new JSONArray().put(Store.segment("none"));
            String msg = ResultText.render(ctx, seg);
            store.saveLastCheck(msg, seg);
            return msg;
        }

        store.addHistory(fresh);
        JSONArray seg = deliver(ctx, store, fresh);
        String decision = ResultText.render(ctx, seg);
        store.saveLastCheck(decision, seg);
        return decision;
    }

    /** Sleep-first delivery decision. */
    private static JSONArray deliver(Context ctx, Store store, JSONArray fresh) {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        boolean quiet = store.quietEnabled()
                && Logic.isQuietHour(hour, store.quietStart(), store.quietEnd());
        int mode = store.mode();

        JSONArray flagships = new JSONArray();
        JSONArray rest = new JSONArray();
        try {
            for (int i = 0; i < fresh.length(); i++) {
                JSONObject o = fresh.getJSONObject(i);
                if (o.optBoolean("flagship")) flagships.put(o); else rest.put(o);
            }
        } catch (JSONException ignored) { }

        JSONArray result = new JSONArray().put(Store.segment("found", fresh.length()));

        if (mode == Logic.MODE_ALARM && flagships.length() > 0) {
            Notifier.ringAlarm(ctx, flagships);
            result.put(Store.segment("alarm_rang"));
            if (rest.length() > 0) result.put(queueOrNotify(ctx, store, rest, quiet));
            return result;
        }
        if (mode == Logic.MODE_IMMEDIATE) {
            Notifier.notifyBatch(ctx, fresh, false);
            result.put(Store.segment("immediate"));
            return result;
        }
        // Digest mode (default): quiet hours queue for the morning summary.
        result.put(queueOrNotify(ctx, store, fresh, quiet));
        return result;
    }

    private static JSONObject queueOrNotify(Context ctx, Store store, JSONArray items, boolean quiet) {
        if (!quiet) {
            Notifier.notifyBatch(ctx, items, false);
            return Store.segment("notified");
        }
        JSONArray pending = store.pending();
        try {
            for (int i = 0; i < items.length(); i++) pending.put(items.getJSONObject(i));
        } catch (JSONException ignored) { }
        store.savePending(pending);
        Scheduler.scheduleDigest(ctx);
        return Store.segment("queued", store.quietEnd());
    }

    /** Called when quiet hours end (or on app open): deliver the queued digest once. */
    public static void flushPending(Context ctx) {
        Store store = new Store(ctx);
        JSONArray pending = store.pending();
        if (pending.length() == 0) return;
        store.savePending(new JSONArray());
        Notifier.notifyBatch(ctx, pending, true);
    }

    private static void flushPendingIfAwake(Context ctx, Store store) {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        boolean quiet = store.quietEnabled()
                && Logic.isQuietHour(hour, store.quietStart(), store.quietEnd());
        if (!quiet) flushPending(ctx);
    }

    private static JSONArray checkRss(Store store, Set<String> selected, boolean baseline)
            throws Exception {
        JSONArray fresh = new JSONArray();
        Set<String> seen = store.seenRss();
        for (String[] feed : RSS_FEEDS) {
            String vendorKey = feed[0];
            if (!selected.contains(vendorKey)) continue;
            String xml;
            try { xml = httpGet(feed[1]); } catch (Exception e) { continue; }
            Matcher items = RSS_ITEM.matcher(xml);
            while (items.find()) {
                String block = items.group(1);
                Matcher tm = RSS_TITLE.matcher(block);
                Matcher lm = RSS_LINK.matcher(block);
                if (!tm.find()) continue;
                String title = unescape(tm.group(1).trim());
                String link = lm.find() ? lm.group(1).trim() : title;
                boolean isNew = !seen.contains(link);
                seen.add(link);
                if (baseline || !isNew) continue;
                if (!looksLikeModelRelease(title)) continue;
                fresh.put(Store.item(vendorKey, title, link, Logic.isFlagship(link, title)));
            }
        }
        store.saveSeenRss(seen);
        return fresh;
    }

    private static boolean looksLikeModelRelease(String title) {
        String s = title.toLowerCase();
        boolean verb = s.contains("introducing") || s.contains("announcing")
                || s.contains("launch") || s.contains("release") || s.contains("发布")
                || s.contains("推出") || s.contains("meet ");
        boolean noun = s.contains("model") || s.contains("gpt") || s.contains("claude")
                || s.contains("gemini") || s.contains("llama") || s.contains("模型")
                || s.contains("astra") || s.contains("grok");
        return verb && noun;
    }

    private static String unescape(String s) {
        return s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'");
    }

    private static String httpGet(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        conn.setRequestProperty("User-Agent", "SleepIsAllYouNeed/1.1 (sleep-first model watcher)");
        conn.setRequestProperty("Accept", "application/json, application/rss+xml, text/xml");
        try {
            InputStream in = conn.getInputStream();
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            char[] buf = new char[8192];
            int n;
            while ((n = reader.read(buf)) > 0) sb.append(buf, 0, n);
            reader.close();
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }
}
