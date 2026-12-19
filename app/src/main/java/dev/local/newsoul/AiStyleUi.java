package dev.local.newsoul;

import android.app.Activity;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;

/**
 * Backend management of the user's own reply styles. Lives outside the chat panel so styles can
 * be created and edited from Soul's main settings, without opening the conversation panel.
 */
final class AiStyleUi {
    /** Called after any change so an open panel can re-resolve its selection. */
    interface Listener { void changed(); }

    static void showManager(Activity activity, boolean dark, Listener listener) {
        showManager(activity, dark, listener, null);
    }

    private static void showManager(final Activity activity, final boolean dark,
            final Listener listener, final Runnable onClose) {
        final SettingsUi.MenuPanel manager = new SettingsUi.MenuPanel(activity, dark);
        manager.help = "添加的风格会出现在面板的风格列表里，可直接选来用\n同一个风格在「帮我回复」和「帮我改写」里都能选";
        LinearLayout body = manager.body;
        LinearLayout card = new LinearLayout(manager.context);
        card.setOrientation(LinearLayout.VERTICAL);
        UiAppearance.bind(card, AiReplyComponents.cardBackground(manager));
        card.setPadding(dp(manager, 12), dp(manager, 4), dp(manager, 12), dp(manager, 8));
        LinearLayout list = new LinearLayout(manager.context);
        list.setOrientation(LinearLayout.VERTICAL);
        card.addView(list, new LinearLayout.LayoutParams(-1, -2));

        AiStyleRules.Library library = AiStyleStore.read(activity);
        if (library.entries.isEmpty()) {
            TextView empty = SettingsUi.label(manager.context,
                    "还没有自定义风格；添加后会出现在风格列表最后", 12, manager.secondary);
            empty.setPadding(0, dp(manager, 8), 0, dp(manager, 8));
            list.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        }
        for (final AiStyleRules.Entry entry : library.entries) {
            LinearLayout row = new LinearLayout(manager.context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(manager, 48));
            TextView name = SettingsUi.label(manager.context, entry.label, 14, manager.foreground);
            name.setMaxLines(1);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            TextView edit = chip(manager, "编辑", () -> {
                close(manager);
                showEditor(activity, dark, entry, listener);
            });
            row.addView(edit, new LinearLayout.LayoutParams(-2, -2));
            TextView remove = chip(manager, "删除", () -> {
                close(manager);
                confirmDelete(activity, dark, entry, listener);
            });
            row.addView(remove, new LinearLayout.LayoutParams(-2, -2));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.topMargin = dp(manager, 4);
            list.addView(row, rp);
        }
        body.addView(card, new LinearLayout.LayoutParams(-1, -2));

        TextView add = chip(manager, "添加风格", () -> {
            close(manager);
            showEditor(activity, dark, null, listener);
        });
        SettingsUi.addInfoActionPair(manager, body,
                chip(manager, "关闭", () -> { close(manager); if (onClose != null) onClose.run(); }), add);
        manager.show("自定义风格", "关闭");
        manager.dialog.setOnDismissListener(d -> { if (onClose != null) onClose.run(); });
    }

    private static void confirmDelete(final Activity activity, final boolean dark,
            final AiStyleRules.Entry entry, final Listener listener) {
        final SettingsUi.MenuPanel confirm = new SettingsUi.MenuPanel(activity, dark);
        confirm.help = "删除后不可恢复";
        LinearLayout card = new LinearLayout(confirm.context);
        card.setOrientation(LinearLayout.VERTICAL);
        UiAppearance.bind(card, AiReplyComponents.cardBackground(confirm));
        card.setPadding(dp(confirm, 12), dp(confirm, 4), dp(confirm, 12), dp(confirm, 8));
        TextView text = SettingsUi.label(confirm.context,
                "「" + entry.label + "」会从风格列表里消失；如果正在用它，会回到默认风格",
                14, confirm.foreground);
        text.setLineSpacing(dp(confirm, 3), 1f);
        card.addView(text, new LinearLayout.LayoutParams(-1, -2));
        confirm.body.addView(card, new LinearLayout.LayoutParams(-1, -2));

        TextView remove = chip(confirm, "删除", () -> {
            try {
                AiStyleStore.delete(activity, entry.id);
                toast(activity, "已删除风格：" + entry.label);
            } catch (RuntimeException error) {
                toast(activity, error.getMessage() == null ? "删除失败" : error.getMessage());
            }
            close(confirm);
            if (listener != null) listener.changed();
        });
        SettingsUi.addInfoActionPair(confirm, confirm.body,
                chip(confirm, "取消", () -> close(confirm)), remove);
        confirm.show("删除风格", "关闭");
    }

