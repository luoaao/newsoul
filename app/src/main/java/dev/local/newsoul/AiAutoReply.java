package dev.local.newsoul;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Per-conversation auto reply. New messages are reported by the existing receive hook; this
 * class only decides when, and defers the actual generation/send to the same validated path a
 * manual candidate tap uses. Nothing is sent unless the conversation is whitelisted, the master
 * switch is on, and the chat page is currently visible with an empty composer.
 */
final class AiAutoReply {
    /** Quiet window before the random human-like delay; a burst of bubbles collapses into one reply. */
    private static final long QUIET_MS = 4000L;
    private static final long MIN_DELAY_MS = 8000L;
    private static final long MAX_DELAY_MS = 25000L;
    /** Only guards against the same burst re-scheduling itself; must not block a new reply. */
    private static final long RETRY_COOLDOWN_MS = 3000L;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final AtomicInteger SEQUENCE = new AtomicInteger();
    private static final Map<String, Pending> PENDING = new HashMap<>();
    private static final Map<String, Long> LAST_ATTEMPT = new HashMap<>();
    /** Set while a generation/send is running for a conversation, so a second message cannot double-reply. */
    private static final java.util.Set<String> WORKING = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    /** The chat page currently resumed; auto reply never targets a stale Activity. */
    private static volatile WeakReference<Activity> VISIBLE = new WeakReference<>(null);

    static void onChatResumed(Activity activity) { VISIBLE = new WeakReference<>(activity); }

    static void onChatPaused(Activity activity) {
        Activity current = VISIBLE.get();
        if (current == activity) VISIBLE = new WeakReference<>(null);
    }

    static Activity visibleChat() {
        Activity activity = VISIBLE.get();
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return null;
        if (!"cn.soulapp.android.component.chat.ConversationActivity".equals(activity.getClass().getName())) return null;
        return activity;
    }

    private static final class Pending {
        final int id = SEQUENCE.incrementAndGet();
        final String key;
        Runnable token;
        Pending(String key) { this.key = key; }
    }

    /** Called from the receive hook on any thread. Never generates on this thread. */
    static void onIncoming(String account, String sessionId, String peer) {
        String key = AiAutoReplyRules.key(account, sessionId);
        android.util.Log.i("SoulHook102", "AI auto reply incoming key=" + key
                + " visible=" + (visibleChat() != null));
        if (key.isEmpty()) return;
        Activity activity = visibleChat();
        if (activity == null) return;
        WeakReference<Activity> ref = new WeakReference<>(activity);
        MAIN.post(() -> schedule(ref.get(), key, account, sessionId, peer));
    }

    private static void schedule(Activity activity, String key, String account, String sessionId, String peer) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        boolean master = AiAutoReplyConfig.master(activity);
        boolean listed = AiAutoReplyConfig.enabledFor(activity, account, sessionId);
        boolean ai = AiReplyConfig.enabled(activity) && AiReplyConfig.hasSelectedKey(activity);
        boolean same = sameVisible(activity, sessionId);
        boolean empty = composerEmpty(activity);
        boolean idle = !AiReplyUi.sending(activity);
        android.util.Log.i("SoulHook102", "AI auto reply gate master=" + master + " listed=" + listed
                + " ai=" + ai + " same=" + same + " empty=" + empty + " idle=" + idle);
        if (!AiAutoReplyRules.mayReply(master, listed, ai, same, empty, idle)) return;
        Long last = LAST_ATTEMPT.get(key);
        long now = SystemClock.elapsedRealtime();
        if (last != null && now - last < RETRY_COOLDOWN_MS) {
            android.util.Log.i("SoulHook102", "AI auto reply skipped: cooldown " + (now - last) + "ms");
            return;
        }
        Pending pending = new Pending(key);
        Pending previous = PENDING.put(key, pending);
        if (previous != null && previous.token != null) MAIN.removeCallbacks(previous.token);
        long delay = AiAutoReplyRules.replyDelay(QUIET_MS, MIN_DELAY_MS, MAX_DELAY_MS,
                java.util.concurrent.ThreadLocalRandom.current().nextLong());
        android.util.Log.i("SoulHook102", "AI auto reply scheduled in " + delay + "ms");
        pending.token = () -> fire(pending, account, sessionId, peer);
        MAIN.postDelayed(pending.token, delay);
    }

    private static void fire(Pending pending, String account, String sessionId, String peer) {
        if (PENDING.get(pending.key) != pending) return;
        PENDING.remove(pending.key);
        Activity activity = AiReplyUi.currentConversation();
        if (activity == null) { android.util.Log.i("SoulHook102", "AI auto reply skipped: no visible chat"); return; }
        String key = AiAutoReplyRules.key(account, sessionId);
        if (!AiAutoReplyRules.mayReply(AiAutoReplyConfig.master(activity),
                AiAutoReplyConfig.enabledFor(activity, account, sessionId),
                AiReplyConfig.enabled(activity) && AiReplyConfig.hasSelectedKey(activity),
                sameVisible(activity, sessionId), composerEmpty(activity), !AiReplyUi.sending(activity))) {
            android.util.Log.i("SoulHook102", "AI auto reply skipped: state changed");
            return;
        }
        if (!WORKING.add(key)) { android.util.Log.i("SoulHook102", "AI auto reply skipped: already working"); return; }
        LAST_ATTEMPT.put(key, SystemClock.elapsedRealtime());
        AiReplyUi.autoReplyOnce(activity, sessionId, new Consumer<String>() {
            @Override public void accept(String message) {
                WORKING.remove(key);
                if (message != null && !message.isEmpty())
                    android.util.Log.i("SoulHook102", "AI auto reply result: " + message);
            }
        });
    }

    /** Cancel any pending reply for one conversation (user just turned it off). */
    static void resetConversation(String account, String sessionId) {
        String key = AiAutoReplyRules.key(account, sessionId);
        Pending pending = PENDING.remove(key);
        if (pending != null && pending.token != null) MAIN.removeCallbacks(pending.token);
        LAST_ATTEMPT.remove(key);
        WORKING.remove(key);
    }

    /** Whitelisted conversations are cleared when the user turns the master switch off. */
    static void clearAll() {
        MAIN.removeCallbacksAndMessages(null);
        PENDING.clear();
        LAST_ATTEMPT.clear();
        WORKING.clear();
    }

    private static boolean sameVisible(Activity activity, String sessionId) {
        try {
            AiChatContext.Identity identity = AiChatContext.currentIdentity(activity);
            return identity.sessionId.equals(sessionId);
        } catch (Exception ignored) { return false; }
    }

    private static boolean composerEmpty(Activity activity) {
        android.widget.EditText input = AiReplyUi.composer(activity);
        return input != null && input.length() == 0;
    }

    private AiAutoReply() {}
}
