package com.pine.sleepfirst;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

/** All persisted state lives in one SharedPreferences file. */
public final class Store {
    private static final String FILE = "sleepfirst";
    private final SharedPreferences sp;

    public Store(Context ctx) {
        sp = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // ---- settings ----
    public Set<String> selectedVendors() {
        Set<String> saved = sp.getStringSet("vendors", null);
        if (saved != null) return new HashSet<String>(saved);
        Set<String> def = new HashSet<String>();
        for (Vendors.Vendor v : Vendors.ALL) if (v.defaultOn) def.add(v.key);
        return def;
    }

    public void saveSettings(Set<String> vendors, int mode, boolean quietEnabled,
                             int quietStart, int quietEnd) {
        sp.edit()
                .putStringSet("vendors", new HashSet<String>(vendors))
                .putInt("mode", mode)
                .putBoolean("quietEnabled", quietEnabled)
                .putInt("quietStart", quietStart)
                .putInt("quietEnd", quietEnd)
                .putBoolean("configured", true)
                .apply();
    }

    public boolean configured() { return sp.getBoolean("configured", false); }
    public int mode() { return sp.getInt("mode", Logic.MODE_DIGEST); }
    public boolean quietEnabled() { return sp.getBoolean("quietEnabled", true); }
    public int quietStart() { return sp.getInt("quietStart", 22); }
    public int quietEnd() { return sp.getInt("quietEnd", 8); }

    // ---- seen models / baseline ----
    public boolean baselineDone() { return sp.getBoolean("baselineDone", false); }

    public Set<String> seenIds() {
        Set<String> s = sp.getStringSet("seenIds", null);
        return s == null ? new HashSet<String>() : new HashSet<String>(s);
    }

    public void saveSeenIds(Set<String> ids, boolean baseline) {
        sp.edit().putStringSet("seenIds", new HashSet<String>(ids))
                .putBoolean("baselineDone", baseline).apply();
    }

    public Set<String> seenRss() {
        Set<String> s = sp.getStringSet("seenRss", null);
        return s == null ? new HashSet<String>() : new HashSet<String>(s);
    }

    public void saveSeenRss(Set<String> ids) {
        sp.edit().putStringSet("seenRss", new HashSet<String>(ids)).apply();
    }

    // ---- pending morning digest + history (JSON arrays of {t,vendor,name,id}) ----
    public JSONArray pending() { return readArray("pending"); }
    public void savePending(JSONArray a) { sp.edit().putString("pending", a.toString()).apply(); }

    public JSONArray history() { return readArray("history"); }

    public void addHistory(JSONArray items) {
        JSONArray h = history();
        try {
            for (int i = 0; i < items.length(); i++) h.put(items.getJSONObject(i));
            while (h.length() > 60) h.remove(0);
        } catch (JSONException ignored) { }
        sp.edit().putString("history", h.toString()).apply();
    }

    private JSONArray readArray(String key) {
        try { return new JSONArray(sp.getString(key, "[]")); }
        catch (JSONException e) { return new JSONArray(); }
    }

    public static JSONObject item(String vendorKey, String name, String id, boolean flagship) {
        JSONObject o = new JSONObject();
        try {
            o.put("t", System.currentTimeMillis());
            o.put("vendor", vendorKey);
            o.put("name", name);
            o.put("id", id);
            o.put("flagship", flagship);
        } catch (JSONException ignored) { }
        return o;
    }

    // ---- last check status ----
    /**
     * Result is stored as structured segments ({c:code, n:number, s:text}) so the
     * status line can be re-rendered in whatever language the system is using now.
     * The plain-text copy is kept for the toast / legacy fallback.
     */
    public void saveLastCheck(String result, JSONArray segments) {
        sp.edit().putLong("lastCheck", System.currentTimeMillis())
                .putString("lastResult", result)
                .putString("lastResultSegments", segments == null ? "[]" : segments.toString())
                .apply();
    }
    public long lastCheck() { return sp.getLong("lastCheck", 0); }
    public String lastResult() { return sp.getString("lastResult", ""); }
    public JSONArray lastResultSegments() { return readArray("lastResultSegments"); }

    public static JSONObject segment(String code) {
        JSONObject o = new JSONObject();
        try { o.put("c", code); } catch (JSONException ignored) { }
        return o;
    }
    public static JSONObject segment(String code, int n) {
        JSONObject o = segment(code);
        try { o.put("n", n); } catch (JSONException ignored) { }
        return o;
    }
    public static JSONObject segment(String code, String s) {
        JSONObject o = segment(code);
        try { o.put("s", s); } catch (JSONException ignored) { }
        return o;
    }
}
