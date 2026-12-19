package dev.local.newsoul;

import android.content.Context;
import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

/**
 * The style library: user styles join the picker, stay unique, survive edits and deletes, and
 * a deleted style falls back to a preset instead of leaving the request with no style.
 */
public final class AiStyleLibraryTest {
    private static final Map<String,Map<String,Object>> STORES = new HashMap<>();

    private static Map<String,Object> storeOf(String name) {
        return STORES.computeIfAbsent(name, ignored -> new HashMap<>());
    }

    private static SharedPreferences prefs(String name) {
        final Map<String,Object> rows = storeOf(name);
        return (SharedPreferences) Proxy.newProxyInstance(AiStyleLibraryTest.class.getClassLoader(),
                new Class<?>[]{SharedPreferences.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getAll": return new HashMap<>(rows);
                        case "contains": return rows.containsKey(args[0]);
                        case "getString": case "getBoolean": case "getInt":
                        case "getLong": case "getFloat": case "getStringSet":
                            return rows.getOrDefault(args[0], args[1]);
                        case "edit": return editor(rows);
                        case "registerOnSharedPreferenceChangeListener":
                        case "unregisterOnSharedPreferenceChangeListener": return null;
                        default: throw new AssertionError(method.getName());
                    }
                });
    }

    private static SharedPreferences.Editor editor(final Map<String,Object> rows) {
        Map<String,Object> pending = new HashMap<>(rows);
        return (SharedPreferences.Editor) Proxy.newProxyInstance(AiStyleLibraryTest.class.getClassLoader(),
                new Class<?>[]{SharedPreferences.Editor.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "putString": case "putBoolean": case "putInt":
                        case "putLong": case "putFloat": case "putStringSet":
                            pending.put((String) args[0], args[1]); return proxy;
                        case "remove": pending.remove(args[0]); return proxy;
                        case "clear": pending.clear(); return proxy;
                        case "commit": rows.clear(); rows.putAll(pending); return true;
                        case "apply": rows.clear(); rows.putAll(pending); return null;
                        default: throw new AssertionError(method.getName());
                    }
                });
    }

    public static void main(String[] args) throws Exception {
        Context context = new Context() {
            @Override public SharedPreferences getSharedPreferences(String name, int mode) { return prefs(name); }
        };

        // Empty by default; every preset is still offered.
        require(AiStyleStore.read(context).entries.isEmpty(), "starts empty");
        AiWritingRules.Mode reply = AiWritingRules.Mode.REPLY;
        require(AiWritingRules.choices(reply, AiStyleStore.read(context)).size()
                == AiWritingRules.styles(reply).length, "presets only when library is empty");

        // Adding a style makes it a pickable choice after the presets.
        AiStyleRules.Library lib = AiStyleStore.save(context, null, "云南方言", "短句，偶尔用么、嘎、整囊");
        require(lib.entries.size() == 1, "one style stored");
        java.util.List<AiWritingRules.Choice> choices = AiWritingRules.choices(reply, lib);
        require(choices.size() == AiWritingRules.styles(reply).length + 1, "custom appended to presets");
        AiWritingRules.Choice last = choices.get(choices.size() - 1);
        require(last.isCustom() && "云南方言".equals(last.label()), "custom is last and labelled");
        require(last.id().startsWith("custom:"), "custom id namespaced");

        // Selecting it drives the prompt with the user's own instruction.
        saveChoice(context, reply, last);
        require(selectedChoice(context, reply, lib).isCustom(), "custom selected");
        AiWritingRules.Custom custom = customFor(context, reply, lib);
        require(custom != null && custom.instruction.contains("整囊"), "custom instruction carried");
        String prompt = AiWritingRules.systemRules("BASE", reply, AiWritingRules.Style.DEFAULT,
                AiWritingRules.Length.AUTO, custom);
        require(prompt.contains("自定义「云南方言」"), "custom style reaches prompt");

        // Choosing a preset afterwards needs no cleanup step: presets simply win.
        AiWritingRules.Choice preset = AiWritingRules.choices(reply, lib).get(0);
        saveChoice(context, reply, preset);
        require(!selectedChoice(context, reply, lib).isCustom(), "preset selected again");
        require(customFor(context, reply, lib) == null, "no custom when preset selected");

        // Duplicate labels are rejected so the picker cannot show two identical entries.
        AiStyleRules.Library two = AiStyleStore.save(context, null, "简短", "越短越好");
        rejects(() -> AiStyleStore.save(context, null, "简短", "另一段说明"), "duplicate label rejected");
        rejects(() -> AiStyleStore.save(context, null, "  ", "x"), "blank label rejected");
        rejects(() -> AiStyleStore.save(context, null, "名字", "   "), "blank instruction rejected");
        rejects(() -> AiStyleStore.save(context, null, "很长很长很长很长很长的名字", "x"), "long label rejected");

        // Editing keeps the id, so a selected style follows the edit.
        AiStyleRules.Entry brief = two.entries.get(1);
        AiStyleRules.Library edited = AiStyleStore.save(context, brief.id, "简短", "越短越好，最多一句");
        require(edited.find(brief.id) != null, "edit keeps id");
        require("越短越好，最多一句".equals(edited.find(brief.id).instruction), "edit updated body");

        // Library round-trips through JSON without loss.
        String encoded = AiStyleRules.encode(edited);
        AiStyleRules.Library decoded = AiStyleRules.read(encoded);
        require(decoded.entries.size() == edited.entries.size(), "round-trip count");
        require(decoded.entries.get(0).instruction.equals(edited.entries.get(0).instruction), "round-trip body");

        // Deleting the selected style falls back to the default preset rather than breaking.
        AiStyleRules.Entry target = AiStyleStore.read(context).entries.get(0);
        saveChoice(context, reply, AiWritingRules.Choice.custom(target));
        require(selectedChoice(context, reply, AiStyleStore.read(context)).isCustom(), "selected");
        AiStyleRules.Library afterDelete = AiStyleStore.delete(context, target.id);
        AiWritingRules.Choice fallback = selectedChoice(context, reply, afterDelete);
        require(!fallback.isCustom() && fallback.preset == AiWritingRules.Style.DEFAULT,
                "deleted style falls back to default preset");

        // Corrupt or oversized payloads are refused instead of half-applied.
        rejects(() -> AiStyleRules.read("not json"), "corrupt rejected");
        rejects(() -> AiStyleRules.read("{\"version\":9,\"styles\":[]}"), "wrong version rejected");
        rejects(() -> AiStyleRules.read("{\"version\":1,\"styles\":[{\"id\":\"a\",\"label\":\"x\",\"instruction\":\"y\"},"
                + "{\"id\":\"b\",\"label\":\"x\",\"instruction\":\"z\"}]}"), "duplicate label in payload rejected");

        // Both modes can hold different selections from the same library.
        AiWritingRules.Mode rewrite = AiWritingRules.Mode.REWRITE;
        AiStyleRules.Entry shared = AiStyleStore.read(context).entries.get(0);
        saveChoice(context, rewrite, AiWritingRules.Choice.custom(shared));
        require(selectedChoice(context, rewrite, AiStyleStore.read(context)).isCustom(), "rewrite custom");
        require(!selectedChoice(context, reply, AiStyleStore.read(context)).isCustom(),
                "reply keeps its own selection");

        System.out.println("AiStyleLibraryTest: picker merge, uniqueness, edit, delete fallback, corrupt rejection passed");
    }

    /**
     * Mirrors AiReplyConfig's selection rules without pulling in the credential machinery:
     * one stored id per mode, resolved through AiWritingRules.choice, defaulting to the preset.
     */
    private static final Map<String,String> SELECTED = new HashMap<>();

    private static void saveChoice(Context context, AiWritingRules.Mode mode, AiWritingRules.Choice choice) {
        SELECTED.put(mode.name(), choice.id());
    }

    private static AiWritingRules.Choice selectedChoice(Context context, AiWritingRules.Mode mode,
            AiStyleRules.Library library) {
        AiWritingRules.Choice choice = AiWritingRules.choice(SELECTED.get(mode.name()), mode, library);
        if (choice != null) return choice;
        return AiWritingRules.Choice.preset(mode == AiWritingRules.Mode.REWRITE
                ? AiWritingRules.Style.CONSIDERATE : AiWritingRules.Style.DEFAULT);
    }

    private static AiWritingRules.Custom customFor(Context context, AiWritingRules.Mode mode,
            AiStyleRules.Library library) {
        AiWritingRules.Choice choice = selectedChoice(context, mode, library);
        return choice.isCustom() ? new AiWritingRules.Custom(choice.custom.label, choice.custom.instruction) : null;
    }

    private static void rejects(Runnable action, String message) {
        try { action.run(); } catch (RuntimeException expected) { return; }
        throw new AssertionError(message);
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
