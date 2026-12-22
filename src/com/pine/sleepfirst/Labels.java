package com.pine.sleepfirst;

import android.content.Context;

/**
 * Localized vendor display names. Vendors.java stays Android-free (desktop-testable),
 * so the key -> string-resource mapping lives here.
 */
public final class Labels {
    private Labels() {}

    public static String vendorLabel(Context ctx, Vendors.Vendor v) {
        return vendorLabel(ctx, v.key);
    }

    public static String vendorLabel(Context ctx, String key) {
        int res = 0;
        if ("openai".equals(key)) res = R.string.vendor_openai;
        else if ("anthropic".equals(key)) res = R.string.vendor_anthropic;
        else if ("google".equals(key)) res = R.string.vendor_google;
        else if ("meta".equals(key)) res = R.string.vendor_meta;
        else if ("xai".equals(key)) res = R.string.vendor_xai;
        else if ("deepseek".equals(key)) res = R.string.vendor_deepseek;
        else if ("qwen".equals(key)) res = R.string.vendor_qwen;
        else if ("moonshot".equals(key)) res = R.string.vendor_moonshot;
        else if ("zhipu".equals(key)) res = R.string.vendor_zhipu;
        else if ("mistral".equals(key)) res = R.string.vendor_mistral;
        else if ("bytedance".equals(key)) res = R.string.vendor_bytedance;
        else if ("minimax".equals(key)) res = R.string.vendor_minimax;
        else if ("cohere".equals(key)) res = R.string.vendor_cohere;
        else if ("nvidia".equals(key)) res = R.string.vendor_nvidia;
        else if ("microsoft".equals(key)) res = R.string.vendor_microsoft;
        return res != 0 ? ctx.getString(res) : Vendors.labelForKey(key);
    }
}
