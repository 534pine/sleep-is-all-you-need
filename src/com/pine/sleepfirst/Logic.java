package com.pine.sleepfirst;

import java.util.Locale;

/** Pure decision logic, kept Android-free so it can be unit-tested on a desktop JVM. */
public final class Logic {
    private Logic() {}

    public static final int MODE_DIGEST = 0;    // 睡醒汇总: respect quiet hours, batch into one morning note
    public static final int MODE_IMMEDIATE = 1; // 立即通知: notify right away, even at night (still no alarm)
    public static final int MODE_ALARM = 2;     // 旗舰闹钟: flagship models ring an alarm; others follow digest rules

    /** Quiet window may wrap past midnight, e.g. 22 -> 8. start==end means "never quiet". */
    public static boolean isQuietHour(int hour, int quietStart, int quietEnd) {
        if (quietStart == quietEnd) return false;
        if (quietStart < quietEnd) return hour >= quietStart && hour < quietEnd;
        return hour >= quietStart || hour < quietEnd;
    }

    /**
     * Heuristic for "flagship-tier" releases worth (optionally) waking up for.
     * Deliberately conservative: small/fast variants never count.
     */
    public static boolean isFlagship(String modelId, String modelName) {
        String s = ((modelId == null ? "" : modelId) + " " + (modelName == null ? "" : modelName))
                .toLowerCase(Locale.ROOT);
        // Note: "-mini"/" mini", not bare "mini" — "gemini" contains it.
        if (containsAny(s, "-mini", " mini", "nano", "flash", "-lite", " lite",
                "small", "tiny", "haiku", "turbo")) {
            // A "pro" that is also a flash/mini variant is not a wake-up event.
            if (!containsAny(s, "opus", "ultra", "flagship")) return false;
        }
        return containsAny(s,
                "opus", "ultra", "flagship", "astra",
                "-pro", " pro", "pro-", "max",
                "gpt-5", "gpt-6", "gpt-7", "o3", "o4",
                "gemini-3", "gemini-4", "claude-4", "claude-5",
                "grok-4", "grok-5", "llama-4", "llama-5",
                "deepseek-v4", "deepseek-v5", "deepseek-r2", "deepseek-r3");
    }

    /** Variant ids like "vendor/model:free" are the same model wearing a price tag; skip them. */
    public static boolean isVariantId(String modelId) {
        return modelId != null && modelId.indexOf(':') >= 0;
    }

    private static boolean containsAny(String s, String... needles) {
        for (String n : needles) if (s.contains(n)) return true;
        return false;
    }
}
