package dev.local.newsoul;

import android.app.Activity;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Keep the host conversation list pinned to the newest message.
 *
 * The plugin panel is a fixed-height child inside Soul's InputBar and the reply editor is a
 * separate dialog, so neither raises the host window the way Soul's own composer does. The list
 * keeps its old offset, and its own bounds do not shrink, so the newest message ends up behind
 * the input row / panel. Reserving bottom padding and un-clipping lets the last row scroll above
 * the covered area; a plain scrollToPosition is not enough on its own.
 *
 * RecyclerView is reached by reflection on the public framework classes taken from the host view
 * itself: calling getMethod() on the concrete instance can return an override declared in a
 * package-private Soul subclass, and invoking that throws IllegalAccessException.
 */
final class ChatListScroll {
    private static final String LIST_ID = "list_conversation";
    private static final String TAG = "SoulHook102";
    private static final String RV = "androidx.recyclerview.widget.RecyclerView";
    private static final String RV_ADAPTER = "androidx.recyclerview.widget.RecyclerView$Adapter";
    private static final String LINEAR_LM = "androidx.recyclerview.widget.LinearLayoutManager";
    private static final long[] DELAYS = {0L, 160L, 480L, 900L};
    private static final Map<View, int[]> ORIGINAL = new WeakHashMap<>();

    private ChatListScroll() { }

    /** Reserve space below the newest message, then scroll it into view. */
    static void reserve(Activity activity, int extraBottom) {
        reserve(activity, () -> extraBottom);
    }

    /** Reserve space measured at each pass; use when the covering window resizes with the IME. */
    static void reserve(Activity activity, java.util.function.IntSupplier extraBottom) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        for (long delay : DELAYS) {
            activity.getWindow().getDecorView().postDelayed(
                    () -> apply(activity, extraBottom.getAsInt()), delay);
        }
    }

    /** Restore the host list to its original padding. */
    static void release(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        View list = list(activity);
        if (list == null) return;
        int[] original = ORIGINAL.remove(list);
        if (original == null) return;
        try {
            list.setPadding(original[0], original[1], original[2], original[3]);
        } catch (Throwable ignored) { /* Host teardown must not fail on a padding restore. */ }
    }

    private static void apply(Activity activity, int extraBottom) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        try {
            View list = list(activity);
            if (list == null) { Log.i(TAG, "chat list scroll: list not found"); return; }
            int[] original = ORIGINAL.get(list);
            if (original == null) {
                original = new int[]{list.getPaddingLeft(), list.getPaddingTop(),
                        list.getPaddingRight(), list.getPaddingBottom()};
                ORIGINAL.put(list, original);
            }
            int wanted = original[3] + Math.max(0, extraBottom);
            if (list.getPaddingBottom() != wanted) {
                list.setPadding(original[0], original[1], original[2], wanted);
            }
            // Without this the extra padding only clips content instead of creating scroll room.
            if (list instanceof ViewGroup) ((ViewGroup) list).setClipToPadding(false);
            Class<?> recycler = typeOf(list, RV);
            if (recycler == null) { Log.i(TAG, "chat list scroll: not a RecyclerView"); return; }
            int count = itemCount(list, recycler);
            if (count <= 0) { Log.i(TAG, "chat list scroll: empty adapter"); return; }
            boolean scrolled = scrollToLast(list, recycler, count - 1);
            Log.i(TAG, "chat list scroll: " + (scrolled ? "ok" : "no method") + " items=" + count
                    + " pad=" + wanted + " view=" + list.getClass().getName());
        } catch (Throwable error) {
            Log.i(TAG, "chat list scroll failed: " + error.getClass().getName());
        }
    }

    private static boolean scrollToLast(View list, Class<?> recycler, int last) throws Exception {
        // Prefer the layout manager so the newest row lands fully inside the visible area.
        try {
            Object manager = recycler.getMethod("getLayoutManager").invoke(list);
            if (manager != null && manager.getClass().getName().contains("LinearLayoutManager")) {
                Method offset = typeOf(manager, LINEAR_LM)
                        .getMethod("scrollToPositionWithOffset", int.class, int.class);
                offset.invoke(manager, last, 0);
                return true;
            }
        } catch (Throwable ignored) { /* Fall through to the plain RecyclerView call. */ }
        recycler.getMethod("scrollToPosition", int.class).invoke(list, last);
        return true;
    }

    private static int itemCount(View list, Class<?> recycler) throws Exception {
        Object adapter = recycler.getMethod("getAdapter").invoke(list);
        if (adapter == null) return 0;
        Class<?> adapterType = typeOf(adapter, RV_ADAPTER);
        if (adapterType == null) return 0;
        Object count = adapterType.getMethod("getItemCount").invoke(adapter);
        return count instanceof Integer ? (Integer) count : 0;
    }

    /** Walk the instance hierarchy for the named public type; avoids module classloader misses. */
    private static Class<?> typeOf(Object instance, String name) {
        for (Class<?> type = instance.getClass(); type != null; type = type.getSuperclass()) {
            if (name.equals(type.getName())) return type;
        }
        try {
            return Class.forName(name, false, instance.getClass().getClassLoader());
        } catch (Throwable ignored) { return null; }
    }

    private static View list(Activity activity) {
        int id = activity.getResources().getIdentifier(LIST_ID, "id", activity.getPackageName());
        if (id != 0) {
            View found = activity.findViewById(id);
            if (found != null) return found;
        }
        // Fall back to the tallest RecyclerView; Soul renames ids between versions.
        return tallest(activity.getWindow().getDecorView(), null);
    }

    private static View tallest(View node, View best) {
        if (node == null) return best;
        if (node.getClass().getName().contains("RecyclerView") && node.getHeight() > 0
                && (best == null || node.getHeight() > best.getHeight())) best = node;
        if (node instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) node;
            for (int index = 0; index < group.getChildCount(); index++) {
                best = tallest(group.getChildAt(index), best);
            }
        }
        return best;
    }
}
