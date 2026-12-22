package com.pine.sleepfirst;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Renders a stored check result (structured segments from Store) in the
 * current system language, so switching language re-renders old status too.
 */
public final class ResultText {
    private ResultText() {}

    public static String render(Context ctx, JSONArray segments) {
        StringBuilder sb = new StringBuilder();
        try {
            for (int i = 0; i < segments.length(); i++) {
                JSONObject o = segments.getJSONObject(i);
                String part = renderOne(ctx, o);
                if (part.length() == 0) continue;
                if (sb.length() > 0) sb.append(' ');
                sb.append(part);
            }
        } catch (JSONException ignored) { }
        return sb.toString();
    }

    private static String renderOne(Context ctx, JSONObject o) {
        String code = o.optString("c");
        int n = o.optInt("n");
        if ("failed".equals(code)) return ctx.getString(R.string.result_failed, o.optString("s"));
        if ("baseline".equals(code)) return ctx.getString(R.string.result_baseline, n);
        if ("none".equals(code)) return ctx.getString(R.string.result_none);
        if ("found".equals(code)) {
            return ctx.getResources().getQuantityString(R.plurals.result_found, n, n);
        }
        if ("alarm_rang".equals(code)) return ctx.getString(R.string.result_alarm_rang);
        if ("immediate".equals(code)) return ctx.getString(R.string.result_immediate);
        if ("notified".equals(code)) return ctx.getString(R.string.result_notified);
        if ("queued".equals(code)) return ctx.getString(R.string.result_queued, n);
        return "";
    }
}
