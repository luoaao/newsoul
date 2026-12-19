package dev.local.newsoul;

import org.json.*;
import java.util.*;

/**
 * User-defined reply styles: a named list the panel offers next to the presets, managed from
 * settings. Pure data and rules so the offline tests can cover every branch without Android.
 */
final class AiStyleRules {
    static final int MAX_STYLES = 12;
    static final int MAX_LABEL = 12;
    static final int MAX_INSTRUCTION = 400;

    static final class Entry {
        final String id, label, instruction;
        private Entry(String id, String label, String instruction) {
            this.id = id; this.label = label; this.instruction = instruction;
        }
    }

    static final class Library {
        final List<Entry> entries;
        private Library(List<Entry> entries) {
            this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
        }
        Entry find(String id) {
            if (id == null) return null;
            for (Entry entry : entries) if (entry.id.equals(id)) return entry;
            return null;
        }
    }

    static Library empty() { return new Library(Collections.emptyList()); }

    static Library read(String raw) {
        if (raw == null || raw.isEmpty()) return empty();
        if (raw.length() > 20000) throw new IllegalArgumentException("自定义风格数据过大，未修改原数据");
        try {
            JSONObject root = new JSONObject(raw);
            if (!(root.get("version") instanceof Integer) || root.getInt("version") != 1)
                throw new IllegalArgumentException("自定义风格格式不兼容，未修改原数据");
            JSONArray rows = root.getJSONArray("styles");
            if (rows.length() > MAX_STYLES) throw new IllegalArgumentException("自定义风格数量过多");
            List<Entry> entries = new ArrayList<>();
            Set<String> ids = new HashSet<>(), labels = new HashSet<>();
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                String id = row.getString("id");
                String label = cleanLabel(row.getString("label"));
                String instruction = cleanInstruction(row.getString("instruction"));
                if (!id.matches("[a-zA-Z0-9-]{1,64}") || !ids.add(id))
                    throw new IllegalArgumentException("自定义风格记录异常，未修改原数据");
                if (!labels.add(label)) throw new IllegalArgumentException("自定义风格存在重名，未修改原数据");
                entries.add(new Entry(id, label, instruction));
            }
            return new Library(entries);
        } catch (JSONException malformed) {
            throw new IllegalArgumentException("自定义风格数据损坏，未修改原数据");
        }
    }

    static String encode(Library library) {
        try {
            JSONArray rows = new JSONArray();
            for (Entry entry : library.entries)
                rows.put(new JSONObject().put("id", entry.id).put("label", entry.label)
                        .put("instruction", entry.instruction));
            String result = new JSONObject().put("version", 1).put("styles", rows).toString();
            if (result.length() > 20000) throw new IllegalArgumentException("自定义风格数据过大，请减少内容");
            return result;
        } catch (JSONException impossible) {
            throw new IllegalArgumentException("自定义风格保存失败");
        }
    }

    /** Add when {@code id} is null, otherwise replace that entry; labels stay unique. */
    static Library save(Library library, String id, String label, String instruction) {
        String cleanLabel = cleanLabel(label);
        String cleanBody = cleanInstruction(instruction);
        Entry previous = library.find(id);
        if (id != null && previous == null) throw new IllegalArgumentException("自定义风格已变更，请重新打开");
        if (previous == null && library.entries.size() >= MAX_STYLES)
            throw new IllegalArgumentException("最多保存 " + MAX_STYLES + " 个自定义风格，请先删除");
        for (Entry entry : library.entries)
            if (entry != previous && entry.label.equals(cleanLabel))
                throw new IllegalArgumentException("已有同名风格「" + cleanLabel + "」，请换个名字");
        Entry next = new Entry(previous == null ? UUID.randomUUID().toString() : id, cleanLabel, cleanBody);
        List<Entry> all = new ArrayList<>(library.entries);
        if (previous == null) all.add(next); else all.set(all.indexOf(previous), next);
        return new Library(all);
    }

    static Library delete(Library library, String id) {
        Entry previous = library.find(id);
        if (previous == null) throw new IllegalArgumentException("自定义风格已变更，请刷新后再删除");
        List<Entry> all = new ArrayList<>(library.entries);
        all.remove(previous);
        return new Library(all);
    }

    static String cleanLabel(String value) {
        if (value == null) throw new IllegalArgumentException("请填写风格名称");
        String result = value.trim().replace("\n", " ").replace("\r", " ");
        if (result.isEmpty()) throw new IllegalArgumentException("请填写风格名称");
        if (result.length() > MAX_LABEL) throw new IllegalArgumentException("风格名称最多 " + MAX_LABEL + " 个字");
        return result;
    }

    static String cleanInstruction(String value) {
        if (value == null) throw new IllegalArgumentException("请填写风格说明");
        String result = value.trim();
        if (result.isEmpty()) throw new IllegalArgumentException("请填写风格说明");
        if (result.length() > MAX_INSTRUCTION)
            throw new IllegalArgumentException("风格说明最多 " + MAX_INSTRUCTION + " 个字");
        return result;
    }

    private AiStyleRules() {}
}
