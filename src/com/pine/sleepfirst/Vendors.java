package com.pine.sleepfirst;

/** Model vendors the user can follow. Prefixes are OpenRouter catalogue id prefixes. */
public final class Vendors {
    public static final class Vendor {
        public final String key;       // stable primary key stored in prefs
        public final String label;     // English fallback; UI uses Labels.vendorLabel()
        public final String[] prefixes;
        public final boolean defaultOn;
        Vendor(String key, String label, boolean defaultOn, String... prefixes) {
            this.key = key; this.label = label; this.defaultOn = defaultOn; this.prefixes = prefixes;
        }
    }

    public static final Vendor[] ALL = new Vendor[] {
        new Vendor("openai",     "OpenAI",        true,  "openai"),
        new Vendor("anthropic",  "Anthropic",     true,  "anthropic"),
        new Vendor("google",     "Google",        true,  "google"),
        new Vendor("meta",       "Meta",          false, "meta-llama", "meta"),
        new Vendor("xai",        "xAI",           false, "x-ai", "xai"),
        new Vendor("deepseek",   "DeepSeek",      true,  "deepseek"),
        new Vendor("qwen",       "Alibaba Qwen",      true,  "qwen", "alibaba"),
        new Vendor("moonshot",   "Moonshot Kimi", false, "moonshotai", "moonshot"),
        new Vendor("zhipu",      "Zhipu",           false, "z-ai", "thudm", "zhipu"),
        new Vendor("mistral",    "Mistral",       false, "mistralai", "mistral"),
        new Vendor("bytedance",  "ByteDance",        false, "bytedance-seed", "bytedance"),
        new Vendor("minimax",    "MiniMax",       false, "minimax"),
        new Vendor("cohere",     "Cohere",        false, "cohere"),
        new Vendor("nvidia",     "NVIDIA",        false, "nvidia"),
        new Vendor("microsoft",  "Microsoft",     false, "microsoft"),
    };

    private Vendors() {}

    /** Returns the vendor key for an OpenRouter model id like "anthropic/claude-...", or null. */
    public static String keyForModelId(String modelId) {
        if (modelId == null) return null;
        int slash = modelId.indexOf('/');
        if (slash <= 0) return null;
        String prefix = modelId.substring(0, slash).toLowerCase();
        for (Vendor v : ALL) {
            for (String p : v.prefixes) {
                if (p.equals(prefix)) return v.key;
            }
        }
        return null;
    }

    public static String labelForKey(String key) {
        for (Vendor v : ALL) if (v.key.equals(key)) return v.label;
        return key;
    }
}
