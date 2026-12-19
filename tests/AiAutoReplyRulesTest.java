package dev.local.newsoul;

/** Offline checks for the auto-reply gating rules; no host, no network, no sending. */
public final class AiAutoReplyRulesTest {
    public static void main(String[] args) {
        bodies();
        keys();
        gating();
        delays();
        System.out.println("AiAutoReplyRulesTest: body filter, whitelist key, gating and delay window passed");
    }

    private static void bodies() {
        require(AiAutoReplyRules.eligibleBody(1, 1, false, 0, 0), "plain incoming text");
        require(AiAutoReplyRules.eligibleBody(1, 8, false, 0, 0), "incoming expression");
        require(!AiAutoReplyRules.eligibleBody(1, 2, false, 0, 0), "image body is not auto answered");
        require(!AiAutoReplyRules.eligibleBody(1, 3, false, 0, 0), "image set is not auto answered");
        require(!AiAutoReplyRules.eligibleBody(1, 4, false, 0, 0), "video body is not auto answered");
        require(!AiAutoReplyRules.eligibleBody(1, 5, false, 0, 0), "audio body is not auto answered");
        require(!AiAutoReplyRules.eligibleBody(2, 1, false, 0, 0), "non-envelope is not auto answered");
        require(!AiAutoReplyRules.eligibleBody(1, 1, true, 0, 0), "anonymous is excluded");
        require(!AiAutoReplyRules.eligibleBody(1, 1, false, 1, 0), "already acknowledged is excluded");
        require(!AiAutoReplyRules.eligibleBody(1, 1, false, 0, 1), "snap chat is excluded");
    }

    private static void keys() {
        require("a|s".equals(AiAutoReplyRules.key("a", "s")), "joined key");
        require("".equals(AiAutoReplyRules.key(null, "s")), "missing account");
        require("".equals(AiAutoReplyRules.key("a", "")), "missing session");
        require(!AiAutoReplyRules.key("ab", "c").equals(AiAutoReplyRules.key("a", "bc")), "no delimiter collision");
    }

    private static void gating() {
        require(AiAutoReplyRules.mayReply(true, true, true, true, true, true), "all conditions");
        for (int i = 0; i < 6; i++) {
            final int drop = i;
            require(!AiAutoReplyRules.mayReply(drop != 0, drop != 1, drop != 2, drop != 3, drop != 4, drop != 5),
                    "single failing condition blocks: " + i);
        }
    }

    private static void delays() {
        require(AiAutoReplyRules.replyDelay(4000L, 8000L, 25000L, 0L) == 12000L, "lower bound lands on min");
        require(AiAutoReplyRules.replyDelay(4000L, 8000L, 25000L, 17000L) == 29000L, "upper bound lands on max");
        require(AiAutoReplyRules.replyDelay(0L, 5000L, 5000L, 99999L) == 5000L, "flat window ignores random");
        long a = AiAutoReplyRules.replyDelay(4000L, 8000L, 25000L, 123456789L);
        require(a >= 12000L && a <= 29000L, "delay stays inside the window");
        require(AiAutoReplyRules.replyDelay(4000L, 8000L, 25000L, -5L) >= 12000L, "negative unit still bounded");
        try { AiAutoReplyRules.replyDelay(4000L, 25000L, 8000L, 0L); throw new AssertionError("reversed window accepted"); }
        catch (IllegalArgumentException expected) { }
    }

    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private AiAutoReplyRulesTest() {}
}
