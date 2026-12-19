package dev.local.newsoul;

import android.app.Activity;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.LinkedHashSet;
import java.util.Set;

/** Main-menu management for the auto-reply whitelist: list, remove and clear whole account. */
final class AiAutoReplyUi {
    static void showWhitelist(SettingsUi.MenuPanel parent) {
        Activity activity = parent.activity;
        SettingsUi.MenuPanel panel = new SettingsUi.MenuPanel(activity, parent.dark);
        panel.help = "只在聊天页可见时生效，命中延迟只发第一条候选\n关闭某个会话的开关即可从白名单移除";
        LinearLayout body = SettingsUi.section(panel, "自动回复白名单");
        render(panel, body);
        panel.show("自动回复白名单", "关闭");
    }

    private static void render(SettingsUi.MenuPanel panel, LinearLayout body) {
        Activity activity = panel.activity;
        body.removeAllViews();
        String resolved;
        try { resolved = AiChatContext.currentAccount(activity); }
        catch (Exception error) { resolved = null; }
        final String account = resolved;
        if (account == null || account.isEmpty()) {
            body.addView(rowLabel(panel, "当前没有可管理的账号，请先登录 Soul", 12));
            return;
        }
        Set<String> sessions = AiAutoReplyConfig.sessionsFor(activity, account);
        if (sessions.isEmpty()) {
            body.addView(rowLabel(panel, "还没有会话加入白名单。\n在聊天页点 AI 面板 → 设置 → 本会话自动回复", 12));
            return;
        }
        for (String session : new LinkedHashSet<>(sessions)) {
            LinearLayout row = new LinearLayout(panel.context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(activity, 48));
            TextView name = rowLabel(panel, shortId(session), 14);
            name.setMaxLines(1);
            name.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            TextView remove = AiReplyUi.chip(panel, "移除", () -> {
                AiAutoReplyConfig.setFor(activity, account, session, false);
                render(panel, body);
            });
            row.addView(remove, new LinearLayout.LayoutParams(-2, -2));
            panel.appearance.apply(row, UiAppearance.Role.RADIO_ROW);
            body.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    /** Peer ids are long encrypted tokens; show a stable short prefix instead of the whole value. */
    private static String shortId(String peer) {
        if (peer == null || peer.isEmpty()) return "未知会话";
        return peer.length() <= 10 ? peer : peer.substring(0, 6) + "…" + peer.substring(peer.length() - 4);
    }

    private static TextView rowLabel(SettingsUi.MenuPanel panel, String text, int size) {
        TextView view = SettingsUi.label(panel.context, text, size, size <= 12 ? panel.secondary : panel.foreground);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setPadding(0, SettingsUi.dp(panel.context, 6), 0, SettingsUi.dp(panel.context, 6));
        return view;
    }

    private static int dp(Context context, int value) { return SettingsUi.dp(context, value); }

    private AiAutoReplyUi() {}
}
