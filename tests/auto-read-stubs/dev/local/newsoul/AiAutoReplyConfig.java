package dev.local.newsoul;

import android.content.Context;

/**
 * Minimal stand-in for the production auto-reply switch. The auto-read tests only exercise the
 * "switch off" path, so the master switch stays off and no scheduling is attempted.
 */
final class AiAutoReplyConfig {
    static Context lastContext;
    static boolean master(Context context) { lastContext = context; return false; }
}
