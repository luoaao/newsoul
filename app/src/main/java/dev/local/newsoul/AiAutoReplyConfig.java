package dev.local.newsoul;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.LinkedHashSet;
import java.util.Set;

/** Master switch plus a per-conversation whitelist; both must be on before anything is sent. */
final class AiAutoReplyConfig {
    static final String MASTER = "ai_auto_reply_v1";
    static final String WHITELIST = "ai_auto_reply_whitelist_v1";

    static boolean master(Context context) {
        return PluginPreferences.get(context).getBoolean(MASTER, false);
    }

    static void setMaster(Context context, boolean value) {
        PreferenceChanges.putBoolean(PluginPreferences.get(context), MASTER, value);
    }

    /**
     * Whitelist entries are {@code account|sessionId}. Stored as a newline-joined string because
     * the shared preference writer only persists Boolean/Integer/String values.
     */
    static Set<String> entries(Context context) {
        String saved;
        try { saved = PluginPreferences.get(context).getString(WHITELIST, ""); }
        catch (ClassCastException legacySet) {
            // An earlier build may have written a Set under this key; treat it as empty.
            PluginPreferences.get(context).edit().remove(WHITELIST).apply();
            return new LinkedHashSet<>();
        }
        Set<String> result = new LinkedHashSet<>();
        if (saved.isEmpty()) return result;
        for (String line : saved.split("\\n")) {
            String value = line.trim();
            if (!value.isEmpty()) result.add(value);
        }
        return result;
    }

    private static String encode(Set<String> values) {
        StringBuilder out = new StringBuilder();
        for (String value : values) {
            if (value == null || value.isEmpty()) continue;
            if (out.length() > 0) out.append('\n');
            out.append(value);
        }
        return out.toString();
    }

    static boolean enabledFor(Context context, String account, String sessionId) {
        String key = AiAutoReplyRules.key(account, sessionId);
        return !key.isEmpty() && entries(context).contains(key);
    }

    static void setFor(Context context, String account, String sessionId, boolean enabled) {
        String key = AiAutoReplyRules.key(account, sessionId);
        if (key.isEmpty()) return;
        Set<String> values = entries(context);
        boolean changed = enabled ? values.add(key) : values.remove(key);
        if (!changed) return;
        PreferenceChanges.putString(PluginPreferences.get(context), WHITELIST, encode(values));
    }

    /** Sessions currently enabled for one account. */
    static Set<String> sessionsFor(Context context, String account) {
        Set<String> result = new LinkedHashSet<>();
        if (account == null || account.isEmpty()) return result;
        for (String key : entries(context)) {
            int split = key.indexOf('|');
            if (split > 0 && key.substring(0, split).equals(account)) result.add(key.substring(split + 1));
        }
        return result;
    }

    private AiAutoReplyConfig() {}
}
