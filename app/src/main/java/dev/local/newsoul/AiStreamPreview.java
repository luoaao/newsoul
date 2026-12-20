package dev.local.newsoul;

import java.util.ArrayList;
import java.util.List;

/**
 * Display-only recovery of candidate texts from a JSON document that is still streaming in.
 * The finished response is always validated again by AiReplyRules; nothing here reaches the
 * send path, so a guess about a half-written string can never become a message.
 */
final class AiStreamPreview {
    private AiStreamPreview() {}

    /** Candidate texts seen so far, in order. The last one may still be growing. */
    static List<String> candidates(String partial) {
        List<String> out = new ArrayList<>();
        if (partial == null || partial.isEmpty()) return out;
        int key = partial.indexOf("\"candidates\"");
        if (key < 0) return out;
        int i = partial.indexOf('[', key);
        if (i < 0) return out;
        i++;
        while (i < partial.length()) {
            i = skipSpace(partial, i);
            if (i >= partial.length()) break;
            char c = partial.charAt(i);
            if (c == ']') break;
            if (c == ',') { i++; continue; }
            if (c != '{') { i++; continue; }
            int end = closing(partial, i, '{', '}');
            String element = end < 0 ? partial.substring(i) : partial.substring(i, end + 1);
            String text = field(element, "text");
            if (text != null) out.add(text);
            if (end < 0) break;
            i = end + 1;
        }
        return out;
    }

    /**
     * The check.summary text seen so far, or null when absent. summary is emitted before the
     * candidates, so this gives the user something to read during the first part of the wait.
     */
    static String summary(String partial) {
        if (partial == null) return null;
        int key = partial.indexOf("\"summary\"");
        if (key < 0) return null;
        int colon = partial.indexOf(':', key + 9);
        if (colon < 0) return null;
        int value = skipSpace(partial, colon + 1);
        if (value >= partial.length() || partial.charAt(value) != '"') return null;
        int end = quoteEnd(partial, value + 1);
        return unescape(partial, value + 1, end < 0 ? partial.length() : end);
    }

    /** Index of the closing quote starting the string at {@code from}, or -1 if truncated. */
    private static int quoteEnd(String text, int from) {
        int i = from;
        while (i < text.length()) {
            char c = text.charAt(i++);
            if (c == '"') return i - 1;
            if (c == '\\' && i < text.length()) i++;
        }
        return -1;
    }

    /** The {@code name} string field of one JSON object fragment, or null when absent. */
    private static String field(String object, String name) {
        int depth = 0, i = 0;
        while (i < object.length()) {
            char c = object.charAt(i);
            if (c == '"') {
                int end = quoteEnd(object, i + 1);
                String key = unescape(object, i + 1, end < 0 ? object.length() : end);
                int at = end < 0 ? object.length() : skipSpace(object, end + 1);
                if (at < object.length() && object.charAt(at) == ':') {
                    int value = skipSpace(object, at + 1);
                    if (depth == 1 && key.equals(name)
                            && value < object.length() && object.charAt(value) == '"') {
                        int vEnd = quoteEnd(object, value + 1);
                        return unescape(object, value + 1, vEnd < 0 ? object.length() : vEnd);
                    }
                }
                i = end < 0 ? object.length() : end + 1;
                continue;
            }
            if (c == '{' || c == '[') depth++;
            else if (c == '}' || c == ']') depth--;
            i++;
        }
        return null;
    }

    private static int closing(String text, int from, char open, char close) {
        int depth = 0, i = from;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '"') {
                int end = quoteEnd(text, i + 1);
                i = end < 0 ? text.length() : end + 1;
                continue;
            }
            if (c == open) depth++;
            else if (c == close) { depth--; if (depth == 0) return i; }
            i++;
        }
        return -1;
    }

    private static String unescape(String text, int from, int to) {
        StringBuilder out = new StringBuilder();
        int i = from;
        while (i < to) {
            char c = text.charAt(i++);
            if (c != '\\') { out.append(c); continue; }
            if (i >= to) break;
            char e = text.charAt(i++);
            switch (e) {
                case '"': out.append('"'); break;
                case '\\': out.append('\\'); break;
                case '/': out.append('/'); break;
                case 'b': out.append('\b'); break;
                case 'f': out.append('\f'); break;
                case 'n': out.append('\n'); break;
                case 'r': out.append('\r'); break;
                case 't': out.append('\t'); break;
                case 'u':
                    if (i + 4 <= to) {
                        try { out.append((char) Integer.parseInt(text.substring(i, i + 4), 16)); }
                        catch (NumberFormatException partialHex) { /* truncated escape: stop cleanly */ }
                        i += 4;
                    } else { i = to; }
                    break;
                default: out.append(e);
            }
        }
        return out.toString();
    }

    private static int skipSpace(String text, int from) {
        int i = from;
        while (i < text.length() && " \t\r\n".indexOf(text.charAt(i)) >= 0) i++;
        return i;
    }
}