    private static void showEditor(final Activity activity, final boolean dark,
            final AiStyleRules.Entry existing, final Listener listener) {
        final SettingsUi.MenuPanel editor = new SettingsUi.MenuPanel(activity, dark);
        editor.help = "名称会显示在面板的风格里；说明写「怎么说话」，会随每次生成一起发给模型";
        LinearLayout card = new LinearLayout(editor.context);
        card.setOrientation(LinearLayout.VERTICAL);
        UiAppearance.bind(card, AiReplyComponents.cardBackground(editor));
        card.setPadding(dp(editor, 12), dp(editor, 4), dp(editor, 12), dp(editor, 8));

        final EditText name = new EditText(editor.context);
        name.setHint("名称，如：云南方言");
        name.setTextSize(14);
        name.setSingleLine(true);
        name.setTextColor(editor.foreground);
        name.setHintTextColor(editor.secondary);
        name.setInputType(InputType.TYPE_CLASS_TEXT);
        name.setFilters(new android.text.InputFilter[]{
                new android.text.InputFilter.LengthFilter(AiStyleRules.MAX_LABEL)});
        card.addView(name, new LinearLayout.LayoutParams(-1, -2));

        final EditText rule = new EditText(editor.context);
        rule.setHint("怎么说话，如：短句，偶尔用么、嘎、整囊这类云南口语，多点玩梗");
        rule.setTextSize(14);
        rule.setMinLines(3);
        rule.setMaxLines(6);
        rule.setTextColor(editor.foreground);
        rule.setHintTextColor(editor.secondary);
        rule.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        rule.setFilters(new android.text.InputFilter[]{
                new android.text.InputFilter.LengthFilter(AiStyleRules.MAX_INSTRUCTION)});
        card.addView(rule, new LinearLayout.LayoutParams(-1, -2));
        if (existing != null) {
            name.setText(existing.label);
            rule.setText(existing.instruction);
        }
        editor.body.addView(card, new LinearLayout.LayoutParams(-1, -2));

        TextView save = chip(editor, "保存", () -> {
            try {
                AiStyleRules.Library next = AiStyleStore.save(activity,
                        existing == null ? null : existing.id,
                        name.getText().toString(), rule.getText().toString());
                toast(activity, existing == null ? "已添加风格" : "已保存风格");
                close(editor);
                if (listener != null) listener.changed();
            } catch (RuntimeException error) {
                toast(activity, error.getMessage() == null ? "保存失败" : error.getMessage());
            }
        });
        SettingsUi.addInfoActionPair(editor, editor.body,
                chip(editor, "取消", () -> close(editor)), save);
        editor.show(existing == null ? "添加风格" : "编辑风格", "关闭");
    }

    /** Read the dialog at click time: these buttons are built before {@code show()} assigns it. */
    private static void close(SettingsUi.MenuPanel panel) {
        if (panel != null && panel.dialog != null) panel.dialog.dismiss();
    }

    private static TextView chip(SettingsUi.MenuPanel panel, String text, Runnable action) {
        TextView view = SettingsUi.label(panel.context, text, 12, panel.secondary);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(panel, 10), 0, dp(panel, 10), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(panel, 40));
        lp.rightMargin = dp(panel, 6);
        view.setLayoutParams(lp);
        view.setMinWidth(dp(panel, 54));
        panel.appearance.apply(view, UiAppearance.Role.ACTION, 20);
        view.setFocusable(true);
        view.setOnClickListener(v -> action.run());
        return view;
    }

    private static int dp(SettingsUi.MenuPanel panel, int value) {
        return SettingsUi.dp(panel.context, value);
    }

    private static void toast(Activity activity, String text) {
        if (activity != null && !activity.isFinishing()) {
            android.widget.Toast.makeText(activity, text, android.widget.Toast.LENGTH_LONG).show();
        }
    }

    /** One line in settings that opens the manager and reports the current count. */
    static void addSettingsRow(SettingsUi.MenuPanel panel, LinearLayout body) {
        final Activity activity = panel.activity;
        final boolean dark = panel.dark;
        int count = AiStyleStore.read(activity).entries.size();
        TextView button = SettingsUi.label(panel.context,
                count == 0 ? "管理自定义风格" : "管理自定义风格 · " + count + " 个",
                14, panel.accentText);
        panel.appearance.apply(button, UiAppearance.Role.ACTION);
        button.setMinHeight(dp(panel, 48));
        button.setGravity(Gravity.CENTER_VERTICAL);
        button.setFocusable(true);
        button.setPadding(0, dp(panel, 8), 0, dp(panel, 8));
        button.setOnClickListener(v -> showManager(activity, dark, () -> {
            button.setText(AiStyleStore.read(activity).entries.isEmpty()
                    ? "管理自定义风格"
                    : "管理自定义风格 · " + AiStyleStore.read(activity).entries.size() + " 个");
        }));
        body.addView(button, new LinearLayout.LayoutParams(-1, -2));
    }

    private AiStyleUi() {}
}
