package dev.local.newsoul;

/** Minimal stand-in: the body filter is pure logic and needs no host objects. */
final class AiAutoReplyRules {
    static int calls;
    static boolean eligibleBody(int envelope, int type, boolean anonymous, int ack, int snap) {
        calls++;
        return false;
    }
}
