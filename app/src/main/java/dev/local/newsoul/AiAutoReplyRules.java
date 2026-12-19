package dev.local.newsoul;

/**
 * Pure rules for per-conversation auto reply. No Android types so the offline tests can
 * exercise every branch that decides whether an incoming message may be answered.
 */
final class AiAutoReplyRules {
    /** Only ordinary incoming text/expression bodies are answered; receipts and media are not. */
    static boolean eligibleBody(int envelope, int type, boolean anonymous, int ack, int snap) {
        if (envelope != 1 || anonymous || ack != 0 || snap != 0) return false;
        return type == 1 || type == 8;
    }

    /** Stable whitelist key: one conversation under one account. */
    static String key(String account, String sessionId) {
        if (account == null || account.isEmpty() || sessionId == null || sessionId.isEmpty()) return "";
        return account + "|" + sessionId;
    }

    /** Every condition must hold at the moment of sending, not only when the message arrived. */
    static boolean mayReply(boolean masterEnabled, boolean perConversationEnabled, boolean optionEnabled,
            boolean sameConversationVisible, boolean composerEmpty, boolean noSendInFlight) {
        return masterEnabled && perConversationEnabled && optionEnabled
                && sameConversationVisible && composerEmpty && noSendInFlight;
    }

    /**
     * A burst of incoming bubbles should produce at most one reply. The quiet window must
     * elapse before the random human-like delay starts.
     */
    static long replyDelay(long quietMs, long minDelayMs, long maxDelayMs, long randomUnit) {
        if (quietMs < 0 || minDelayMs < 0 || maxDelayMs < minDelayMs) throw new IllegalArgumentException("Bad delay window");
        long span = maxDelayMs - minDelayMs;
        long offset = span == 0 ? 0 : Math.floorMod(randomUnit, span + 1);
        return quietMs + minDelayMs + offset;
    }

    private AiAutoReplyRules() {}
}
