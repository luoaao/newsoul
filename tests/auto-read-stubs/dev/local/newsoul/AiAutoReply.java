package dev.local.newsoul;

/** Minimal stand-in: records scheduling attempts so tests can assert none happened. */
final class AiAutoReply {
    static int scheduled;
    static void onIncoming(String account, String sessionId, String peer) { scheduled++; }
}
