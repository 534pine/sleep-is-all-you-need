package com.pine.sleepfirst;

/** Desktop self-check for the pure logic. Run via ./build.sh --test */
public class LogicTest {
    private static int failures = 0;

    private static void check(String name, boolean actual, boolean expected) {
        if (actual != expected) {
            failures++;
            System.out.println("FAIL " + name + ": expected " + expected + " got " + actual);
        } else {
            System.out.println("ok   " + name);
        }
    }

    public static void main(String[] args) {
        // Quiet hours wrapping midnight: 22 -> 8
        check("quiet 23h", Logic.isQuietHour(23, 22, 8), true);
        check("quiet 0h", Logic.isQuietHour(0, 22, 8), true);
        check("quiet 7h", Logic.isQuietHour(7, 22, 8), true);
        check("awake 8h", Logic.isQuietHour(8, 22, 8), false);
        check("awake 12h", Logic.isQuietHour(12, 22, 8), false);
        check("awake 21h", Logic.isQuietHour(21, 22, 8), false);
        // Same-day window
        check("quiet 13h in 12-14", Logic.isQuietHour(13, 12, 14), true);
        check("awake 14h in 12-14", Logic.isQuietHour(14, 12, 14), false);
        // start == end means never quiet
        check("never quiet", Logic.isQuietHour(3, 8, 8), false);

        // Flagship heuristic
        check("opus flagship", Logic.isFlagship("anthropic/claude-opus-5", "Claude Opus 5"), true);
        check("pro flagship", Logic.isFlagship("google/gemini-3-pro", "Gemini 3 Pro"), true);
        check("gpt major flagship", Logic.isFlagship("openai/gpt-6-astra", "GPT-6 Astra"), true);
        check("flash not flagship", Logic.isFlagship("google/gemini-3-flash", "Gemini 3 Flash"), false);
        check("mini not flagship", Logic.isFlagship("openai/gpt-6-mini", "GPT-6 Mini"), false);
        check("plain model not flagship", Logic.isFlagship("deepseek/deepseek-chat", "DeepSeek Chat"), false);

        // Variant ids
        check("free variant", Logic.isVariantId("deepseek/deepseek-chat:free"), true);
        check("base id", Logic.isVariantId("deepseek/deepseek-chat"), false);

        // Vendor prefix mapping
        check("openai prefix", "openai".equals(Vendors.keyForModelId("openai/gpt-6")), true);
        check("meta prefix", "meta".equals(Vendors.keyForModelId("meta-llama/llama-4")), true);
        check("xai prefix", "xai".equals(Vendors.keyForModelId("x-ai/grok-4")), true);
        check("qwen prefix", "qwen".equals(Vendors.keyForModelId("qwen/qwen3-max")), true);
        check("bytedance prefix", "bytedance".equals(Vendors.keyForModelId("bytedance-seed/seed-1")), true);
        check("unknown prefix", Vendors.keyForModelId("someone/whatever") == null, true);
        check("no slash", Vendors.keyForModelId("whatever") == null, true);

        if (failures > 0) {
            System.out.println(failures + " FAILURES");
            System.exit(1);
        }
        System.out.println("ALL TESTS PASSED");
    }
}
