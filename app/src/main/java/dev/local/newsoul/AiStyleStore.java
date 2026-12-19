package dev.local.newsoul;

import android.content.Context;
import android.content.SharedPreferences;

/** Local namespace for user styles; deliberately outside the config export allowlist. */
final class AiStyleStore {
    private static SharedPreferences preferences(Context context) {
        return TransactionalPreferences.wrap(context.getSharedPreferences(
                "newsoul_ai_styles_v1", Context.MODE_PRIVATE));
    }

    static synchronized AiStyleRules.Library read(Context context) {
        return AiStyleRules.read(preferences(context).getString("styles", ""));
    }

    static synchronized AiStyleRules.Library save(Context context, String id, String label, String instruction) {
        AiStyleRules.Library next = AiStyleRules.save(read(context), id, label, instruction);
        write(context, next);
        return next;
    }

    static synchronized AiStyleRules.Library delete(Context context, String id) {
        AiStyleRules.Library next = AiStyleRules.delete(read(context), id);
        write(context, next);
        return next;
    }

    /** Persist an already-validated library, used by the one-time legacy import. */
    static synchronized void writeLibrary(Context context, AiStyleRules.Library library) {
        write(context, library);
    }

    private static void write(Context context, AiStyleRules.Library library) {
        if (!preferences(context).edit().putString("styles", AiStyleRules.encode(library)).commit())
            throw new IllegalStateException("保存失败，请重试");
    }

    private AiStyleStore() {}
}
